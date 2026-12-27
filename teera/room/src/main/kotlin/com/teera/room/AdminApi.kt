package com.teera.room

import com.teera.core.ErrorCode
import com.teera.core.Phase
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.shortCodeOf
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.websocket.CloseReason
import io.ktor.websocket.close
import io.ktor.websocket.send
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Everything the developer's page shows at once, refreshed every few seconds. */
@Serializable
data class AdminOverview(val live: LiveNow, val stats: AdminStats?, val settings: AdminSettings)

/** The developer's page of games against the bots. */
@Serializable
data class SoloPage(val now: List<SoloRun>, val ended: List<SoloRun>)

/** What the page needs to work the server: its rooms, its books, its notifications. */
class AdminContext(
    val registry: RoomRegistry,
    val records: Records,
    val pusher: Pusher,
    val admin: AdminState,
    /** Who may use the page: a signed-in session, or the old key while nothing else is set. */
    val auth: AdminAuth,
    val peak: () -> Int,
)

/** Whether a call carries the developer's password, in its header or its address. */
internal fun ApplicationCall.hasAdminKey(key: String): Boolean {
    if (key.length < 6) return false
    val given = (request.headers["X-Admin-Key"] ?: request.queryParameters["key"])?.trim().orEmpty()
    return given.isNotEmpty() && java.security.MessageDigest.isEqual(given.toByteArray(), key.toByteArray())
}

internal fun liveNow(registry: RoomRegistry, peak: Int): LiveNow {
    val holders = registry.all()
    return LiveNow(
        online = registry.online.size,
        rooms = holders.size,
        playing = holders.count { h -> h.room.game?.let { it.phase != Phase.MATCH_OVER } == true },
        watchers = holders.sumOf { it.room.info().spectators.size },
        peakToday = peak,
        solo = registry.solo.size,
    )
}

private suspend fun <T> ApplicationCall.json(serializer: KSerializer<T>, value: T) =
    respondText(Protocol.json.encodeToString(serializer, value), ContentType.Application.Json)

private suspend fun ApplicationCall.ok(extra: String = "") =
    respondText("""{"ok":true$extra}""", ContentType.Application.Json)

