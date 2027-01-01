package com.teera.room

import com.teera.core.ClientMessage
import com.teera.core.ErrorCode
import com.teera.core.Phase
import com.teera.core.Protocol
import com.teera.core.Room
import com.teera.core.ServerMessage
import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.request.host
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.util.UUID
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("GameServer")

/** How long a bot "thinks" before playing, so the table does not snap forward. */
private const val BOT_THINK_MS = 1_500L

/** Up to this much longer on some turns, the way a person takes longer over some. */
private const val BOT_THINK_SPREAD_MS = 700L

private fun botThink(): Long = BOT_THINK_MS + kotlin.random.Random.nextLong(BOT_THINK_SPREAD_MS)
private const val TICK_MS = 250L
private const val IDLE_ROOM_MS = 30 * 60 * 1000L

/** Games against the bots taken from a phone in one message, and how old or early one may be. */
private const val SOLO_GAMES_AT_ONCE = 200
private const val SOLO_OLDEST_MS = 60L * 24 * 3600 * 1000
private const val SOLO_CLOCK_SLACK_MS = 24L * 3600 * 1000

/** At least this long between two call-backs to the same player. */
private const val CALL_BACK_GAP_MS = 10 * 60 * 1000L

/** How many players the day's page shows with their runs of days. */
private const val TOP_STREAKS = 10

/** How often the cloud server looks for a newer app. */
private const val LATEST_CHECK_MS = 5 * 60 * 1000L

