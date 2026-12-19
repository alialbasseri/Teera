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

    // Every try at the page's door, for the «الدخول» tab.
    get("/logins") {
        if (!call.allowed()) return@get
        call.json(ListSerializer(AdminLogin.serializer()), context.auth.logins())
    }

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
        call.ok()
    }

    post("/rooms/{code}/close") {
        if (!call.allowed()) return@post
        val holder = registry.remove(call.parameters["code"].orEmpty())
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val told = ServerMessage.Failure(ErrorCode.KICKED, "الإدارة سدّت هالطاولة")
        holder.sessions.values.forEach { it.trySend(told) }
        holder.sessions.clear()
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
        // Off the server now: every app they have open is told and let go.
        registry.online[id]?.sessions?.toList()?.forEach { session ->
            session.trySend(ServerMessage.Failure(ErrorCode.INTERNAL, BANNED_WORDS))
            runCatching { session.close(CloseReason(CloseReason.Codes.NORMAL, "banned")) }
        }
        call.ok()
    }

    post("/players/{id}/unban") {
        if (!call.allowed()) return@post
        val id = call.parameters["id"].orEmpty()
        admin.banned.remove(id)
        records.setBanned(id, banned = false)
        call.ok()
    }

    // -- ads: each with its link, from seen to installed (Ads.kt) -------------------------

    suspend fun adsAnswer(): AdsAnswer {
        val counts = records.adCounts()
        return AdsAnswer(Ads.rows(Ads.parse(records.loadSettings()[Ads.KEY]), counts), Ads.inGame(counts))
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
        call.ok(""","code":"${ad.code}"""")
    }

    post("/ads/{code}/delete") {
        if (!call.allowed()) return@post
        val code = Ads.cleanCode(call.parameters["code"].orEmpty())
        val saved = records.loadSettings()
        val ads = Ads.parse(saved[Ads.KEY])
        if (ads.none { it.code == code }) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        records.saveSetting(Ads.KEY, Ads.encode(ads.filter { it.code != code }))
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
        call.ok()
    }

    post("/feedback/{id}/delete") {
        if (!call.allowed()) return@post
        records.deleteFeedback(call.parameters["id"].orEmpty())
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
        val clean = next.copy(minAppVersion = next.minAppVersion.coerceIn(0, 100_000), app = app)
        val changedApp = clean.app != admin.settings.app
        admin.settings = clean
        records.saveSetting("minAppVersion", clean.minAppVersion.toString())
        records.saveSetting("remindersOn", clean.remindersOn.toString())
        records.saveSetting(AppSettings.KEY, AppSettings.encode(clean.app))
        // Apps open now hear of it at once; the rest on their next hello.
        if (changedApp) {
            val words = ServerMessage.Config(clean.app)
            registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
        }
        call.ok()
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
        call.ok(""","reached":${everyone.size}""")
    }
}

/** What a barred player's app shows. */
const val BANNED_WORDS = "انحظرت من اللعب أونلاين. إذا تشوفه غلط، راسل صاحب اللعبة."