/** The developer's controls, as JSON under /admin/api, all behind the password. */
fun Route.adminApi(context: AdminContext) = route("/admin/api") {
    val registry = context.registry
    val records = context.records
    val admin = context.admin

    // Every call checks the password first; a wrong one waits, so it cannot be guessed fast.
    suspend fun ApplicationCall.allowed(): Boolean {
        if (context.auth.allows(this)) return true
        kotlinx.coroutines.delay(1_500)
        respondText("""{"ok":false}""", ContentType.Application.Json, HttpStatusCode.Forbidden)
        return false
    }

    suspend fun ApplicationCall.body(): JsonObject? =
        runCatching { Protocol.json.parseToJsonElement(receiveText()) as JsonObject }.getOrNull()

    fun JsonObject.text(name: String, max: Int): String =
        (this[name]?.jsonPrimitive?.content ?: "").trim().take(max)

    // What the page did, newest first, for its audit log: kept in the books, the last 300 (AdminAudit.kt).
    suspend fun audit(what: String, who: String = "", changes: List<AuditChange> = emptyList(), undoOf: Long = 0) {
        val list = Audit.parse(records.loadBlob(Audit.KEY))
        records.saveBlob(Audit.KEY, Audit.encode(listOf(AuditRow(System.currentTimeMillis(), what.take(200), who, changes, undoOf)) + list))
    }
    // The same, with who did it: the email or username of the page's session.
    suspend fun ApplicationCall.audit(what: String, changes: List<AuditChange> = emptyList()) = audit(what, context.auth.whoIs(this), changes)

    // Item 4: every list of words the players see, with «ولّد» (TextLists.kt).
    adminTexts(context)

    get("/audit") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(AuditRow.serializer()), Audit.parse(records.loadBlob(Audit.KEY)))
    }

    // Puts the parts one saved row changed back as they were (Ali, 24 Dec). When a part has
    // changed again since, it says which, and goes on only when the page sends force.
    post("/audit/undo") {
        if (!call.allowed()) return@post
        val body = call.body()
        val at = body?.get("at")?.jsonPrimitive?.content?.toLongOrNull()
        val force = body?.get("force")?.jsonPrimitive?.content == "true"
        val rows = Audit.parse(records.loadBlob(Audit.KEY))
        val row = rows.firstOrNull { it.at == at }
        val parts = row?.changes.orEmpty().filter { it.before != null }
        if (row == null || parts.isEmpty() || row.undoneAt > 0) {
            return@post call.respondText("""{"ok":false,"why":"${if (row?.undoneAt ?: 0 > 0) "done" else "none"}"}""", ContentType.Application.Json)
        }
        val now = Audit.parts(admin.settings)
        val moved = parts.filter { now[it.key] != it.after }.map { it.name }
        if (moved.isNotEmpty() && !force) {
            val names = moved.joinToString(",") { Protocol.json.encodeToString(kotlinx.serialization.serializer<String>(), it) }
            return@post call.respondText("""{"ok":false,"why":"moved","moved":[$names]}""", ContentType.Application.Json)
        }
        val back = runCatching { Audit.restore(admin.settings, parts) }.getOrNull()
            ?: return@post call.respondText("""{"ok":false,"why":"none"}""", ContentType.Application.Json)
        // The app's switches are cleaned only when the undo touches them, as a save that sent none.
        val app = if (back.app != admin.settings.app) AppSettings.clean(back.app) else back.app
        val clean = back.copy(minAppVersion = back.minAppVersion.coerceIn(0, 100_000), app = app)
        val changes = Audit.diff(admin.settings, clean)
        val changedApp = clean.app != admin.settings.app
        // The old-address lock is written only when it moves, so the books hold it only once it was used.
        val lockMoved = clean.oldHostLocked != admin.settings.oldHostLocked
        admin.settings = clean
        records.saveSetting("minAppVersion", clean.minAppVersion.toString())
        records.saveSetting("remindersOn", clean.remindersOn.toString())
        if (lockMoved) records.saveSetting("oldHostLocked", clean.oldHostLocked.toString())
        records.saveSetting(AppSettings.KEY, AppSettings.encode(clean.app))
        if (changedApp) {
            val words = ServerMessage.Config(clean.app)
            registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
        }
        val stamp = java.time.Instant.ofEpochMilli(row.at).atZone(java.time.ZoneId.of("Asia/Baghdad"))
            .format(java.time.format.DateTimeFormatter.ofPattern("d/M HH:mm"))
        // One write: the undo's own row on top, and the row it undid marked.
        val t = System.currentTimeMillis()
        val undo = AuditRow(t, ("تراجع عن تغيير $stamp: " + changes.joinToString("، ") { it.name }).take(200), context.auth.whoIs(call), changes, undoOf = row.at)
        records.saveBlob(Audit.KEY, Audit.encode(listOf(undo) + rows.map { if (it.at == row.at) it.copy(undoneAt = t) else it }))
        call.ok()
    }

    // The notifications' words the page can change, with the game's own (Words.kt).
    get("/words") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(WordRow.serializer()), com.teera.core.Words.DEFAULTS.map { (k, v) -> WordRow(k, v.first, v.second, v.third) })
    }

    // A picture for one of the game's own ads, uploaded from the page as base64 (JPEG, PNG or WebP).
    post("/housead/{id}/picture") {
        if (!call.allowed()) return@post
        val id = HouseAds.cleanId(call.parameters["id"].orEmpty())
        val picture = call.body()?.get("picture")?.jsonPrimitive?.content?.substringAfter("base64,")?.trim().orEmpty()
        val bytes = runCatching { java.util.Base64.getDecoder().decode(picture) }.getOrNull()
        val known = bytes != null && bytes.size > 8 && (
            (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) || // JPEG
                (bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()) || // PNG
                (bytes[0] == 'R'.code.toByte() && bytes[8] == 'W'.code.toByte()) // WebP
            )
        if (id.isEmpty() || picture.length > HouseAds.MAX_PICTURE || !known) {
            return@post call.respondText("""{"ok":false,"why":"picture"}""", ContentType.Application.Json)
        }
        records.saveBlob(HouseAds.pictureKey(id), picture)
        call.audit("صورة إعلان: $id")
        // Apps open now get it when they next show that ad (they ask by id).
        call.ok()
    }

    // An uploaded video for one of the game's own ads (item 26): the page turns the file into
    // its frames ("TEAD", as the Silencer video plays) in the browser and sends them as base64.
    post("/housead/{id}/video") {
        if (!call.allowed()) return@post
        val id = HouseAds.cleanId(call.parameters["id"].orEmpty())
        val video = call.body()?.get("video")?.jsonPrimitive?.content?.substringAfter("base64,")?.trim().orEmpty()
        val bytes = runCatching { java.util.Base64.getDecoder().decode(video) }.getOrNull()
        if (id.isEmpty() || video.length > HouseAds.MAX_VIDEO || bytes == null || !HouseAds.isVideoPack(bytes)) {
            return@post call.respondText("""{"ok":false,"why":"video"}""", ContentType.Application.Json)
        }
        records.saveBlob(HouseAds.videoKey(id), video)
        call.audit("فيديو إعلان: $id")
        call.ok()
    }

    get("/housead/{id}/video") {
        if (!call.allowed()) return@get
        val id = HouseAds.cleanId(call.parameters["id"].orEmpty())
        val bytes = records.loadBlob(HouseAds.videoKey(id))?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
            ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
        call.respondBytes(bytes, ContentType.Application.OctetStream)
    }

    get("/housead/{id}/picture") {
        if (!call.allowed()) return@get
        val id = HouseAds.cleanId(call.parameters["id"].orEmpty())
        val picture = records.loadBlob(HouseAds.pictureKey(id))
        val bytes = picture?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
            ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
        call.respondBytes(bytes, ContentType.Image.Any)
    }

    // The developer's own counts (Tallies.kt), and the day's summary with its suggestions.
    get("/tallies") {
        if (!call.allowed()) return@get
        val days = call.request.queryParameters["days"]?.toIntOrNull()?.coerceIn(1, 120) ?: 30
        call.json(ListSerializer(Tally.serializer()), records.tallies(days))
    }

    get("/summary") {
        if (!call.allowed()) return@get
        call.json(DaySummary.serializer(), Summary.of(records.adminStats(), records.tallies(15), admin.settings, liveNow(registry, context.peak())))
    }

    // Every try at the page's door, for the «الدخول» tab.
    get("/logins") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(AdminLogin.serializer()), context.auth.logins())
    }

    // «التحليلات» (AnalyticsApi.kt).
    analyticsApi(context)

    get("/overview") {
        if (!call.allowed()) return@get
        call.json(
            AdminOverview.serializer(),
            AdminOverview(liveNow(registry, context.peak()), records.adminStats(), admin.settings),
        )
    }

    // -- rooms -----------------------------------------------------------------------

    get("/rooms") {
        if (!call.allowed()) return@get
        val now = System.currentTimeMillis()
        val rows = registry.all().map { holder ->
            val room = holder.room
            val info = room.info()
            val state = room.game
            RoomRow(
                code = room.code,
                players = info.seats.filter { !it.isBot && it.playerId.isNotBlank() }.map { it.name },
                bots = info.seats.count { it.isBot },
                watchers = info.spectators.size,
                started = state != null,
                phase = state?.phase?.name ?: "LOBBY",
                scores = state?.scores ?: emptyList(),
                target = room.rules.target,
                game = state?.gameNumber ?: 0,
                listed = info.listed,
                locked = info.locked,
                idleSeconds = (now - holder.lastActivity) / 1000,
            )
        }.sortedWith(compareByDescending<RoomRow> { it.started }.thenBy { it.idleSeconds })
        call.json(ListSerializer(RoomRow.serializer()), rows)
    }

    post("/rooms/{code}/say") {
        if (!call.allowed()) return@post
        val holder = registry.find(call.parameters["code"].orEmpty())
        val text = call.body()?.text("text", 300).orEmpty()
        if (holder == null || text.isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val line = ServerMessage.ChatMessage(seat = -1, name = "الإدارة", text = text, atEpochMs = System.currentTimeMillis())
        holder.sessions.values.forEach { it.trySend(line) }
        call.audit("رسالة لطاولة ${holder.room.code}: $text")
        call.ok()
    }

    post("/rooms/{code}/close") {
        if (!call.allowed()) return@post
        val holder = registry.remove(call.parameters["code"].orEmpty())
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val told = ServerMessage.Failure(ErrorCode.KICKED, "الإدارة سدّت هالطاولة")
        holder.sessions.values.forEach { it.trySend(told) }
        holder.sessions.clear()
        call.audit("سد طاولة ${call.parameters["code"].orEmpty()}")
        call.ok()
    }

    // -- players -----------------------------------------------------------------------

    get("/players") {
        if (!call.allowed()) return@get
        val query = call.request.queryParameters["q"].orEmpty().trim().take(40)
        val rows = records.players(query, limit = 150).map { row ->
            row.copy(
                code = row.code.ifEmpty { shortCodeOf(row.id) },
                banned = admin.isBanned(row.id),
                banReason = admin.banned[row.id] ?: "",
            )
        }
        call.json(ListSerializer(PlayerRow.serializer()), rows)
    }

    // -- real people: every id on one account counted once, tests apart -----------------

    suspend fun people(): PeopleAnswer {
        val saved = records.loadSettings()
        val players = records.players("", limit = 5_000).map { row ->
            if (admin.isBanned(row.id)) row.copy(banned = true) else row
        }
        return groupPeople(
            players, records.accountLinks(), records.devicesSeen(),
            marked = TestMarks.idsOf(saved[TestMarks.TEST_KEY]),
            unmarked = TestMarks.idsOf(saved[TestMarks.NOT_TEST_KEY]),
        )
    }

    get("/people") {
        if (!call.allowed()) return@get
        call.json(PeopleAnswer.serializer(), people())
    }

    // Marks a person as a test, or as real (test=false), whatever the guess said.
    post("/people/{id}/test") {
        if (!call.allowed()) return@post
        val id = call.parameters["id"].orEmpty()
        val test = call.request.queryParameters["test"]?.toBooleanStrictOrNull() ?: true
        val person = people().people.firstOrNull { id in it.ids }
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val saved = records.loadSettings()
        // Books asleep: saving now would wipe every other mark.
        if (saved.isEmpty() && records.pushable().isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val marked = TestMarks.idsOf(saved[TestMarks.TEST_KEY]) - person.ids.toSet()
        val unmarked = TestMarks.idsOf(saved[TestMarks.NOT_TEST_KEY]) - person.ids.toSet()
        records.saveSetting(TestMarks.TEST_KEY, (if (test) marked + person.id else marked).joinToString(","))
        records.saveSetting(TestMarks.NOT_TEST_KEY, (if (test) unmarked else unmarked + person.id).joinToString(","))
        call.audit((if (test) "علامة تيست: " else "رجع فعلي: ") + person.name.ifBlank { person.id })
        call.ok()
    }

    // A notification to one person, on every phone of theirs that can get one.
    post("/people/{id}/push") {
        if (!call.allowed()) return@post
        val body = call.body()
        val title = body?.text("title", 60).orEmpty()
        val words = body?.text("body", 200).orEmpty()
        val id = call.parameters["id"].orEmpty()
        if (title.isEmpty() || words.isEmpty() || id.isBlank()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val ids = people().people.firstOrNull { id in it.ids }?.ids ?: listOf(id)
        val reach = records.pushable().toSet()
        val to = ids.filter { it in reach }
        to.forEach { context.pusher.notify(it, title, words, mapOf("kind" to "admin")) }
        call.audit("إشعار للاعب واحد ($id، وصل لـ ${to.size} جهاز): $title")
        call.ok(""","reached":${to.size}""")
    }

    // Who signed in, how and when: Google, Facebook or email, and the tries that failed.
    get("/signins") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(SignInRow.serializer()), records.signIns(limit = 500))
    }

    // Sittings at the bots on people's own phones: the ones going on now, then the latest ended.
    get("/solo") {
        if (!call.allowed()) return@get
        call.json(SoloPage.serializer(), SoloPage(registry.soloRuns.goingOn(), records.soloRuns(limit = 500)))
    }

    post("/players/{id}/ban") {
        if (!call.allowed()) return@post
        val id = call.parameters["id"].orEmpty()
        if (id.isBlank()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val reason = call.body()?.text("reason", 200).orEmpty()
        admin.banned[id] = reason
        records.setBanned(id, banned = true, reason = reason)
        call.audit("حظر $id: $reason")
        // Off the server now: every app they have open is told and let go.
        registry.online[id]?.sessions?.toList()?.forEach { session ->
            // Sent straight, not through the connection's queue: the close right after must not beat it.
            runCatching { session.send(com.teera.core.Protocol.encode(ServerMessage.Failure(ErrorCode.INTERNAL, BANNED_WORDS))) }
            runCatching { session.close(CloseReason(CloseReason.Codes.NORMAL, "banned")) }
        }
        call.ok()
    }

    // A photo reported as offensive comes off the player (the stores ask for this with any photos).
    post("/players/{id}/photo/remove") {
        if (!call.allowed()) return@post
        val id = call.parameters["id"].orEmpty()
        if (id.isBlank()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        records.saveBlob(Photos.key(id), "")
        Photos.forget(id)
        call.audit("شيل صورة $id")
        call.ok()
    }

    post("/players/{id}/unban") {
        if (!call.allowed()) return@post
        val id = call.parameters["id"].orEmpty()
        admin.banned.remove(id)
        records.setBanned(id, banned = false)
        call.audit("فك حظر $id")
        call.ok()
    }

    // -- ads: each with its link, from seen to installed (Ads.kt) -------------------------

    suspend fun adsAnswer(): AdsAnswer {
        val counts = records.adCounts()
        return AdsAnswer(Ads.rows(Ads.parse(records.loadSettings()[Ads.KEY]), counts), Ads.inGame(counts))
    }

    // The update tour's numbers (item 7 idea 2): who went through it and who skipped it.
    get("/tour") {
        if (!call.allowed()) return@get
        val campaign = com.teera.core.tourCampaign(call.request.queryParameters["id"].orEmpty().take(40))
        val counts = records.adCounts().filter { it.campaign == campaign }
        fun people(kind: String) = counts.firstOrNull { it.kind == kind }?.people ?: 0
        call.respondText("""{"seen":${people("seen")},"skipped":${people("skip")}}""", ContentType.Application.Json)
    }

    get("/ads") {
        if (!call.allowed()) return@get
        call.json(AdsAnswer.serializer(), adsAnswer())
    }

    // A new ad (no code), or an ad's name and the platform's numbers changed.
    post("/ads") {
        if (!call.allowed()) return@post
        val body = call.body() ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val saved = records.loadSettings()
        // Books asleep: saving now would wipe every other ad.
        if (saved.isEmpty() && records.pushable().isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val ads = Ads.parse(saved[Ads.KEY])
        fun number(name: String) = body.text(name, 15).filter { it.isDigit() }.toLongOrNull() ?: 0L
        val code = Ads.cleanCode(body.text("code", 12))
        val old = ads.firstOrNull { it.code == code }
        val name = body.text("name", 60).ifEmpty { old?.name.orEmpty() }
        if (name.isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val ad = AdCampaign(
            code = old?.code ?: Ads.newCode(ads.map { it.code }.toSet()),
            name = name,
            platform = body.text("platform", 16),
            views = number("views"),
            fullViews = number("fullViews"),
            spend = body.text("spend", 30),
            created = old?.created ?: System.currentTimeMillis(),
        )
        records.saveSetting(Ads.KEY, Ads.encode(ads.filter { it.code != ad.code } + ad))
        call.audit((if (old == null) "رابط تتبع جديد: " else "عدّل رابط تتبع: ") + ad.name)
        call.ok(""","code":"${ad.code}"""")
    }

    post("/ads/{code}/delete") {
        if (!call.allowed()) return@post
        val code = Ads.cleanCode(call.parameters["code"].orEmpty())
        val saved = records.loadSettings()
        val ads = Ads.parse(saved[Ads.KEY])
        if (ads.none { it.code == code }) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        records.saveSetting(Ads.KEY, Ads.encode(ads.filter { it.code != code }))
        call.audit("حذف رابط تتبع: " + ads.first { it.code == code }.name)
        call.ok()
    }

    // -- problems and suggestions --------------------------------------------------------

    get("/feedback") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(FeedbackItem.serializer()), records.feedback())
    }

    get("/feedback/{id}/image") {
        if (!call.allowed()) return@get
        val bytes = records.feedbackImage(call.parameters["id"].orEmpty())
            ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
        call.respondBytes(bytes, ContentType.Image.JPEG)
    }

    post("/feedback/{id}/done") {
        if (!call.allowed()) return@post
        val done = call.request.queryParameters["done"]?.toBooleanStrictOrNull() ?: true
        records.setFeedbackDone(call.parameters["id"].orEmpty(), done)
        call.audit((if (done) "بلاغ خلص: " else "بلاغ رجع مفتوح: ") + call.parameters["id"].orEmpty())
        call.ok()
    }

    post("/feedback/{id}/delete") {
        if (!call.allowed()) return@post
        records.deleteFeedback(call.parameters["id"].orEmpty())
        call.audit("حذف بلاغ: " + call.parameters["id"].orEmpty())
        call.ok()
    }

    // -- one name, one player (NameBook.kt) -------------------------------------------

    suspend fun setNames(rules: com.teera.core.NameRules) {
        val app = admin.settings.app.copy(names = rules)
        admin.settings = admin.settings.copy(app = app)
        records.saveSetting(AppSettings.KEY, AppSettings.encode(app))
        val words = ServerMessage.Config(app)
        registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
    }

    suspend fun setNamesOn(on: Boolean) = setNames(admin.settings.app.names.copy(unique = on))

    // What putting the names in order would do: nothing changes until it is applied.
    get("/names") {
        if (!call.allowed()) return@get
        call.json(NamePlanView.serializer(), NamePlan.view(records.namedPlayers(), admin.settings.app.names, 0))
    }

    // Puts the names in order (the plan shown above it) and switches one name, one player on.
    post("/names/apply") {
        if (!call.allowed()) return@post
        val players = records.namedPlayers()
        val (holds, changes) = NamePlan.plan(players, admin.settings.app.names.reserved)
        val changed = changes.associateBy { it.id }
        var held = 0
        for ((p, to) in holds) if (records.holdName(p.id, to, was = changed[p.id]?.from)) held++
        setNamesOn(true)
        audit("الأسماء: ترتّبت، ${changes.size} لاعب تغيّر اسمه، وصار كل اسم لواحد بس")
        call.json(NamePlanView.serializer(), NamePlan.view(players, admin.settings.app.names, held).copy(changes = changes))
    }

    // How many days a player waits between two changes of their own name (0: no wait).
    post("/names/rename-days") {
        if (!call.allowed()) return@post
        val days = call.receiveText().trim().toIntOrNull()?.coerceIn(0, 365) ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json, HttpStatusCode.BadRequest)
        setNames(admin.settings.app.names.copy(renameDays = days))
        audit(if (days == 0) "الأسماء: اللاعب يغيّر اسمه وقت ما يريد" else "الأسماء: اللاعب يغيّر اسمه مرة كل $days يوم")
        call.ok()
    }

    post("/names/off") {
        if (!call.allowed()) return@post
        setNamesOn(false)
        audit("الأسماء: رجع التكرار مسموح (الأسماء المحجوزة تبقى لأصحابها)")
        call.ok()
    }

    // -- the server's settings, and words to everyone ----------------------------------

    post("/settings") {
        if (!call.allowed()) return@post
        val text = call.receiveText()
        val next = runCatching { Protocol.json.decodeFromString(AdminSettings.serializer(), text) }.getOrNull()
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        // A page that sent no app switches leaves them as they are.
        val sentApp = runCatching { (Protocol.json.parseToJsonElement(text) as JsonObject).containsKey("app") }.getOrDefault(false)
        val app = if (sentApp) AppSettings.clean(next.app) else admin.settings.app
        // Only the settings card sends the old-address lock; every other save keeps it as it is.
        val sentLock = runCatching { (Protocol.json.parseToJsonElement(text) as JsonObject).containsKey("oldHostLocked") }.getOrDefault(false)
        val lock = if (sentLock) next.oldHostLocked else admin.settings.oldHostLocked
        val clean = next.copy(minAppVersion = next.minAppVersion.coerceIn(0, 100_000), oldHostLocked = lock, app = app)
        val changedApp = clean.app != admin.settings.app
        Audit.diff(admin.settings, clean).let { call.audit(Audit.summary(it), it) }
        // The old-address lock is written only when it moves, so the books hold it only once it was used.
        val lockMoved = clean.oldHostLocked != admin.settings.oldHostLocked
        admin.settings = clean
        records.saveSetting("minAppVersion", clean.minAppVersion.toString())
        records.saveSetting("remindersOn", clean.remindersOn.toString())
        if (lockMoved) records.saveSetting("oldHostLocked", clean.oldHostLocked.toString())
        records.saveSetting(AppSettings.KEY, AppSettings.encode(clean.app))
        // Apps open now hear of it at once; the rest on their next hello.
        if (changedApp) {
            val words = ServerMessage.Config(clean.app)
            registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
        }
        call.ok()
    }

    // The old address (item 27): how many still reach it from an app, and whether it is locked.
    get("/old-host") {
        if (!call.allowed()) return@get
        val (day, week) = OldHostTraffic.counts()
        call.respondText(
            """{"host":"$OLD_HOST","locked":${admin.settings.oldHostLocked},"day":$day,"week":$week}""",
            ContentType.Application.Json,
        )
    }

    // The store (Store.kt): everything it can sell, for the store page's table.
    get("/store/catalog") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(com.teera.core.StoreItem.serializer()), com.teera.core.Store.CATALOG)
    }
    // The game's own sets and seasons, for the page to start from when the developer set none.
    get("/store/defaults") {
        if (!call.allowed()) return@get
        call.json(com.teera.core.StoreRules.serializer(), com.teera.core.StoreRules(sets = com.teera.core.Store.DEFAULT_SETS, seasons = com.teera.core.Store.DEFAULT_SEASONS))
    }
    // «شغّل القفل»: from now on a newcomer starts with the starter things only; everybody the
    // books know now keeps the old things for good. «طفّي القفل»: everything old free for all again.
    post("/store/lock") {
        if (!call.allowed()) return@post
        val on = call.body()?.get("on")?.jsonPrimitive?.content == "true"
        val before = admin.settings.app
        val rules = before.store.copy(lockSince = if (on) (before.store.lockSince.takeIf { it > 0 } ?: System.currentTimeMillis()) else 0L)
        val given = if (on) records.grantEveryone(com.teera.core.Store.VETERAN) else 0
        val app = AppSettings.clean(before.copy(store = rules))
        audit(if (on) "المتجر: شغّلت القفل، اللاعبين الحاليين ($given) خذوا القديم" else "المتجر: طفّيت القفل")
        admin.settings = admin.settings.copy(app = app)
        records.saveSetting(AppSettings.KEY, AppSettings.encode(app))
        val words = ServerMessage.Config(app)
        registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
        // Those here now hear their wallet again, the old things now theirs.
        if (on) registry.online.keys.toList().forEach { id ->
            records.wallet(id)?.let { (dinars, opened) -> registry.online[id]?.sessions?.forEach { it.trySend(ServerMessage.Wallet(dinars, opened)) } }
        }
        call.ok(""","given":$given,"lockSince":${rules.lockSince}""")
    }

    post("/announce") {
        if (!call.allowed()) return@post
        val text = call.body()?.text("text", 400).orEmpty()
        if (text.isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val words = ServerMessage.Announcement(text)
        var reached = 0
        registry.online.values.forEach { present ->
            present.sessions.forEach { it.trySend(words) }
            reached++
        }
        call.audit("رسالة داخل اللعبة ($reached فاتحين): $text")
        call.ok(""","reached":$reached""")
    }

    post("/push") {
        if (!call.allowed()) return@post
        val body = call.body()
        val title = body?.text("title", 60).orEmpty()
        val words = body?.text("body", 200).orEmpty()
        if (title.isEmpty() || words.isEmpty()) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val everyone = records.pushable().filter { !admin.isBanned(it) }
        everyone.forEach { context.pusher.notify(it, title, words, mapOf("kind" to "admin")) }
        everyone.forEach { records.track(Tallies.PUSHED, "admin", it) }
        call.audit("إشعار للكل (${everyone.size}): $title")
        call.ok(""","reached":${everyone.size}""")
    }
}

/** What a barred player's app shows. */
const val BANNED_WORDS = "انحظرت من اللعب أونلاين. إذا تشوفه غلط، راسل صاحب اللعبة."