fun Application.gameServer(
    registry: RoomRegistry = RoomRegistry(),
    records: Records = Records.NONE,
    /** Where to check for the newest app (the cloud server); null keeps the built-in numbers. */
    latestFrom: String? = null,
    pusher: Pusher = Pusher.NONE,
    /** The old password to the developer's page; used only while [adminAuth] has nothing else set up. */
    adminKey: String? = null,
    /** Who may open the developer's page (Google emails, a username); built from [adminKey] when not given. */
    adminAuth: AdminAuth? = null,
    /** Who is barred and what the developer set; loaded from the books by the caller. */
    admin: AdminState = AdminState(),
    /** Who checks Google and Facebook sign-ins; none on a phone's Wi-Fi table. */
    identities: Identities = Identities.NONE,
    /** Who checks a purchase with Google Play or the App Store; nothing passes until it is set up. */
    purchaseCheck: PurchaseCheck = PurchaseCheck.NONE,
    /** The week's cup's clock: the tests move it to sign-up, the draw and the payout. */
    clock: () -> Long = System::currentTimeMillis,
    /**
     * Whether /rooms lists the rooms still waiting for players: a phone hosting on the Wi-Fi
     * needs it so a friend finds the table without a code; the cloud server must not, or anybody
     * could read every private room's code (item 25).
     */
    listRooms: Boolean = true,
) {
    // The economy counted for the admin page, whatever moves the dinars.
    @Suppress("NAME_SHADOWING")
    val records: Records = if (records === Records.NONE) records else CountedRecords(records)
    // The server's own scope, for what outlives a connection (a matchmaking table's clock).
    val serverScope: kotlinx.coroutines.CoroutineScope = this
    // A friend who came by an invite played a game: the one who invited them gets their dinars.
    registry.onGamePlayed = { players ->
        players.forEach { records.track(Tallies.PLAYED, "people", it) }
        launch { payInvites(players, records, registry, pusher, admin.settings.app.inviteReward) }
    }
    val tournaments = Tournaments(records)
    // «بطولة الأسبوع»: opened, drawn and paid by the server itself (WeeklyCup.kt).
    val cups = CupDesk(
        records, tournaments, { admin.settings.app }, clock,
        tell = { who, message -> registry.online[who]?.sessions?.forEach { it.trySend(message) } },
        push = { who, title, body -> if (registry.online[who] == null) pusher.notify(who, title, body, mapOf("kind" to "cup")) },
    )
    tournaments.onChange = { t -> if (CupClock.isCupId(t.id) && t.champion != null) launch { cups.bracketChanged(t) } }
    // The draw comes at its hour whether or not anybody has the app open to ask.
    if (records !== Records.NONE) launch {
        while (isActive) {
            runCatching { cups.current() }.onFailure { log.warn("weekly cup: {}", it.message) }
            delay(30_000)
        }
    }
    // Missions, chest, freezes, league, road and pass (Progress.kt).
    val progress = ProgressBook(records)
    val profiles = ProfileDesk(records, rules = { admin.settings.app.store }, progressOf = { progress.peek(it) })
    /** One name, one player (review item 16), once the admin page switches it on. */
    val names = NameBook(records, clock) { admin.settings.app.names }
    // Which device may be which player (item 25): an id alone opens nothing.
    val playerKeys = PlayerKeys(records)
    // Wrong passwords per e-mail, across connections (item 25).
    val signInGuard = SignInGuard()
    registry.storeRules = { admin.settings.app.store }
    registry.onHappening = { seats, happening ->
        launch { countHappening(progress, registry, records, admin.settings.app.economy, seats, happening) }
    }
    // Notifications: the player's own choices (NotifyGate, set up by the cloud server), friends
    // coming online, and the smart nudges about missions, runs of days, the league and the season.
    val friendWatch = FriendWatch(pusher, registry)
    if (pusher !== Pusher.NONE) launch {
        val nudges = SmartNudges(progress, records, pusher, registry, { admin.settings.app.economy })
        while (isActive) {
            delay(10 * 60_000L)
            if (admin.settings.remindersOn) runCatching { nudges.round() }.onFailure { log.warn("smart nudges: {}", it.message) }
        }
    }
    if (records !== Records.NONE && pusher !== Pusher.NONE) startWeeklyReport(records, pusher)
    Insights.app = { admin.settings.app }
    val auth = adminAuth ?: AdminAuth(legacyKey = adminKey, records = records)
    // Sessions and the door's log, back from the books after a restart (a sleeping database wakes within minutes).
    if (records !== Records.NONE) launch {
        repeat(4) { if (auth.load()) return@launch; delay(60_000) }
    }
    // The most people with the app open at once today, for the developer's page.
    var peakDay = ""
    var peak = 0
    if (latestFrom != null) {
        launch {
            while (isActive) {
                val text = runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val connection = java.net.URL(latestFrom).openConnection().apply {
                            connectTimeout = 10_000
                            readTimeout = 10_000
                        }
                        connection.getInputStream().use { it.readBytes().decodeToString() }
                    }
                }.getOrNull()
                if (text != null && !LatestApp.update(text)) log.warn("could not read the newest version")
                delay(LATEST_CHECK_MS)
            }
        }
    }

    // teera.techvisi0n.com is the game's address; the old onrender pages move there for good,
    // and the settings page can close the old host altogether (item 27).
    siteAddress(oldHostLocked = { admin.settings.oldHostLocked })

    install(WebSockets) {
        pingPeriodMillis = 20_000
        timeoutMillis = 45_000
        // Nothing the apps send comes near this (a photo is under 50 KB, a voice frame far less);
        // a bigger frame is somebody trying to fill the server's memory, and closes the line.
        maxFrameSize = MAX_FRAME_BYTES
    }

    // One ticker for the whole server: it moves bots, covers players who have run out
    // of clock, and clears rooms out once everyone has gone home.
    launch {
        while (isActive) {
            delay(TICK_MS)
            val now = System.currentTimeMillis()
            for (holder in registry.all()) {
                if (!holder.lock.tryLock()) continue
                try {
                    var output = holder.room.expireTurnIfDue() + holder.room.expireAlertIfDue() + holder.room.noteBotCovers()
                    // A bot thinks from the moment its turn comes, as on the phone, however
                    // quickly the person before it played.
                    if (holder.room.awaitingBot()) {
                        val turn = holder.room.game
                        if (holder.botTurnOf !== turn) {
                            holder.botTurnOf = turn
                            holder.nextBotMoveAt = now + botThink()
                        } else if (now >= holder.nextBotMoveAt) {
                            output += holder.room.stepBot()
                        }
                    }
                    if (output != Room.Output.NOTHING) publish(holder, output, records)
                    // The café around a match in play: the server picks each moment, so
                    // everybody at the table hears the man at the next table shout together.
                    val playing = holder.room.game?.let { it.phase != Phase.MATCH_OVER } == true
                    if (!playing) {
                        holder.nextCafeAt = 0L
                    } else if (holder.nextCafeAt == 0L) {
                        holder.nextCafeAt = now + com.teera.core.CafeScript.firstGap()
                    } else if (now >= holder.nextCafeAt) {
                        holder.nextCafeAt = now + com.teera.core.CafeScript.nextGap()
                        val moment = com.teera.core.CafeScript.next()
                        if (moment.isNotEmpty()) launch {
                            var at = 0L
                            for (sound in moment) {
                                delay(sound.afterMs - at)
                                at = sound.afterMs
                                val message = ServerMessage.CafeSound(sound.name)
                                holder.sessions.values.forEach { it.trySend(message) }
                            }
                        }
                    }
                    // The table is waiting on somebody who is not looking: call them back,
                    // once while they are gone (not once a turn), and not again for a while.
                    holder.calledBack.removeIf { !holder.room.isAbsent(it) }
                    val absent = holder.room.absentActing()
                    if (absent != null && absent !in holder.calledBack &&
                        now - (holder.lastCalledAt[absent] ?: 0L) >= CALL_BACK_GAP_MS
                    ) {
                        holder.calledBack += absent
                        holder.lastCalledAt[absent] = now
                        pusher.notify(
                            absent, "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب",
                            mapOf("code" to holder.room.code, "kind" to "turn", "say" to "turn"),
                        )
                    }
                } finally {
                    holder.lock.unlock()
                }
            }
            registry.evictIdle(IDLE_ROOM_MS)
            registry.soloRuns.expired().forEach(records::soloPlayed)
            val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Baghdad")).toString()
            if (today != peakDay) { peakDay = today; peak = 0 }
            peak = maxOf(peak, registry.online.size)
        }
    }

    routing {
        get("/health") {
            // Whether the books and notifications are set up, so a deploy can be checked from outside.
            val books = if (records === Records.NONE) "off" else "on"
            val push = if (pusher === Pusher.NONE) "off" else "on"
            call.respondText("ok rooms=${registry.size()} records=$books push=$push")
        }

        // Rooms still waiting for players. A phone hosting on the Wi-Fi only ever has one,
        // so a friend who typed the host's address can find it without a code.
        // What the developer's ads link to (Ads.kt).
        adLinks(records)
        inviteLinks(records)
        seo()
        // The widget's «استلمها»: the day's visit without opening the game (item 28).
        widgetVisit(records, progress) { admin.settings.app }

        roomLinks(records = records, live = {
            LiveCount(
                online = registry.online.size,
                playing = registry.all().count { h -> h.room.game?.let { it.phase != Phase.MATCH_OVER } == true },
            )
        })

        // Google and Facebook in the browser, for Windows, the web and the iPhone.
        browserSignIn { identities.keys }

        // The developer's numbers: signed in with Google or a username (AdminAuth), never a password in the address.
        get("/admin") {
            call.response.headers.append("Cache-Control", "no-store")
            call.response.headers.append("Referrer-Policy", "no-referrer")
            val ip = call.clientIp()
            val given = call.request.queryParameters["key"]?.trim().orEmpty()
            val gate = when {
                auth.allows(call) && (given.isEmpty() || auth.valid(call.request.cookies[AdminAuth.COOKIE])) -> null
                auth.keyMode && auth.key.isEmpty() -> AdminGate.NOT_SET
                auth.keyMode && auth.key.length < 6 -> AdminGate.TOO_SHORT
                given.isNotEmpty() && auth.keyMode && auth.lockedFor(ip) > 0 -> AdminGate.LOCKED
                // The old link with ?key=, while nothing else is set: it opens, and leaves a session behind.
                given.isNotEmpty() && auth.keyMode && auth.checkKey(ip, given) -> {
                    call.response.headers.append("Set-Cookie", AdminAuth.cookie(auth.open()))
                    null
                }
                given.isNotEmpty() && auth.keyMode -> AdminGate.WRONG
                else -> AdminGate.ASK
            }
            if (gate != null) {
                // A wrong guess waits, so the password cannot be guessed quickly.
                if (gate == AdminGate.WRONG) kotlinx.coroutines.delay(1_500)
                val status = when (gate) {
                    AdminGate.ASK -> io.ktor.http.HttpStatusCode.OK
                    AdminGate.WRONG, AdminGate.NOT_ALLOWED -> io.ktor.http.HttpStatusCode.Forbidden
                    AdminGate.LOCKED -> io.ktor.http.HttpStatusCode.TooManyRequests
                    else -> io.ktor.http.HttpStatusCode.ServiceUnavailable
                }
                call.respondText(
                    adminGatePage(gate, auth, identities.keys?.googleClientId.orEmpty(), auth.lockedFor(ip)),
                    ContentType.Text.Html, status,
                )
                return@get
            }
            call.respondText(
                adminPage(AdminOverview(liveNow(registry, peak), records.adminStats(), admin.settings), adminKeyBanner(auth)),
                ContentType.Text.Html,
            )
        }

        // The door's forms post here, so nothing secret is in an address or a browser's history.
        suspend fun io.ktor.server.application.ApplicationCall.adminDoor(opened: Boolean, ip: String, refused: AdminGate, who: String = "") {
            response.headers.append("Cache-Control", "no-store")
            if (opened) {
                response.headers.append("Set-Cookie", AdminAuth.cookie(auth.open(who)))
                respondRedirect("/admin", permanent = false)
            } else {
                kotlinx.coroutines.delay(1_500)
                val gate = if (auth.lockedFor(ip) > 0) AdminGate.LOCKED else refused
                val status = if (gate == AdminGate.LOCKED) io.ktor.http.HttpStatusCode.TooManyRequests else io.ktor.http.HttpStatusCode.Forbidden
                respondText(adminGatePage(gate, auth, identities.keys?.googleClientId.orEmpty(), auth.lockedFor(ip)), ContentType.Text.Html, status)
            }
        }
        post("/admin/login") {
            val ip = call.clientIp()
            val form = runCatching { call.receiveParameters() }.getOrNull()
            if (auth.lockedFor(ip) > 0) return@post call.adminDoor(false, ip, AdminGate.LOCKED)
            val key = form?.get("key")?.trim().orEmpty()
            val opened = if (key.isNotEmpty()) auth.checkKey(ip, key)
            else auth.checkPassword(ip, form?.get("user").orEmpty(), form?.get("password").orEmpty())
            call.adminDoor(opened, ip, AdminGate.WRONG, who = if (key.isNotEmpty()) "ADMIN_KEY" else form?.get("user").orEmpty().trim())
        }
        post("/admin/login/google") {
            val ip = call.clientIp()
            val token = runCatching { call.receiveParameters()["credential"] }.getOrNull().orEmpty()
            if (auth.lockedFor(ip) > 0) return@post call.adminDoor(false, ip, AdminGate.LOCKED)
            val email = if (auth.emails.isEmpty() || token.length !in 20..8192) null
            else identities.check("google", token)?.key
            call.adminDoor(auth.checkGoogle(ip, email), ip, AdminGate.NOT_ALLOWED, who = email.orEmpty().trim().lowercase())
        }
        post("/admin/logout") {
            val token = call.request.cookies[AdminAuth.COOKIE]
            if (auth.valid(token)) auth.loggedOut(call.clientIp())
            auth.close(token)
            call.response.headers.append("Set-Cookie", AdminAuth.cookie(""))
            call.respondRedirect("/admin", permanent = false)
        }

        // The page's controls; they answer only to a signed-in session.
        adminApi(AdminContext(registry, records, pusher, admin, auth, peak = { peak }))

        get("/rooms") {
            val open = if (!listRooms) emptyList() else registry.all().filter { !it.room.isStarted }.map { it.room.code }
            call.respondText(
                Protocol.json.encodeToString(ListSerializer(String.serializer()), open),
                ContentType.Application.Json,
            )
        }

        webSocket("/ws") {
            var playerId: String? = null
            var name = "Player"
            var avatar = ""
            var photo: String? = null
            var holder: RoomRegistry.Holder? = null
            // An app too old to show the update window: it may say hello, but not sit at a table.
            var tooOld = false
            var appVersion = 0
            // The build as the books keep it, platform included (see [IOS_BUILD_BASE]).
            var bookedVersion = 0
            var wrongPasswords = 0
            var device = ""
            var platform = ""
            // When this connection said hello, for the length of the sitting (the developer's numbers).
            var helloAt = 0L
            // Problems and suggestions sent recently, so one phone cannot flood the inbox.
            val feedbackSent = ArrayDeque<Long>()

            suspend fun fail(code: ErrorCode, message: String) =
                send(Protocol.encode(ServerMessage.Failure(code, message)))

            // Old apps show the words of an INTERNAL failure without closing: that is how they hear it.
            suspend fun refuseOld() = fail(
                ErrorCode.INTERNAL,
                "نسختك قديمة وما تشتغل بعد. نزّل النسخة الجديدة (${LatestApp.name}) من: ${call.request.host()}/download",
            )

            // The line's allowances (voice, and item 25's message limit) and this device's key, in one
            // object: every value kept across the whole connection is saved again at each of this
            // handler's many waits, and the handler sits near the JVM's 64 KB limit for one method.
            val line = LineGuard()

            /** One line on the developer's sign-in page (SignInRow). */
            fun logSignIn(method: String, account: String, ok: Boolean, note: String = "") = records.signedIn(
                SignInRow(System.currentTimeMillis(), playerId.orEmpty(), name, method, account.take(120), ok, platform, device.take(80), note.take(120)),
            )

            /** Google or Facebook vouched for somebody, or did not: answered like a password sign-in. */
            suspend fun signInWith(provider: String, token: String) {
                if (wrongPasswords >= MAX_WRONG_PASSWORDS) {
                    trySend(ServerMessage.AccountAnswer(false, "حاولت هواية، سكّر اللعبة وحاول بعدين"))
                    return
                }
                val who = if (token.length in 20..8192) identities.check(provider, token) else null
                if (who == null) {
                    wrongPasswords++
                    logSignIn(provider, "", false, "ما انقبل")
                    trySend(ServerMessage.AccountAnswer(false, "ما گدرنا نتأكد من الحساب، حاول مرة ثانية"))
                    return
                }
                val kept = records.account(who.key)
                // Kept on the account, fresh each sign-in (a player can take a permission back);
                // before the answer, so the account has it by the time the app hears.
                if (kept != null && who.profile.isNotBlank()) records.saveProfile(who.key, who.profile)
                when {
                    // Kept already, on this device or another: be that player.
                    kept != null -> {
                        playerKeys.addDevice(kept.playerId, line.deviceKey)
                        logSignIn(provider, who.shown, true, "رجع لحسابه")
                        trySend(
                            ServerMessage.AccountAnswer(
                                true, "هلا ${kept.name.ifBlank { who.name }}! رجعلك حسابك", email = who.shown,
                                playerId = kept.playerId, name = kept.name, avatar = kept.avatar,
                            ),
                        )
                    }
                    // New: this player is kept under it from now on. No password can
                    // open it ("social:" never matches a password's hash).
                    records.saveAccount(who.key, playerId!!, "social:$provider") -> {
                        if (who.profile.isNotBlank()) records.saveProfile(who.key, who.profile)
                        logSignIn(provider, who.shown, true, "حساب جديد")
                        trySend(ServerMessage.AccountAnswer(true, "انحفظ حسابك على ${who.shown}. بأي جهاز ادخل بيه ويرجعلك كلشي", email = who.shown))
                    }
                    else -> {
                        logSignIn(provider, who.shown, false, "ما انحفظ")
                        trySend(ServerMessage.AccountAnswer(false, "ما انحفظ الحساب، حاول بعدين"))
                    }
                }
            }

            try {
                incoming.consumeEach { frame ->
                    // Table talk: binary, passed straight on without being opened.
                    if (frame is Frame.Binary) {
                        relayVoice(holder, playerId, frame.data, line.voice)
                        return@consumeEach
                    }
                    val text = (frame as? Frame.Text)?.readText() ?: return@consumeEach
                    if (!line.messages.take()) {
                        if (line.messages.flooding) close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "too fast"))
                        return@consumeEach
                    }
                    val message = try {
                        Protocol.decodeClient(text)
                    } catch (e: Exception) {
                        log.debug("bad frame: {}", e.message)
                        // A message from an app newer than this server reads as JSON with a
                        // type: say so, rather than that it was garbled, so the app need not
                        // show anybody an error for a feature the server is about to get.
                        val newer = runCatching {
                            (Protocol.json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject)?.containsKey("t") == true
                        }.getOrDefault(false)
                        if (newer) fail(ErrorCode.UNSUPPORTED, "This server does not know that message yet")
                        else fail(ErrorCode.BAD_MESSAGE, "Could not read that message")
                        return@consumeEach
                    }

                    // Everything except the handshake needs an identified player.
                    if (message !is ClientMessage.Hello && playerId == null) {
                        fail(ErrorCode.BAD_MESSAGE, "Say hello first")
                        return@consumeEach
                    }
                    val me = playerId

                    // Too old to be told of updates: no table, no tournament, until it is updated.
                    if (tooOld && (message is ClientMessage.CreateRoom || message is ClientMessage.JoinRoom ||
                            message is ClientMessage.CreateTournament)) {
                        refuseOld()
                        return@consumeEach
                    }

                    when (message) {
                        is ClientMessage.Hello -> {
                            if (message.version != Protocol.VERSION) {
                                fail(ErrorCode.VERSION_MISMATCH, "Update the app to keep playing")
                                close(CloseReason(CloseReason.Codes.NORMAL, "version"))
                                return@consumeEach
                            }
                            // The client keeps its id between runs so a reconnect finds its seat;
                            // the device's key decides whether it may be that player (PlayerKeys).
                            val who = helloIdentity(playerKeys, message.playerId, message.key)
                            if (who.close) {
                                fail(ErrorCode.INTERNAL, who.words.orEmpty())
                                close(CloseReason(CloseReason.Codes.NORMAL, "key"))
                                return@consumeEach
                            }
                            playerId = who.id
                            line.deviceKey = message.key
                            who.words?.let { fail(ErrorCode.INTERNAL, it) }
                            name = message.name.trim().take(24).ifEmpty { "Player" }
                            avatar = message.avatar.take(12).filter { it.isLetterOrDigit() || it == ':' }
                            photo = message.photo?.takeIf { avatar == "photo" && it.length <= MAX_PHOTO_CHARS }
                            // The photo is kept with the player (point 9), so the account brings it to
                            // any phone; a phone that says "photo" without one gets it back.
                            val claimed = who.id.takeIf { it == message.playerId?.trim() }
                            // One look in the books for the kept photo and the name (NameBook).
                            helloLookUp(this, records, names, playerId!!, claimed, name, avatar, photo).let { name = it.name; if (it.photo != null) photo = it.photo }
                            if (avatar == "photo" && photo == null) avatar = ""
                            // The iPhone and Windows apps count their own builds and are updated
                            // their own way: never measured against Android's numbers, never sent the APK.
                            val ios = message.platform != "android"
                            platform = message.platform.take(12)
                            tooOld = !ios && message.appVersion < OLDEST_PLAYABLE_APP
                            appVersion = if (ios) LatestApp.code else message.appVersion
                            if (admin.isBanned(playerId)) {
                                fail(ErrorCode.INTERNAL, BANNED_WORDS)
                                close(CloseReason(CloseReason.Codes.NORMAL, "banned"))
                                return@consumeEach
                            }
                            registry.arrived(playerId!!, name, avatar, this)
                            friendWatch.arrived(playerId!!, name)

                            // The books keep each platform's builds apart: 10000+n is iOS build n,
                            // 20000+n Windows build n, 30000+n the web's.
                            val booked = when (message.platform) {
                                "ios" -> IOS_BUILD_BASE + message.appVersion
                                "windows" -> WINDOWS_BUILD_BASE + message.appVersion
                                "web" -> WEB_BUILD_BASE + message.appVersion
                                else -> message.appVersion
                            }
                            bookedVersion = booked
                            device = message.device.take(80)
                            // The developer's numbers (Tallies.kt): an opening, by platform, build and country.
                            if (helloAt == 0L) {
                                helloAt = System.currentTimeMillis()
                                val on = platform.ifBlank { "android" }
                                records.track(Tallies.OPEN, on, playerId!!)
                                records.track(Tallies.BUILD, "$on:${message.appVersion}", playerId!!)
                                Tallies.region(message.region)?.let { records.track(Tallies.REGION, it, playerId!!) }
                            }
                            records.playerSeen(playerId!!, name, avatar, booked, device)
                            // A first opening right after a click on an ad: that ad's install.
                            records.adFollow("install", Ads.visitorOf(call), platform.ifBlank { "android" }, playerId!!)
                            // A day's visit: the run of days, and a cup for each full week.
                            val visitor = playerId!!
                            launch {
                                val economy = admin.settings.app.economy
                                profiles.frameOf(visitor).let { if (it.isEmpty()) registry.frames.remove(visitor) else registry.frames[visitor] = it }
                                val freezes = progress.freezes(visitor, economy)
                                progress.seen(visitor, economy)
                                records.dailyVisit(visitor, freezes)?.let { daily ->
                                    registry.cups[visitor] = daily.cups
                                    if (daily.froze > 0) progress.useFreezes(visitor, daily.froze, economy)
                                    // The day's dinars, more each day of the run (Economy.dailyDinars).
                                    val gift = dailyDinars(daily.streak, economy)
                                    val wallet = if (gift > 0) records.addDinars(visitor, gift) else null
                                    trySend(
                                        daily.copy(
                                            top = records.topStreaks(TOP_STREAKS), dinars = if (wallet != null) gift else 0,
                                            freezes = freezes - daily.froze, tomorrow = dailyDinars(daily.streak + 1, economy),
                                        ),
                                    )
                                    if (wallet != null) records.wallet(visitor)?.let { (dinars, opened) -> trySend(ServerMessage.Wallet(dinars, opened)) }
                                } ?: records.cupsOf(listOf(visitor))[visitor]?.let { registry.cups[visitor] = it }
                                trySend(ServerMessage.Progress(progress.view(visitor, economy), progress.takeNote(visitor)))
                            }
                            trySend(ServerMessage.Welcome(playerId!!))
                            identities.keys?.let { trySend(it) }
                            // The developer's switches (ads, unlocks, ratings), and the player's dinars.
                            trySend(ServerMessage.Config(admin.settings.app))
                            launch {
                                // A new player who opened a friend's invite link: theirs.
                                records.inviteByVisit(Ads.visitorOf(call), visitor)
                                records.wallet(visitor)?.let { (dinars, opened) -> registry.opened[visitor] = opened.toSet(); trySend(ServerMessage.Wallet(dinars, opened)) }
                            }
                            // Apps before 1.4.1 cannot show an update window, but they do
                            // show the words of an error: that is how they hear of it.
                            if (tooOld) refuseOld() else updateNews(message, ios, admin)?.let { trySend(it) }
                        }

                        is ClientMessage.CreateRoom -> {
                            val problems = message.rules.validate()
                            if (problems.isNotEmpty()) {
                                fail(ErrorCode.INVALID_RULES, problems.joinToString("; "))
                                return@consumeEach
                            }
                            holder?.let { detach(it, me!!) }
                            val created = registry.create(me!!, message.rules)
                            holder = created
                            created.sessions[me] = this
                            created.lock.withLock {
                                publish(created, created.room.join(me, name, avatar), records)
                            }
                            swapPhotos(created, me, photo)
                        }

                        is ClientMessage.JoinRoom -> {
                            val target = registry.find(message.code)
                                ?: if (message.rejoin && registry.isCode(message.code)) registry.reopen(message.code, me!!) else null
                            if (target == null) {
                                fail(ErrorCode.ROOM_NOT_FOUND, "No room with the code ${message.code.uppercase()}")
                                return@consumeEach
                            }
                            val refused = target.lock.withLock { target.room.refusal(me!!) }
                            if (refused != null) {
                                fail(
                                    refused,
                                    if (refused == ErrorCode.KICKED) "صاحب الغرفة طلّعك من هالغرفة"
                                    else "الغرفة مقفولة، تحتاج عزيمة من واحد بيها",
                                )
                                return@consumeEach
                            }
                            holder?.let { detach(it, me!!) }
                            holder = target
                            target.sessions[me!!] = this
                            target.lock.withLock {
                                publish(target, target.room.join(me, name, avatar), records)
                                // Called by «تعال العب»: straight into the table, a bot's chair if it is playing.
                                if (target.room.matchmade) Matchmaker.seat(target, me, records)
                            }
                            swapPhotos(target, me!!, photo)
                            // Come to watch a game going on: the «تفرّج» mission.
                            val watching = target.room.game?.let { g -> g.seats.none { it.playerId == me } } == true
                            if (watching) launch {
                                val economy = admin.settings.app.economy
                                if (progress.did(me!!, name, avatar, economy, listOf(Deed(com.teera.core.MissionKind.WATCH)))) {
                                    tellProgress(progress, registry, records, me!!, economy)
                                }
                            }
                        }

                        // Answered anywhere, in a room or not: the app pings to keep a
                        // free host from putting the server to sleep mid-match.
                        ClientMessage.Ping -> trySend(ServerMessage.Pong)

                        // Friends: who is around, who a code belongs to, and invitations.
                        is ClientMessage.WhoIsOnline -> {
                            friendWatch.listed(me!!, message.playerIds)
                            trySend(ServerMessage.Online(message.playerIds.take(200).filter { registry.online.containsKey(it) }))
                        }
                        is ClientMessage.SetNotify -> (pusher as? NotifyGate)?.set(me!!, message.prefs)
                        is ClientMessage.FindPlayer -> {
                            val found = registry.byShortCode(message.shortCode)
                            trySend(
                                if (found == null) ServerMessage.PlayerFound(message.shortCode.uppercase())
                                else ServerMessage.PlayerFound(message.shortCode.uppercase(), found.first, found.second.name, found.second.avatar),
                            )
                        }
                        // Problems, suggestions and reports, out of line: this function is at the JVM's size limit.
                        is ClientMessage.Feedback, is ClientMessage.ReportPlayer ->
                            feedback(message, me!!, name, bookedVersion, device, feedbackSent, records)

                        // Gone for good: the records first, then whatever this server holds of them.
                        ClientMessage.DeleteAccount -> {
                            val who = me!!
                            // Out of the room as if they had left it: a bot takes the chair.
                            holder?.let { current ->
                                current.lock.withLock {
                                    handleInRoom(current, who, ClientMessage.LeaveRoom)?.let { publish(current, it, records) }
                                }
                                current.sessions.remove(who)
                            }
                            holder = null
                            registry.forget(who)
                            val ok = records.deletePlayer(who)
                            if (ok) playerKeys.forget(who)
                            trySend(ServerMessage.AccountDeleted(ok))
                        }

                        is ClientMessage.Invite -> {
                            val target = registry.online[message.playerId]
                            val code = message.code.uppercase().filter(Char::isLetterOrDigit).take(8)
                            // Invited from inside the room: a locked room lets them in.
                            holder?.takeIf { it.room.code == code }?.let { here ->
                                here.lock.withLock { here.room.invited(message.playerId) }
                            }
                            val invite = ServerMessage.Invited(me!!, name, avatar, code)
                            target?.sessions?.forEach { it.trySend(invite) }
                            // Not in the app: their phone hears of it anyway, if it can.
                            val pushed = target == null && pusher.canReach(message.playerId)
                            if (pushed) {
                                pusher.notify(message.playerId, "عزيمة على طيرة", "$name يعزمك على طاولته", mapOf("code" to code, "kind" to "room", "say" to "room", "w_name" to name))
                            }
                            trySend(ServerMessage.InviteSent(message.playerId, delivered = target != null, pushed = pushed))
                        }
                        is ClientMessage.PushToken -> if (message.token.length in 20..4096) pusher.remember(me!!, message.token)
                        is ClientMessage.Reminders -> records.setReminders(me!!, message.on)
                        // The in-game ad: one row per step, counted per player on the ads page.
                        is ClientMessage.Unlock -> launch { unlockWithDinars(message, me!!, records, admin.settings.app, registry) }
                        is ClientMessage.UseInvite -> launch { useInvite(message, me!!, records, registry) }
                        // «العب ويا ناس», out of line: this function is at the JVM's size limit.
                        ClientMessage.FindMatch, ClientMessage.MatchAfterAd, ClientMessage.PayMatch ->
                            findMatch(message, me!!, name, avatar, photo, holder, { admin.settings.app }, progress, records, registry, pusher, serverScope)?.let { holder = it }
                        is ClientMessage.AppEvent -> appEvent(message.name, me!!, name, avatar, platform, records, progress, registry, admin, pusher)
                        ClientMessage.AskProgress -> launch {
                            trySend(ServerMessage.Progress(progress.view(me!!, admin.settings.app.economy), progress.takeNote(me!!)))
                        }
                        is ClientMessage.ClaimMission -> launch {
                            val economy = admin.settings.app.economy
                            val got = progress.claimMission(me!!, message.id.take(20), economy, name, avatar)
                            tellProgress(progress, registry, records, me!!, economy, wallet = true, note = got?.let { "أخذت $it دينار 🪙" }.orEmpty())
                        }
                        ClientMessage.ClaimChest -> launch {
                            val economy = admin.settings.app.economy
                            val got = progress.claimChest(me!!, economy)
                            tellProgress(progress, registry, records, me!!, economy, wallet = true, note = got?.let { "انفتح الصندوق! $it دينار 🎁" }.orEmpty())
                        }
                        ClientMessage.BuyFreeze -> launch {
                            val economy = admin.settings.app.economy
                            val ok = progress.buyFreeze(me!!, economy)
                            tellProgress(progress, registry, records, me!!, economy, wallet = true, note = if (ok) "اشتريت تجميد ❄️ يحفظ سلسلتك يوم" else "ما تكدر هسه: دنانيرك ما تكفي أو عندك الحد")
                        }
                        is ClientMessage.ClaimStep -> launch {
                            val economy = admin.settings.app.economy
                            val step = progress.claimStep(me!!, message.at, message.pass, economy, message.goal)
                            tellProgress(progress, registry, records, me!!, economy, wallet = true, note = step?.let { "وصلتك: ${it.text} 🎉" }.orEmpty())
                        }
                        // Its handling lives outside: this handler is near the JVM's 64 KB method limit.
                        ClientMessage.AdWatched -> launch { payAdWatched(progress, registry, records, me!!, admin.settings.app.economy) }
                        ClientMessage.DoubleWin -> launch { doubleWin(progress, registry, records, me!!, admin.settings.app.economy) }
                        is ClientMessage.Purchased -> launch { purchased(message, me!!, records, purchaseCheck) }

                        is ClientMessage.AdSeen -> if (message.step in IN_GAME_AD_STEPS) {
                            records.adEvent(message.step, IN_GAME_AD, me!!, platform.ifBlank { "android" }, me)
                        }

                        is ClientMessage.Tapped -> Tallies.tap(message.what, message.step)?.let { dim ->
                            records.track(Tallies.TAP, dim, me!!)
                        }

                        is ClientMessage.CheckName -> launch { trySend(names.check(me!!, message.name.take(40))) }
                        is ClientMessage.ClaimName -> launch {
                            val answer = names.claim(me!!, message.name.take(40), name)
                            if (answer.ok && answer.name != name) {
                                name = answer.name
                                registry.arrived(me, name, avatar, this@webSocket)
                                records.playerSeen(me, name, avatar, bookedVersion, device)
                            }
                            trySend(answer)
                        }
                        is ClientMessage.AskProfile -> launch {
                            val target = message.playerId.ifBlank { me!! }.take(64)
                            val present = registry.online[target]
                            val name = present?.name ?: records.players(target, 5).firstOrNull { it.id == target }?.name.orEmpty()
                            trySend(ServerMessage.Profile(profiles.profile(me!!, target, name, present?.avatar.orEmpty(), com.teera.core.shortCodeOf(target))))
                        }
                        is ClientMessage.Like -> launch {
                            if (!admin.settings.app.features.likes) return@launch
                            val answer = profiles.like(me!!, message.playerId.take(64))
                            trySend(answer)
                            if (answer.ok) pusher.notify(answer.playerId, "لايك على البروفايل", "$name عجبه بروفايلك ❤️", mapOf("kind" to "like", "say" to "like", "w_name" to name))
                        }
                        is ClientMessage.GiftItem -> launch { giftItem(message, me!!, name, records, admin.settings.app, registry, pusher) }
                        is ClientMessage.Gift -> launch {
                            val answer = profiles.gift(me!!, message.playerId.take(64), message.dinars, admin.settings.app)
                            trySend(answer)
                            if (answer.ok) {
                                records.wallet(me!!)?.let { (dinars, opened) -> trySend(ServerMessage.Wallet(dinars, opened)) }
                                val wallet = records.wallet(answer.playerId)
                                val there = registry.online[answer.playerId]
                                if (there != null && wallet != null) there.sessions.forEach { it.trySend(ServerMessage.Wallet(wallet.first, wallet.second)) }
                                pusher.notify(
                                    answer.playerId, "$name دزلك هدية 🎁", "وصلتك ${message.dinars} دينار",
                                    mapOf("kind" to "gift", "say" to "gift", "w_name" to name, "w_n" to "${message.dinars}"),
                                )
                            }
                        }
                        is ClientMessage.SetFrame, is ClientMessage.BuyFrame -> launch {
                            if (!admin.settings.app.features.frames) return@launch
                            val answer = when (message) {
                                is ClientMessage.BuyFrame -> profiles.buy(me!!, message.frame.take(24))
                                else -> profiles.wear(me!!, (message as ClientMessage.SetFrame).frame.take(24))
                            }
                            trySend(answer)
                            if (answer.ok) {
                                if (answer.why.isEmpty()) registry.frames.remove(me!!) else registry.frames[me!!] = answer.why
                                if (message is ClientMessage.BuyFrame) records.wallet(me!!)?.let { (dinars, opened) -> trySend(ServerMessage.Wallet(dinars, opened)) }
                            }
                        }
                        is ClientMessage.AskHouseAd -> launch { trySend(HouseAds.media(records, message.id)) }

                        is ClientMessage.SaveAccount -> {
                            val email = Accounts.cleanEmail(message.email)
                            val problem = Accounts.passwordProblem(message.password)
                            val answer = when {
                                email == null -> ServerMessage.AccountAnswer(false, "الإيميل مو مضبوط")
                                problem != null -> ServerMessage.AccountAnswer(false, problem)
                                else -> {
                                    val secret = withContext(Dispatchers.Default) { Accounts.secretOf(message.password) }
                                    if (records.saveAccount(email, me!!, secret)) {
                                        logSignIn("email", email, true, "حفظ حساب")
                                        ServerMessage.AccountAnswer(true, "انحفظ حسابك على $email. بأي جهاز ادخل بيه ويرجعلك كلشي", email = email)
                                    } else {
                                        ServerMessage.AccountAnswer(false, "هذا الإيميل مستعمل لحساب ثاني")
                                    }
                                }
                            }
                            trySend(answer)
                        }

                        is ClientMessage.SignIn -> {
                            // A handful of wrong passwords, then nothing more from this connection.
                            if (wrongPasswords >= MAX_WRONG_PASSWORDS) {
                                trySend(ServerMessage.AccountAnswer(false, "حاولت هواية، سكّر اللعبة وحاول بعدين"))
                                return@consumeEach
                            }
                            val email = Accounts.cleanEmail(message.email)
                            if (email != null && signInGuard.locked(email)) {
                                trySend(ServerMessage.AccountAnswer(false, "حاولت هواية، سكّر اللعبة وحاول بعدين"))
                                return@consumeEach
                            }
                            val kept = email?.let { records.account(it) }
                            val right = kept != null && withContext(Dispatchers.Default) { Accounts.matches(message.password, kept.secret) }
                            if (kept == null || !right) {
                                wrongPasswords++
                                email?.let(signInGuard::wrong)
                                logSignIn("email", email ?: message.email.take(60), false, if (kept == null) "ماكو حساب بهذا الإيميل" else "رمز غلط")
                                trySend(ServerMessage.AccountAnswer(false, "الإيميل أو الرمز غلط"))
                            } else {
                                playerKeys.addDevice(kept.playerId, line.deviceKey)
                                signInGuard.right(email!!)
                                logSignIn("email", email!!, true, "رجع لحسابه")
                                trySend(
                                    ServerMessage.AccountAnswer(
                                        true, "هلا ${kept.name}! رجعلك حسابك", email = email!!,
                                        playerId = kept.playerId, name = kept.name, avatar = kept.avatar,
                                    ),
                                )
                            }
                        }

                        is ClientMessage.SignInWith -> if (message.provider == "browser") {
                            // Windows, the web and the iPhone sign in on a page of this server in
                            // the browser (BrowserSignIn); the app waits here for what it hands over.
                            val key = message.token
                            if (BrowserSignIn.validKey(key)) launch {
                                val handed = BrowserSignIn.await(key)
                                if (handed == null) {
                                    trySend(ServerMessage.AccountAnswer(false, "ما كمّلت الدخول بالمتصفح. حاول مرة ثانية"))
                                } else {
                                    signInWith(handed.first, handed.second)
                                }
                            }
                        } else {
                            signInWith(message.provider, message.token)
                        }

                        // The day's page opened from the menu: the run as it stands, nothing counted.
                        ClientMessage.AskDaily -> launch {
                            val now = records.dailyNow(me!!) ?: ServerMessage.Daily(0, 0)
                            trySend(now.copy(top = records.topStreaks(TOP_STREAKS)))
                        }

                        is ClientMessage.PlayingSolo ->
                            if (message.on) {
                                registry.solo[me!!] = this
                                // An app that keeps its own books sends the games itself (SoloGames).
                                if (!message.keeps) registry.soloRuns.satDown(me, name, bookedVersion, device)
                            } else {
                                registry.solo.remove(me!!, this)
                                registry.soloRuns.gotUp(me)?.let(records::soloPlayed)
                            }

                        // Games against the bots kept on the phone, maybe played with no internet.
                        is ClientMessage.SoloGames ->
                            trySend(soloGames(message, me!!, name, avatar, bookedVersion, device, records, progress, registry, admin))

                        // Tournaments: a bracket of pairs, each match played in its own room.
                        is ClientMessage.CreateTournament -> {
                            val made = com.teera.core.Tournament.create(
                                tournaments.newId(), message.name, me!!, message.teams, System.currentTimeMillis(),
                            )
                            if (made == null) {
                                fail(ErrorCode.BAD_MESSAGE, "البطولة لازم تكون 4 أو 8 أو 16 فريق، وكل فريق إله اسم")
                            } else {
                                tournaments.put(made)
                                trySend(ServerMessage.TournamentIs(made.id, made))
                            }
                        }
                        is ClientMessage.AskTournament -> trySend(ServerMessage.TournamentIs(message.id.uppercase(), tournaments.get(message.id)))
                        is ClientMessage.SetTournamentWinner -> {
                            val t = tournaments.get(message.id)
                            val updated = t?.takeIf { it.creatorId == me }?.withWinner(message.round, message.index, message.team)
                            if (updated != null) tournaments.put(updated)
                            trySend(ServerMessage.TournamentIs(message.id.uppercase(), updated ?: t))
                        }
                        is ClientMessage.PlayTournamentMatch -> {
                            val t = tournaments.get(message.id)
                            val match = t?.rounds?.getOrNull(message.round)?.getOrNull(message.index)
                            if (t == null || match?.a == null || match.b == null || match.winner != null) {
                                fail(ErrorCode.BAD_MESSAGE, "هالمباراة مو جاهزة تنلعب")
                                return@consumeEach
                            }
                            // Already being played: go to that room.
                            val open = match.roomCode?.let { registry.find(it) }
                            val target = open ?: registry.create(me!!, com.teera.core.Rules.DEFAULT).also { made ->
                                made.lock.withLock {
                                    made.room.teamNames = listOf(t.teams[match.a!!], t.teams[match.b!!])
                                    made.room.tournamentLabel = "${t.name} · ${t.roundName(message.round)}"
                                }
                                val (id, round, index) = Triple(t.id, message.round, message.index)
                                made.onMatchFinished = { losing -> tournaments.matchFinished(id, round, index, losing) }
                                t.withRoom(message.round, message.index, made.room.code)?.let(tournaments::put)
                            }
                            holder?.let { detach(it, me!!) }
                            holder = target
                            target.sessions[me!!] = this
                            target.lock.withLock { publish(target, target.room.join(me, name, avatar), records) }
                            swapPhotos(target, me, photo)
                            tournaments.get(t.id)?.let { trySend(ServerMessage.TournamentIs(it.id, it)) }
                        }
                        // The week's cup, handled out of line: this function is at the JVM's size limit.
                        // The widget's reward (item 28) rides on the same line for the same reason.
                        ClientMessage.AskCup, is ClientMessage.CupSignUp, ClientMessage.CupLeave, ClientMessage.AskInsight, is ClientMessage.WidgetAdded -> cupMessage(cups, registry, records, me!!, name, message)
                        ClientMessage.MyRecord -> trySend(ServerMessage.Record(records.recordOf(me!!)))
                        ClientMessage.AskLeaderboard -> trySend(ServerMessage.LeaderboardIs(records.leaderboard()))
                        is ClientMessage.AskMatch -> trySend(
                            ServerMessage.MatchIs(message.matchId, records.matchDetail(message.matchId.take(36))),
                        )
                        // Apps that can ask to come in see every room; older ones only the open ones.
                        // Open tables are listed for anyone; hidden ones are only counted.
                        ClientMessage.ListLiveGames -> {
                            val every = registry.all().mapNotNull { h -> h.lock.withLock { h.room.liveGame(true, h.ref) } }
                            trySend(
                                ServerMessage.LiveGames(
                                    every.filter { it.open }.sortedByDescending { it.started }.take(50),
                                    hidden = every.count { !it.open },
                                ),
                            )
                        }

                        is ClientMessage.AskToJoin -> {
                            val target = registry.byRef(message.ref)
                            if (target == null) {
                                trySend(ServerMessage.JoinAnswer(yes = false, code = null, roomName = "", by = ""))
                                return@consumeEach
                            }
                            val now = System.currentTimeMillis()
                            val asked = target.asks[me!!]
                            // One request at a time: asking again inside a minute changes nothing.
                            if (asked != null && now - asked < ASK_AGAIN_MS) return@consumeEach
                            val answerers = target.lock.withLock { target.room.answerers() }
                            if (answerers.isEmpty()) {
                                trySend(ServerMessage.JoinAnswer(yes = false, code = null, roomName = "", by = ""))
                                return@consumeEach
                            }
                            target.asks[me] = now
                            val ask = ServerMessage.JoinAsked(me, name, avatar)
                            answerers.forEach { id -> target.sessions[id]?.trySend(ask) }
                        }

                        is ClientMessage.AnswerJoin -> {
                            val current = holder ?: return@consumeEach
                            val inside = current.lock.withLock { me!! in current.room.answerers() }
                            // Answered once, by whoever is first; a late tap changes nothing.
                            if (!inside || current.asks.remove(message.playerId) == null) return@consumeEach
                            if (message.yes) current.lock.withLock { current.room.admit(message.playerId) }
                            val answer = ServerMessage.JoinAnswer(
                                yes = message.yes,
                                code = current.room.code.takeIf { message.yes },
                                roomName = current.room.name,
                                by = name,
                            )
                            registry.online[message.playerId]?.sessions?.forEach { it.trySend(answer) }
                        }

                        else -> {
                            val current = holder
                            if (current == null) {
                                fail(ErrorCode.NOT_IN_ROOM, "Join a room first")
                                return@consumeEach
                            }
                            current.lastActivity = System.currentTimeMillis()
                            current.lock.withLock {
                                handleInRoom(current, me!!, message)?.let { output ->
                                    publish(current, output, records)
                                    // Told they were sent out, they stop hearing the table.
                                    if (message is ClientMessage.Kick && output != Room.Output.NOTHING) {
                                        current.sessions.remove(message.playerId)
                                    }
                                }
                            }
                            if (message is ClientMessage.LeaveRoom) {
                                current.sessions.remove(me)
                                holder = null
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("socket failed", e)
            } finally {
                playerId?.let {
                    if (helloAt > 0) {
                        val minutes = (System.currentTimeMillis() - helloAt) / 60_000
                        records.track(Tallies.MINUTES, platform.ifBlank { "android" }, it, minutes.coerceIn(0, 24 * 60))
                    }
                    registry.left(it, this)
                    // Only the connection the sitting was told on: an old socket closing late does not count.
                    if (registry.solo.remove(it, this)) registry.soloRuns.lostTouch(it)
                }
                val current = holder
                val me = playerId
                // A phone that reconnected has a new socket at the table by now; the old one
                // closing late (a dead mobile line can take most of a minute to notice) must
                // not mark them gone or take their new socket's place.
                if (current != null && me != null && current.sessions.remove(me, this)) {
                    current.lock.withLock { publish(current, current.room.disconnect(me), records) }
                }
                endLineOut(this)
            }
        }
    }
}

/**
 * A problem or a suggestion for the developer, or a player reported for how they behave
 * (into «الإبلاغات»), under one limit per connection so a phone cannot flood the inbox.
 */
private suspend fun WebSocketSession.feedback(
    message: ClientMessage,
    me: String,
    name: String,
    bookedVersion: Int,
    device: String,
    feedbackSent: ArrayDeque<Long>,
    records: Records,
) {
    when (message) {
        is ClientMessage.Feedback -> {
            val now = System.currentTimeMillis()
            while (feedbackSent.isNotEmpty() && now - feedbackSent.first() > FEEDBACK_WINDOW_MS) feedbackSent.removeFirst()
            val text = message.text.trim().take(MAX_FEEDBACK_CHARS)
            val kind = if (message.kind == "idea") "idea" else "problem"
            if (text.length < 2 || feedbackSent.size >= MAX_FEEDBACK_PER_WINDOW) {
                trySend(ServerMessage.FeedbackReceived(ok = false))
                return
            }
            feedbackSent.addLast(now)
            // A picture only if it is a JPEG of sensible size; otherwise the words alone.
            val picture = message.image?.takeIf { it.length <= MAX_FEEDBACK_IMAGE_CHARS }
                ?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
                ?.takeIf { it.size > 3 && it[0] == 0xFF.toByte() && it[1] == 0xD8.toByte() }
            records.saveFeedback(
                FeedbackItem(
                    id = UUID.randomUUID().toString(),
                    playerId = me,
                    name = name,
                    kind = kind,
                    text = text,
                    appVersion = bookedVersion,
                    device = device,
                    roomCode = message.roomCode?.take(8),
                    atEpochMs = now,
                    hasImage = picture != null,
                ),
                picture,
            )
            trySend(ServerMessage.FeedbackReceived(ok = true))
        }

        // A player reported for how they behave: into the developer's «الإبلاغات»,
        // under the same limit as problems and suggestions.
        is ClientMessage.ReportPlayer -> {
            val now = System.currentTimeMillis()
            while (feedbackSent.isNotEmpty() && now - feedbackSent.first() > FEEDBACK_WINDOW_MS) feedbackSent.removeFirst()
            val reason = com.teera.core.REPORT_REASONS.firstOrNull { it.first == message.reason }
                ?: com.teera.core.REPORT_REASONS.last()
            val about = message.playerId.take(64)
            if (about.isBlank() || about == me || feedbackSent.size >= MAX_FEEDBACK_PER_WINDOW) {
                trySend(ServerMessage.FeedbackReceived(ok = false))
                return
            }
            feedbackSent.addLast(now)
            val details = message.text.trim().take(MAX_FEEDBACK_CHARS)
            records.saveFeedback(
                FeedbackItem(
                    id = UUID.randomUUID().toString(),
                    playerId = me,
                    name = name,
                    kind = "player",
                    text = reason.second + if (details.isEmpty()) "" else " — $details",
                    appVersion = bookedVersion,
                    device = device,
                    roomCode = message.roomCode?.take(8),
                    atEpochMs = now,
                    about = about,
                    aboutName = message.name.take(48),
                ),
            )
            trySend(ServerMessage.FeedbackReceived(ok = true))
        }

        else -> Unit
    }
}

/** «بطولة الأسبوع»: where it stands for this player, signing up (alone or by a friend's code) and leaving. */
private fun WebSocketSession.cupMessage(cups: CupDesk, registry: RoomRegistry, records: Records, me: String, name: String, message: ClientMessage) {
    launch {
        // «تحليل لعبك» shares this way out of the session's code, which is at the JVM's size limit.
        if (message == ClientMessage.AskInsight) { trySend(ServerMessage.Insight(Insights.answer(records, me, Insights.app()))); return@launch }
        if (message is ClientMessage.WidgetAdded) return@launch widgetAdded(me, records, cups.settings().widget.reward)
        val answer = when (message) {
            is ClientMessage.CupSignUp -> cups.signUp(me, name, message.partnerCode) { code ->
                val id = registry.byShortCode(code)?.first ?: records.playerByCode(code)
                id?.let { it to (registry.online[it]?.name ?: records.players(it, 5).firstOrNull { p -> p.id == it }?.name ?: code) }
            }
            ClientMessage.CupLeave -> cups.leave(me)
            else -> ServerMessage.Cup(cups.viewFor(me))
        }
        trySend(answer)
    }
}

/** A player's own picture: a small JPEG, base64. About 12 KB is what the app sends. */
private const val MAX_PHOTO_CHARS = 48_000

/** iPhone builds are kept in the books as this plus their own number, apart from Android's. */
const val IOS_BUILD_BASE = 10_000

/** Windows builds likewise. */
const val WINDOWS_BUILD_BASE = 20_000

/** The browser version (/play) likewise. */
const val WEB_BUILD_BASE = 30_000

/** The first app build that can ask to come into a room from the list. */
const val ASK_TO_JOIN_APP = 28

/** Wrong passwords a connection may try before it is refused. */
const val MAX_WRONG_PASSWORDS = 5

/** How long before a request to come in may be sent again. */
private const val ASK_AGAIN_MS = 60_000L

/** A phone may send this many problems or suggestions in [FEEDBACK_WINDOW_MS]. */
private const val MAX_FEEDBACK_PER_WINDOW = 5
private const val FEEDBACK_WINDOW_MS = 10 * 60 * 1000L
private const val MAX_FEEDBACK_CHARS = 1_500
private const val MAX_FEEDBACK_IMAGE_CHARS = 700_000

/**
 * Pictures go round once, not with every view: a newcomer gets everyone else's, and
 * everyone else gets theirs.
 */
private suspend fun WebSocketSession.swapPhotos(holder: RoomRegistry.Holder, me: String, photo: String?) {
    if (photo != null) {
        holder.photos[me] = photo
        val mine = ServerMessage.Avatar(me, photo)
        for ((id, session) in holder.sessions) if (id != me) session.trySend(mine)
    }
    for ((id, theirs) in holder.photos) if (id != me) trySend(ServerMessage.Avatar(id, theirs))
}

/** The most a phone may send in one voice packet; a 40 ms one is about 330 bytes. */
private const val MAX_VOICE_BYTES = 2_048

/**
 * About 25 voice packets a second is a person talking. Allows a burst after a stall,
 * and stops a broken or hostile client from flooding the table.
 */
/** One connection's allowances and its device's key (item 25), held together (see the handler). */
private class LineGuard {
    val voice = VoiceAllowance()
    val messages = MessageAllowance()
    /** This device's own key, from its hello: a sign-in adds it to the account's player. */
    var deviceKey = ""
}

private class VoiceAllowance(private val perSecond: Double = 40.0, private val burst: Double = 60.0) {
    private var tokens = burst
    private var last = System.nanoTime()

    fun take(): Boolean {
        val now = System.nanoTime()
        tokens = minOf(burst, tokens + (now - last) / 1e9 * perSecond)
        last = now
        if (tokens < 1.0) return false
        tokens -= 1.0
        return true
    }
}

/**
 * Passes a voice packet to everybody else in the room, with the speaker's seat in front
 * so their phones know whose ring to light. A listener on a slow line has packets
 * dropped rather than holding the speaker up: late speech is worse than missing speech.
 */
private suspend fun relayVoice(
    holder: RoomRegistry.Holder?,
    playerId: String?,
    payload: ByteArray,
    allowance: VoiceAllowance,
) {
    if (holder == null || playerId == null) return
    if (payload.isEmpty() || payload.size > MAX_VOICE_BYTES || !allowance.take()) return
    val seat = holder.lock.withLock { holder.room.voiceSeatOf(playerId) } ?: return
    val relayed = ByteArray(payload.size + 1)
    relayed[0] = seat.toByte()
    payload.copyInto(relayed, 1)
    for ((id, session) in holder.sessions) {
        if (id != playerId) session.outgoing.trySend(Frame.Binary(true, relayed))
    }
}

/** What a hello finds in the books: the name the player plays under (NameBook) and a kept photo. */
private class HelloLook(val name: String, val photo: String?)

private suspend fun helloLookUp(
    session: WebSocketSession, records: Records, names: NameBook, playerId: String, claimed: String?, said: String, avatar: String, photo: String?,
): HelloLook {
    var found: String? = null
    if (avatar == "photo" && photo == null && claimed != null) {
        found = records.loadBlob(Photos.key(claimed))?.takeIf { it.isNotEmpty() && it.length <= MAX_PHOTO_CHARS }
        found?.let { session.trySend(ServerMessage.Avatar(claimed, it)) }
    } else if (photo != null && claimed != null && Photos.changed(claimed, photo)) {
        records.saveBlob(Photos.key(claimed), photo)
    }
    // The name is the player's own, or another player held it first and they get one close to it
    // (said to their app at once: it shows the choice whenever it hears it).
    val settled = names.hello(playerId, said)
    settled.tell?.let { session.trySend(it) }
    return HelloLook(settled.name, found)
}

/** Books the games against the bots a phone sent that make sense; the ones kept. */
private fun keepSoloGames(records: Records, message: ClientMessage.SoloGames, me: String, name: String, bookedVersion: Int, device: String): List<com.teera.core.SoloGame> {
    val now = System.currentTimeMillis()
    val taken = message.games.take(SOLO_GAMES_AT_ONCE).filter { game ->
        game.endedAt > game.startedAt && game.endedAt - game.startedAt <= SoloRuns.MAX_MS &&
            game.startedAt > now - SOLO_OLDEST_MS && game.startedAt < now + SOLO_CLOCK_SLACK_MS
    }
    for (game in taken) {
        records.soloPlayed(
            SoloRun(
                playerId = me, name = name, appVersion = bookedVersion, device = device,
                startedAt = game.startedAt, endedAt = game.endedAt,
                games = game.games.coerceIn(0, 999), result = game.result.take(8),
                myScore = game.myScore, theirScore = game.theirScore,
                difficulty = game.difficulty.take(8), target = game.target,
                sentAt = now, insight = game.insight,
            ),
        )
    }
    taken.sumOf { it.games.coerceIn(0, 999) }.takeIf { it > 0 }?.let { records.track(Tallies.PLAYED, "bots", me, it.toLong()) }
    return taken
}

/**
 * Whether a newer app is out for the one that said [hello]. The iPhone and Windows apps are
 * told by their own build numbers, and sent to the page that installs them.
 */
private fun updateNews(hello: ClientMessage.Hello, ios: Boolean, admin: AdminState): ServerMessage.UpdateAvailable? = when {
    !ios && hello.appVersion < LatestApp.code -> ServerMessage.UpdateAvailable(
        LatestApp.code, LatestApp.name, if (admin.settings.app.forcePlay) PLAY_URL else apkUrl(),
        required = hello.appVersion < admin.minimumApp(),
    )
    hello.platform == "ios" && hello.appVersion < LATEST_IOS_BUILD -> ServerMessage.UpdateAvailable(
        LATEST_IOS_BUILD, LATEST_APP_NAME, "$SITE_URL/ios",
        required = hello.appVersion < admin.minimumIos(),
    )
    hello.platform == "windows" && hello.appVersion < LATEST_WINDOWS_BUILD -> ServerMessage.UpdateAvailable(
        LATEST_WINDOWS_BUILD, LATEST_APP_NAME, "$SITE_URL/windows",
        required = hello.appVersion < admin.minimumWindows(),
    )
    else -> null
}

/**
 * «العب ويا ناس» (point 12; Ali, 20 Dec): the day's free games, then each one a full rewarded ad
 * ([ClientMessage.MatchAfterAd]) or the developer's price in dinars, paid only when the player
 * says so ([ClientMessage.PayMatch]); until then the app is told the price and offers both.
 * Returns the table the player now sits at, or null when they were not seated.
 */
private suspend fun WebSocketSession.findMatch(
    message: ClientMessage,
    me: String,
    name: String,
    avatar: String,
    photo: String?,
    holder: RoomRegistry.Holder?,
    configOf: () -> com.teera.core.AppConfig,
    progress: ProgressBook,
    records: Records,
    registry: RoomRegistry,
    pusher: Pusher,
    serverScope: kotlinx.coroutines.CoroutineScope,
): RoomRegistry.Holder? {
    val config = configOf()
    if (!config.features.quickPlay) {
        val wallet = records.wallet(me)
        trySend(ServerMessage.Wallet(wallet?.first ?: 0, wallet?.second.orEmpty(), "اللعب ويا ناس متوقف هسه، جرب بعدين"))
        return null
    }
    val economy = config.economy
    val before = records.wallet(me)?.first ?: 0
    // A day ticket («تذكرة اليوم») lets the player play with strangers without limit until midnight.
    val ticket = economy.matchPrice > 0 && com.teera.core.Store.hasTicket(records.wallet(me)?.second.orEmpty(), com.teera.core.Store.dayOf(System.currentTimeMillis()))
    val may = when {
        ticket -> true
        message == ClientMessage.MatchAfterAd -> progress.adMatch(me, economy)
        else -> progress.payForMatch(me, economy, pay = message == ClientMessage.PayMatch)
    }
    if (!may) {
        val wallet = records.wallet(me)
        val dinars = wallet?.first ?: 0
        // Asked to pay without the dinars: said once in words; otherwise the card says it all.
        if (message == ClientMessage.PayMatch) trySend(ServerMessage.Wallet(dinars, wallet?.second.orEmpty(), "دنانيرك ما تكفي. اتفرج إعلان والعب، أو اربح دنانير"))
        trySend(ServerMessage.MatchPrice(economy.matchPrice, dinars, progress.adsLeft(me, economy), economy.freeMatchesPerDay, config.store.dayTicketPrice))
        return null
    }
    if (economy.matchPrice > 0) records.wallet(me)?.let { (dinars, opened) ->
        trySend(ServerMessage.Wallet(dinars, opened, if (dinars < before) "دفعت ${before - dinars} دينار للعبة ويا ناس" else ""))
    }
    val level = Matchmaker.levelOf(registry.cups[me] ?: 0, config)
    holder?.let { detach(it, me) }
    val target = Matchmaker.openTable(registry, level)
        ?: Matchmaker.newTable(registry, me, level, serverScope, records, pusher, configOf)
    target.sessions[me] = this
    target.lock.withLock {
        publish(target, target.room.join(me, name, avatar), records)
        Matchmaker.seat(target, me, records)
    }
    swapPhotos(target, me, photo)
    return target
}

/** Handles the messages that only make sense once a player is seated. */
private fun handleInRoom(holder: RoomRegistry.Holder, playerId: String, message: ClientMessage): Room.Output? {
    val room = holder.room
    return when (message) {
        is ClientMessage.SetRules -> room.setRules(playerId, message.rules)
        is ClientMessage.SetBot -> room.setBot(playerId, message.seat, message.enabled, message.difficulty)
        is ClientMessage.Ready -> room.setReady(playerId, message.ready)
        is ClientMessage.TakeSeat -> room.takeSeat(playerId, message.seat)
        ClientMessage.StartMatch -> {
            holder.nextBotMoveAt = System.currentTimeMillis() + botThink()
            room.start(playerId)
        }
        is ClientMessage.MakeMove -> room.move(playerId, message.move)
        ClientMessage.NextGame -> room.nextGame(playerId)
        ClientMessage.LeaveRoom -> room.leave(playerId)
        is ClientMessage.Chat -> room.chat(playerId, message.text)?.let { chat ->
            Room.Output(direct = room.humanIds().map { it to chat })
        }
        ClientMessage.Ping -> Room.Output(direct = listOf(playerId to ServerMessage.Pong))
        // A voice or sticker the player has not opened is heard by nobody (Store.kt).
        is ClientMessage.SendEmote -> if (holder.registry?.mayUse(playerId, message.emote) == false) null else room.emote(playerId, message.emote)
        ClientMessage.RaiseAlert -> room.raiseAlert(playerId)
        is ClientMessage.ShowHand -> room.showHand(playerId, message.shown)
        is ClientMessage.Watch -> room.watch(playerId, message.seat)
        is ClientMessage.VoteAlert -> room.voteAlert(playerId, message.yes)
        is ClientMessage.StandIn -> room.standIn(playerId, message.seat)
        is ClientMessage.ProposeTarget -> room.proposeTarget(playerId, message.target)
        ClientMessage.ScreenCaptured -> room.screenCaptured(playerId)
        is ClientMessage.VoteTarget -> room.voteTarget(playerId, message.yes)
        is ClientMessage.SetListed -> room.setListed(playerId, message.listed)
        is ClientMessage.Away -> room.setAway(playerId, message.away)
        is ClientMessage.Kick -> room.kick(playerId, message.playerId)
        is ClientMessage.LetBack -> room.letBack(playerId, message.playerId)
        is ClientMessage.Swap -> room.swap(playerId, message.seated, message.watcher)
        ClientMessage.BackToLobby -> room.backToLobby(playerId)
        is ClientMessage.RenameRoom -> room.rename(playerId, message.name)
        is ClientMessage.MicState -> room.setMic(playerId, message.on)
        is ClientMessage.SetLocked -> room.setLocked(playerId, message.locked)
        is ClientMessage.Hello, is ClientMessage.CreateRoom, is ClientMessage.JoinRoom,
        is ClientMessage.WhoIsOnline, is ClientMessage.FindPlayer, is ClientMessage.Invite,
        ClientMessage.MyRecord, ClientMessage.AskDaily, ClientMessage.ListLiveGames, ClientMessage.AskLeaderboard, ClientMessage.MatchAfterAd, ClientMessage.PayMatch,
        is ClientMessage.AskMatch, is ClientMessage.PushToken, is ClientMessage.Reminders, is ClientMessage.PlayingSolo, is ClientMessage.SoloGames, is ClientMessage.AdSeen,
        is ClientMessage.Unlock, is ClientMessage.UseInvite, is ClientMessage.Purchased, ClientMessage.FindMatch, is ClientMessage.AppEvent,
        is ClientMessage.Tapped, is ClientMessage.AskHouseAd, is ClientMessage.AskProfile, is ClientMessage.CheckName, is ClientMessage.ClaimName, is ClientMessage.Like,
        is ClientMessage.Gift, is ClientMessage.GiftItem, is ClientMessage.SetFrame, is ClientMessage.BuyFrame,
        ClientMessage.AskProgress, is ClientMessage.ClaimMission, ClientMessage.ClaimChest, ClientMessage.BuyFreeze,
        is ClientMessage.ClaimStep, ClientMessage.AdWatched, ClientMessage.DoubleWin, is ClientMessage.SetNotify,
        is ClientMessage.SaveAccount, is ClientMessage.SignIn, is ClientMessage.SignInWith, is ClientMessage.CreateTournament,
        is ClientMessage.AskTournament, is ClientMessage.PlayTournamentMatch, is ClientMessage.SetTournamentWinner,
        is ClientMessage.Feedback, is ClientMessage.AskToJoin, is ClientMessage.AnswerJoin,
        is ClientMessage.ReportPlayer, ClientMessage.DeleteAccount,
        ClientMessage.AskCup, is ClientMessage.CupSignUp, ClientMessage.CupLeave, ClientMessage.AskInsight, is ClientMessage.WidgetAdded -> null
    }
}

private suspend fun detach(holder: RoomRegistry.Holder, playerId: String) {
    holder.sessions.remove(playerId)
    holder.lock.withLock { holder.room.disconnect(playerId) }
}

/**
 * Puts a room's output on the wire. Views are built per player, so nobody is ever sent
 * a payload containing somebody else's hand.
 */
internal suspend fun publish(holder: RoomRegistry.Holder, output: Room.Output, records: Records) {
    val room = holder.room
    for (happening in room.takeHappenings()) {
        if (happening is Room.Happening.MatchStarted) {
            holder.matchId = UUID.randomUUID().toString()
            holder.humans = happening.seats.filter { !it.isBot }.map { it.playerId }
        }
        if (happening is Room.Happening.GameFinished && holder.humans.isNotEmpty()) holder.registry?.onGamePlayed?.invoke(holder.humans)
        if (happening is Room.Happening.GameFinished || happening is Room.Happening.MatchFinished) {
            holder.registry?.onHappening?.invoke(room.game?.seats.orEmpty(), happening)
        }
        holder.matchId?.let { records.happened(it, room.code, happening) }
        if (happening is Room.Happening.MatchFinished) holder.onMatchFinished?.invoke(happening.losingTeam)
    }
    if (output == Room.Output.NOTHING) return
    countEmote(room, output, records)

    for ((target, message) in output.direct) {
        holder.sessions[target]?.trySend(message)
    }
    if (output.roomChanged) {
        val info = ServerMessage.RoomUpdate(room.info())
        holder.sessions.values.forEach { it.trySend(info) }
    }
    if (output.viewChanged) {
        for ((target, session) in holder.sessions) {
            room.viewFor(target)?.let { session.trySend(ServerMessage.GameUpdate(it)) }
        }
        // The bots in a room of friends answer the table as they do on a phone's own table.
        for ((target, message) in room.botBanter().direct) holder.sessions[target]?.trySend(message)
    }
    if (room.game?.phase == Phase.MATCH_OVER) holder.lastActivity = System.currentTimeMillis()
}

/** How many messages may wait for one slow connection before the oldest news is dropped for it. */
private const val OUT_QUEUE = 512

/**
 * Each connection's own line out (Dec 27, online lag): messages wait here in order and one
 * writer per connection sends them. A room's messages are sent while its lock is held, and a
 * phone on a weak line used to hold the lock (the socket's own small queue full, the send
 * waiting) while the whole table waited for it: every player's move stuck behind the slowest.
 */
private val linesOut = java.util.WeakHashMap<WebSocketSession, kotlinx.coroutines.channels.Channel<String>>()

private fun lineOut(session: WebSocketSession): kotlinx.coroutines.channels.Channel<String> = synchronized(linesOut) {
    linesOut.getOrPut(session) {
        kotlinx.coroutines.channels.Channel<String>(OUT_QUEUE).also { queue ->
            session.launch {
                for (text in queue) {
                    try {
                        session.send(text)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log.debug("dropping frame for a closed socket: {}", e.message)
                        break
                    }
                }
            }
        }
    }
}

/** The connection is done: its writer stops (called as its handler ends). */
internal fun endLineOut(session: WebSocketSession) {
    synchronized(linesOut) { linesOut.remove(session) }?.close()
}

/** A dead or slow socket must never take a room down with it, nor hold it up. */
internal suspend fun WebSocketSession.trySend(message: ServerMessage) {
    val text = try {
        Protocol.encode(message)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.debug("could not write a message: {}", e.message)
        return
    }
    if (lineOut(this).trySend(text).isFailure) log.debug("a slow socket's line is full; a message was dropped")
}

/**
 * Games against the bots on the player's own device (ClientMessage.SoloGames): kept for the
 * developer's numbers, counted for the day's missions and the road. The answer says which
 * the phone can forget. Kept out of the session's message handling, whose method is near
 * the JVM's size limit.
 */
private fun kotlinx.coroutines.CoroutineScope.soloGames(
    message: ClientMessage.SoloGames, me: String, name: String, avatar: String, bookedVersion: Int, device: String,
    records: Records, progress: ProgressBook, registry: RoomRegistry, admin: AdminState,
): ServerMessage {
    val taken = keepSoloGames(records, message, me, name, bookedVersion, device)
    // The bots count for the day's missions and a few stars on the road (not the league).
    if (taken.isNotEmpty()) launch {
        val economy = admin.settings.app.economy
        val games = taken.sumOf { it.games.coerceIn(0, 30) }
        val wins = taken.filter { it.result == "won" }
        val deeds = listOfNotNull(
            Deed(com.teera.core.MissionKind.BOTS, games).takeIf { games > 0 },
            Deed(com.teera.core.MissionKind.BOT_WIN, wins.size).takeIf { wins.isNotEmpty() },
        )
        val stars = wins.sumOf { economy.starsBotWin[it.difficulty.uppercase()] ?: 1 }
        // The season's ticket counts the bots' games and wins too (not «طيرة»s: the phone does not say).
        val season = SeasonDeed(played = games, won = wins.size)
        if (progress.did(me, name, avatar, economy, deeds, stars = stars, season = season)) tellProgress(progress, registry, records, me, economy)
    }
    // Even the ones refused: the phone has no reason to keep sending them.
    return ServerMessage.SoloSaved(message.games.take(SOLO_GAMES_AT_ONCE).map { it.startedAt })
}

/**
 * Something only the app sees (ClientMessage.AppEvent): counted for the developer's numbers;
 * an invite shared counts for the invite mission; «جرّب إشعار» sends a test notification.
 * Kept out of the session's message handling, whose method is near the JVM's size limit.
 */
private fun io.ktor.websocket.WebSocketSession.appEvent(
    event: String, me: String, name: String, avatar: String, platform: String,
    records: Records, progress: ProgressBook, registry: RoomRegistry, admin: AdminState, pusher: Pusher,
) {
    appEventCampaign(event)?.let { (kind, campaign) -> records.adEvent(kind, campaign, me, platform.ifBlank { "android" }, me) }
    if (event == PushChecks.EVENT) PushChecks.of(pusher).answer(me, this)
    if (event == "invite_shared") launch {
        val economy = admin.settings.app.economy
        if (progress.did(me, name, avatar, economy, listOf(Deed(com.teera.core.MissionKind.INVITE)))) {
            tellProgress(progress, registry, records, me, economy)
        }
    }
}

/** «ضاعف ربحك»: the video after a won match was watched; the match's dinars again, once. */
private suspend fun doubleWin(progress: ProgressBook, registry: RoomRegistry, records: Records, me: String, economy: com.teera.core.Economy) {
    val got = progress.doubleWin(me, economy)
    if (got > 0) records.track(Tallies.TAP, "double|done", me)
    tellProgress(progress, registry, records, me, economy, wallet = got > 0, note = if (got > 0) "تضاعف ربحك: +$got دينار 🪙" else "فات وقت المضاعفة")
}

/** «التحليلات»: every sound and sticker a person sends at a table, by name (bots' are not counted). */
private fun countEmote(room: Room, output: Room.Output, records: Records) {
    val shown = output.direct.firstOrNull { it.second is ServerMessage.EmoteShown }?.second as? ServerMessage.EmoteShown ?: return
    val seat = room.game?.seats?.getOrNull(shown.seat) ?: return
    if (!seat.isBot) records.track(Tallies.EMOTE, shown.emote.name, seat.playerId)
}

/** The week's report to the developer's phone, on Sunday morning (AnalyticsApi.kt). */
private fun kotlinx.coroutines.CoroutineScope.startWeeklyReport(records: Records, pusher: Pusher) = launch {
    while (isActive) {
        delay(30 * 60_000L)
        if (WeeklyReport.due(System.currentTimeMillis())) runCatching { WeeklyReport.send(records, pusher) }.onFailure { log.warn("weekly report: {}", it.message) }
    }
}
