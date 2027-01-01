package com.teera.app

import com.teera.core.pagesFor
import com.teera.core.afterVisit
import com.teera.app.net.GameClient
import com.teera.app.net.LanBeacon
import com.teera.app.net.LanHost
import com.teera.app.net.Link
import com.teera.app.net.WifiTable
import com.teera.app.net.localAddress
import com.teera.app.net.openRoomAt
import com.teera.app.net.LocalGameClient
import com.teera.app.net.WebSocketGameClient
import com.teera.app.sound.Reaction
import com.teera.app.sound.react
import com.teera.app.voice.VoiceChat
import com.teera.app.ui.teamName
import com.teera.core.ClientMessage
import com.teera.core.ErrorCode
import com.teera.core.Difficulty
import com.teera.core.Emote
import com.teera.core.Move
import com.teera.core.Pack
import com.teera.core.PlayerView
import com.teera.core.RoomInfo
import com.teera.core.Rules
import com.teera.core.ServerMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { Menu, Lobby, Table, Rules, Profile, Friends, Live, Ranking, Match, Tutorial, Tournament }

/** Somebody this player knows: met at a table, or added by their code. */
data class Friend(val id: String, val name: String, val avatar: String)

/** A line of table chat; [id] tells a new line from one already shown. */
data class ChatLine(val name: String, val text: String, val seat: Int = 0, val id: Long = 0)

/** A call shown over the game or as a card: the store tester call or the move to the store. */
data class ShownCall(
    val what: String, val mode: String, val title: String, val text: String, val button: String, val url: String,
    /** The tester call's first step, Google's group (empty: one step), and whether it was tapped. */
    val groupUrl: String = "", val groupButton: String = "", val groupDone: Boolean = false,
)

data class UiState(
    val myId: String = "",
    val screen: Screen = Screen.Menu,
    val playerName: String = "Player",
    val serverUrl: String = DEFAULT_SERVER,
    val room: RoomInfo? = null,
    val view: PlayerView? = null,
    val chat: List<ChatLine> = emptyList(),
    /** Whatever the host is editing before the deal; the table's rules once it starts. */
    val draftRules: Rules = Rules.DEFAULT,
    val notice: String? = null,
    /** Words from the developer to everyone with the app open, until dismissed. */
    val announcement: String? = null,
    val connecting: Boolean = false,
    val offline: Boolean = false,
    /** Soundboard presses still on screen, newest last. */
    val emotes: List<ShownEmote> = emptyList(),
    /** Set while this phone hosts a table on the Wi-Fi: the address friends can type in. */
    val wifiAddress: String? = null,
    /** Tables other phones on this Wi-Fi are hosting. */
    val wifiTables: List<WifiTable> = emptyList(),
    /** How the line to the referee is doing. */
    val link: Link = Link.UP,
    /** The internet room this phone was last in, offered on the menu to go back to. */
    val lastRoom: String? = null,
    /** This player's picture: "p:3", "photo" or empty (see [com.teera.core.Seat.avatar]). */
    val avatar: String = "",
    /** Pictures players chose themselves, by player id; this player's own included. */
    val photos: Map<String, androidx.compose.ui.graphics.ImageBitmap> = emptyMap(),
    /** This player's people, and which of them have the app open now. */
    val friends: List<Friend> = emptyList(),
    val online: Set<String> = emptySet(),
    /** An invitation waiting for an answer. */
    val invite: ServerMessage.Invited? = null,
    /** This player's record from the server's books, once asked for. */
    val record: com.teera.core.PlayerRecord? = null,
    /** Asking for [record] and not yet answered. */
    val recordLoading: Boolean = false,
    /** False when the server answered that it keeps no books. */
    val recordKept: Boolean = true,
    /** The ranking, once asked for; null until it comes (or where no books are kept). */
    val leaderboard: com.teera.core.Leaderboard? = null,
    val leaderboardLoading: Boolean = false,
    /** A match from the books being looked at, and this player's chair in it. */
    val match: com.teera.core.MatchDetail? = null,
    val matchSeat: Int = 0,
    val matchLoading: Boolean = false,
    /** Games being played that their players let anyone watch. */
    val liveGames: List<com.teera.core.LiveGame> = emptyList(),
    /** Tables being played but kept out of the list by their players. */
    val liveHidden: Int = 0,
    /** The ad between games is up (ui/AdOverlay.kt). */
    val adShowing: Boolean = false,
    /** Which of the game's own ads is up between games (the admin page's), when one is. */
    val houseAd: com.teera.core.HouseAd? = null,
    /** The pictures of the game's own ads that came, by id (JPEG or PNG bytes). */
    val housePictures: Map<String, ByteArray> = emptyMap(),
    /** The card the home page shows from the game's own ads, picked once a sitting. */
    val homeAd: com.teera.core.HouseAd? = null,
    /** The tester call or the store move, when it should show now (CallMode), and which. */
    val call: ShownCall? = null,
    /** Today's first visit: the run of days and the cups, shown once. */
    val daily: ServerMessage.Daily? = null,
    /** The run of days the server last said, kept after the day's page is closed, for the home's strip. */
    val streak: Int? = null,
    /** The last run of days the server sent, kept for the badge by the cup and the missions page (item 8). */
    val dayKept: ServerMessage.Daily? = null,
    /** The winter season so far, on this phone. */
    val season: SeasonProgress = SeasonProgress(),
    /** The faces make a little sound when they land; off by itself, apart from the stickers. */
    val emojiSounds: Boolean = true,
    /** The developer's switches, from the server: ads, unlocks, the rating window, the store. */
    val config: com.teera.core.AppConfig = com.teera.core.AppConfig(),
    /** The player's dinars, as the server keeps them; null until it says. */
    val dinars: Int? = null,
    /** Something the server said about the dinars (a friend played, too few), shown once. */
    val walletNote: String? = null,
    /** The answer to a friend's code typed in. */
    val inviteAnswer: ServerMessage.InviteAnswer? = null,
    /** The game's own ad plays to open this look, because no AdMob ad was to be had. */
    val houseUnlock: com.teera.app.ui.theme.Skin? = null,
    /** The game's own ad plays to earn dinars, because no AdMob ad was to be had. */
    val houseEarn: Boolean = false,
    /** The player's choices for notifications: kinds, hours, a day's cap (kept on the phone and the server). */
    val notify: com.teera.core.NotifyPrefs = com.teera.core.NotifyPrefs(),
    /** Missions, chest, freezes, league, road and pass, as the server last said; null until it does. */
    val progress: com.teera.core.ProgressView? = null,
    /** «بلا إعلانات» was bought: no ads between games. */
    val noAds: Boolean = false,
    /** The store's prices, by product, once it said them. */
    val prices: Map<String, String> = emptyMap(),
    /** The email this player is kept under, if they saved an account. */
    val accountEmail: String? = null,
    /** Waiting on the server about the account. */
    val accountBusy: Boolean = false,
    /** Ask this player, once, to keep their player under an account. */
    val askToLink: Boolean = false,
    /** Google and Facebook sign-in, when the server can check them (Android only so far). */
    val signInKeys: ServerMessage.SignInKeys? = null,
    /** Rooms this phone asked to come into from the list, by ref, still waiting. */
    val askedRooms: Set<String> = emptySet(),
    /** People asking to come into this room, for somebody here to answer. */
    val joinAsks: List<ServerMessage.JoinAsked> = emptyList(),
    /** Tournaments this phone knows (made here or opened by code), and the one open. */
    val tournaments: Map<String, com.teera.core.Tournament> = emptyMap(),
    val tournamentId: String? = null,
    /** «بطولة الأسبوع» as the server last told it; null when there is none. */
    val cup: com.teera.core.CupView? = null,
    /** The evening reminders ("يلا نلعب"), on unless this player turned them off. */
    val reminders: Boolean = true,
    /** People this player blocked, by id, with their names: kept on the phone only. */
    val blocked: Map<String, String> = emptyMap(),
    /** People muted at the table for now (voice, writing, faces): until the app closes. */
    val muted: Set<String> = emptySet(),
    /** «حذف الحساب» asked and the server not answered yet. */
    val deleting: Boolean = false,
    /** A newer app is out, and this player has not said "later" to it yet. */
    val update: ServerMessage.UpdateAvailable? = null,
    /** Counts screenshots somebody else took of the table; the screen flashes on each. */
    val screenshots: Int = 0,
    /** Everything that happened in the game on the table, in order, for the review after it. */
    val steps: List<com.teera.core.GameEvent> = emptyList(),
) {
    /** What friends type to add this player. */
    val myCode: String get() = com.teera.core.shortCodeOf(myId)

    /** Whether an internet server has actually been set up yet. */
    val hasInternetServer: Boolean get() = serverUrl.startsWith("ws")
    val isHost: Boolean get() = room == null || room.hostId == myId
}

/** Turns a pasted host name or web address into the websocket address the server listens on. */
fun normaliseServer(input: String): String {
    var address = input.trim().trimEnd('/')
    if (address.isEmpty()) return ""
    address = when {
        address.startsWith("wss://") || address.startsWith("ws://") -> address
        address.startsWith("https://") -> "wss://" + address.removePrefix("https://")
        address.startsWith("http://") -> "ws://" + address.removePrefix("http://")
        else -> "wss://$address"
    }
    return if (address.endsWith("/ws")) address else "$address/ws"
}

/**
 * Says why the bones were dealt again, or why the opening went to somebody other than
 * who won the last game (they had no چفت), so nobody wonders what happened.
 */
internal fun explainDeal(before: PlayerView?, next: PlayerView): String? {
    fun name(seat: Int?) = seat?.let { next.seatInfo(it)?.name?.trim() }.orEmpty().ifEmpty { "لاعب" }
    val redealt = next.events.filterIsInstance<com.teera.core.GameEvent.Redealt>().lastOrNull()
    if (redealt != null) {
        return "انعاد الخلط: " + when (redealt.reason) {
            com.teera.core.RedealReason.FIVE_DOUBLES -> "واحد طلعتله 5 چفتات"
            com.teera.core.RedealReason.SIX_OF_A_NUMBER -> "واحد طلعتله 6 بولات بنفس الرقم"
            com.teera.core.RedealReason.OPPONENTS_CANNOT_ANSWER -> "الخصم ما عنده رقم چفت الفتحة"
            com.teera.core.RedealReason.FOUR_DOUBLES_BY_CHOICE -> "${name(redealt.seat)} عنده 4 چفتات وطلب يعيد"
        }
    }
    val dealt = next.events.filterIsInstance<com.teera.core.GameEvent.Dealt>().lastOrNull() ?: return null
    val due = before?.lastGame?.nextOpener ?: return null
    if (dealt.gameNumber <= 1 || dealt.opener == due) return null
    return "${name(due)} ما عنده چفت، فالفتحة صارت لـ ${name(dealt.opener)}"
}

/** Adds what [next] says happened to the game's steps so far (see [com.teera.core.gatherSteps]). */
internal fun gatherSteps(
    steps: List<com.teera.core.GameEvent>,
    before: PlayerView?,
    next: PlayerView,
): List<com.teera.core.GameEvent> =
    com.teera.core.gatherSteps(steps, before?.events, before?.gameNumber, next.events, next.gameNumber)

/** A soundboard press, shown as a bubble over the seat that sent it. */
data class ShownEmote(val seat: Int, val emote: Emote, val id: Long, val from: String? = null)

/** The internet server baked into this build, or empty when none has been set up. */
val DEFAULT_SERVER: String = AppInfo.SERVER_URL

/**
 * Holds the connection and the last view the referee sent.
 *
 * The phone never decides anything about the game: it renders [PlayerView] and asks for
 * moves. Whether the referee is across the internet or inside this process is the only
 * thing [hostOnline], [join] and [playOffline] actually change.
 */
class GameViewModel(app: PlatformApp) : PlatformViewModel(app) {

    /** Stable across reinstalls of the process, so a reconnect finds its seat again. */
    private var playerId: String = prefs.getString(KEY_ID, null) ?: randomId().also {
        prefs.edit().putString(KEY_ID, it).apply()
    }

    /**
     * This device's own secret (item 25), made once and kept: everybody can see [playerId], so
     * the server lets this device be that player only with this key. It never leaves for
     * anywhere but Teera's own server, and is never shown.
     */
    private val deviceKey: String = prefs.getString(KEY_DEVICE_KEY, null)?.takeIf { it.length >= 32 }
        ?: (randomId() + randomId()).filter { it.isLetterOrDigit() }.also {
            prefs.edit().putString(KEY_DEVICE_KEY, it).apply()
        }

    /**
     * The server would not let this device be [playerId] (another device holds it): it is a
     * new player of its own now, and signing in to the account brings the old one back.
     */
    private fun adoptId(fresh: String) {
        if (fresh == playerId || fresh.isBlank()) return
        playerId = fresh
        prefs.edit().putString(KEY_ID, fresh).remove(KEY_ACCOUNT).apply()
        _state.update { it.copy(myId = fresh, accountEmail = null) }
    }

    private val _state = MutableStateFlow(
        UiState(
            myId = playerId,
            accountEmail = prefs.getString(KEY_ACCOUNT, null),
            // Once, after this update: everybody without an account is asked to keep one.
            askToLink = prefs.getString(KEY_ACCOUNT, null) == null && !prefs.getBoolean(KEY_LINK_ASKED, false) && !testMode(),
            playerName = prefs.getString(KEY_NAME, null) ?: "Player",
            serverUrl = prefs.getString(KEY_SERVER, null) ?: DEFAULT_SERVER,
            lastRoom = prefs.getString(KEY_LAST_ROOM, null),
            avatar = prefs.getString(KEY_AVATAR, null) ?: "p:${kotlin.random.Random.nextInt(8)}",
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        // The player's language (item 24): kept on this device; with none kept yet, the
        // picker shows over everything on this first open (never in the test pictures).
        val kept = com.teera.app.ui.Language.of(prefs.getString(KEY_LANGUAGE, null))
        if (kept != null) com.teera.app.ui.Lang.load(kept) else if (!testMode()) com.teera.app.ui.Lang.chosen = false
        com.teera.app.ui.Lang.save = { prefs.edit().putString(KEY_LANGUAGE, it.code).apply() }
    }

    // Read from the microphone's thread as well as the main one.
    @SharedVolatile
    private var client: GameClient? = null
    private var pump: Job? = null
    private var linkWatch: Job? = null
    private var listening: Job? = null

    /** Table talk. Its packets go out over whatever connection the table is on. */
    val voice = VoiceChat(app).also { chat -> chat.send = { packet -> client?.sendVoice(packet) } }

    /** Whether the current table is on the internet server, the one worth coming back to. */
    private var onInternet = false

    /** Whether the player has been told once that the server is older than this app. */
    private var toldServerIsOlder = false

    /**
     * What the table should sound like, one change at a time. The screen plays these; the
     * view model only decides them, so the decision is the same online and off.
     */
    private val _reactions = MutableSharedFlow<Reaction>(extraBufferCapacity = 64)
    val reactions: SharedFlow<Reaction> = _reactions.asSharedFlow()

    private var lastView: PlayerView? = null

    private var yawn: Job? = null

    /** What this phone keeps about the ads it showed (AdPlanner), read once a sitting. */
    private var adMemory: com.teera.core.AdMemory = runCatching {
        com.teera.core.Protocol.json.decodeFromString(com.teera.core.AdMemory.serializer(), prefs.getString(KEY_AD_MEMORY, null).orEmpty())
    }.getOrDefault(com.teera.core.AdMemory()).let(com.teera.core.AdPlanner::newSitting)

    private fun saveAdMemory() {
        prefs.edit().putString(KEY_AD_MEMORY, com.teera.core.Protocol.json.encodeToString(com.teera.core.AdMemory.serializer(), adMemory)).apply()
    }

    /** Baghdad's day, as a number, for the ads' day counts. */
    private fun adDay(): String = ((com.teera.app.nowMillis() + 3 * 3600_000L) / 86_400_000L).toString()

    /** The last game ended was the match's end, so an ad may come a game sooner. */
    private var lastEndWasMatch = false

    /** When the ad up now came up, to tell a quick close from one watched. */
    private var adUpAt = 0L

    /** The tap that brought the ad up was for the next game, which follows the ad. */
    private var nextAfterAd = false

    /**
     * Every [com.teera.app.ui.AD_EVERY_GAMES] games the ad becomes due; it plays when the
     * player taps for the next game, never over the game's summary. It never keeps a player
     * from their turn: if the next game is dealt by somebody else and comes to them, it closes.
     */
    private fun adBetweenGames(before: PlayerView?, view: PlayerView) {
        if (_state.value.adShowing && view.isYourMove) {
            nextAfterAd = false
            _state.update { it.copy(adShowing = false) }
            return
        }
        val ended = view.phase == com.teera.core.Phase.GAME_OVER || view.phase == com.teera.core.Phase.MATCH_OVER
        val wasEnded = before?.let { it.gameNumber == view.gameNumber && (it.phase == com.teera.core.Phase.GAME_OVER || it.phase == com.teera.core.Phase.MATCH_OVER) } == true
        if (!ended || wasEnded || view.spectating) return
        adMemory = com.teera.core.AdPlanner.gameEnded(com.teera.core.AdPlanner.today(adMemory, adDay()))
        lastEndWasMatch = view.phase == com.teera.core.Phase.MATCH_OVER
        saveAdMemory()
    }

    /** The ad was skipped or watched to the end: on to the next game if that was the tap. */
    /** The day's page from the menu: the server answers with the run as it stands. */
    fun showDaily() {
        // Asked for on purpose: the answer opens the day's page, even after a quiet ask.
        dayQuiet = false
        if (presence == null) startPresence()
        presence?.send(ClientMessage.AskDaily)
    }

    fun dailySeen() = _state.update { it.copy(daily = null) }

    /** Asked for the run of days only to keep it (the missions page opened): no page pops up for it. */
    private var dayQuiet = false

    /** The run of days as it stands, for the badge by the cup and the missions page, asked quietly. */
    fun askDayQuietly() {
        if (!_state.value.hasInternetServer) return
        if (presence == null) startPresence()
        dayQuiet = true
        presence?.send(ClientMessage.AskDaily)
    }

    /** The run of days from the server: kept always; the day's page only on the day's first visit or when asked for. */
    private fun onDaily(message: ServerMessage.Daily) {
        // The day's first visit (dinars given) always shows its page, even while a quiet ask waits.
        val quiet = dayQuiet && message.dinars == 0 && !message.newCup
        dayQuiet = false
        _state.update { it.copy(daily = if (quiet) it.daily else message, streak = message.streak, dayKept = message) }
        // The days cup (item 29) waits for the day's first match's end, never the app's opening.
        if (message.newCup) com.teera.app.ui.CelebrationNow.award(com.teera.app.ui.Cups.days(message.cups, nowMillis()))
        widgetFeed { it.afterVisit(message, nowMillis()) }
    }

    // -- the account: this player kept under an email, to come back to anywhere ----------

    fun saveAccount(email: String, password: String) {
        if (presence == null) startPresence()
        _state.update { it.copy(accountBusy = true) }
        presence?.send(ClientMessage.SaveAccount(email.trim(), password))
    }

    fun signIn(email: String, password: String) {
        if (presence == null) startPresence()
        _state.update { it.copy(accountBusy = true) }
        presence?.send(ClientMessage.SignIn(email.trim(), password))
    }

    /** Google or Facebook handed this phone [token]: the server checks it and answers like [signIn]. */
    fun signInWith(provider: String, token: String) {
        if (presence == null) startPresence()
        _state.update { it.copy(accountBusy = true) }
        presence?.send(ClientMessage.SignInWith(provider, token))
    }

    /** The key of a Google or Facebook sign-in going on in the browser, until the server answers. */
    private var browserKey: String? = null

    /**
     * Google or Facebook where the game has no sign-in of its own (Windows, the web, the iPhone):
     * the server's page to open in the browser, or null without an internet server. The app
     * waits on the key over its connection; the page hands the token to the server under it.
     */
    fun browserSignIn(provider: String): String? {
        val url = _state.value.serverUrl
        if (!url.startsWith("wss://")) return null
        val host = url.removePrefix("wss://").substringBefore('/')
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val key = (1..40).map { letters[kotlin.random.Random.nextInt(letters.length)] }.joinToString("")
        browserKey = key
        if (presence == null) startPresence()
        _state.update { it.copy(accountBusy = true) }
        presence?.send(ClientMessage.SignInWith("browser", key))
        return "https://$host/signin?p=$provider&k=$key"
    }

    /** The question to keep an account was answered (or put off): it is not asked again. */
    fun linkAsked() {
        prefs.edit().putBoolean(KEY_LINK_ASKED, true).apply()
        _state.update { it.copy(askToLink = false) }
        lessonIfNew()
    }

    /** Signing in by email and password: the account part of the profile. */
    fun linkByEmail() {
        prefs.edit().putBoolean(KEY_LINK_ASKED, true).apply()
        _state.update { it.copy(askToLink = false) }
        showProfile()
    }

    /** Somebody new, past the sign-in page: the lesson, as before. */
    private fun lessonIfNew() {
        if (!prefs.getBoolean(KEY_TUTORIAL_SEEN, false) && !testMode() && _state.value.screen == Screen.Menu) {
            _state.update { it.copy(screen = Screen.Tutorial) }
        }
    }

    /** Signing in with Google or Facebook stopped on the phone (cancelled, or no account there). */
    fun socialSignInStopped(words: String?) =
        _state.update { it.copy(accountBusy = false, notice = words ?: it.notice) }

    /**
     * The server's answer. Signing in to another player makes this device that player: their
     * id, name and picture, and everything the server keeps for them follows.
     */
    private fun onAccount(answer: ServerMessage.AccountAnswer) {
        browserKey = null
        if (answer.ok && answer.email.isNotEmpty()) prefs.edit().putString(KEY_ACCOUNT, answer.email).apply()
        val becoming = answer.playerId?.takeIf { answer.ok && it != playerId }
        if (becoming != null) {
            leave()
            stopPresence()
            playerId = becoming
            prefs.edit().putString(KEY_ID, becoming).apply()
            answer.name?.takeIf { it.isNotBlank() }?.let { prefs.edit().putString(KEY_NAME, it).apply() }
            answer.avatar?.takeIf { it.isNotBlank() }?.let { prefs.edit().putString(KEY_AVATAR, it).apply() }
            // The account's photo is not on this phone: the server sends it on the next hello.
            if (answer.avatar == "photo") { myPhotoBase64 = null; scope.launch(ioDispatcher) { writeData(PHOTO_FILE, ByteArray(0)) } }
            _state.update {
                it.copy(
                    myId = becoming,
                    playerName = answer.name?.takeIf { n -> n.isNotBlank() } ?: it.playerName,
                    avatar = answer.avatar?.takeIf { a -> a.isNotBlank() } ?: it.avatar,
                    record = null,
                )
            }
            startPresence()
        }
        _state.update {
            it.copy(
                accountBusy = false,
                notice = answer.words,
                accountEmail = if (answer.ok && answer.email.isNotEmpty()) answer.email else it.accountEmail,
                askToLink = it.askToLink && !(answer.ok && answer.email.isNotEmpty()),
            )
        }
        if (answer.ok && answer.email.isNotEmpty() && !prefs.getBoolean(KEY_LINK_ASKED, false)) {
            // Answered from the sign-in page: a player found again has seen the lesson.
            prefs.edit().putBoolean(KEY_LINK_ASKED, true).apply()
            if (becoming != null) prefs.edit().putBoolean(KEY_TUTORIAL_SEEN, true).apply() else lessonIfNew()
        }
    }

    /** Tells the server the ad was seen, watched to the end, or clicked (the developer's ads page). */
    fun adStep(step: String) {
        // The internet link, also while playing bots on the phone.
        if (testMode()) return
        val link = presence
        if (link != null) link.send(ClientMessage.AdSeen(step)) else client?.send(ClientMessage.AdSeen(step))
    }

    /** Something only the app sees, for the developer's numbers (see ClientMessage.AppEvent). */
    fun appEvent(name: String) {
        if (testMode()) return
        val message = ClientMessage.AppEvent(name)
        val link = presence
        if (link != null) link.send(message) else client?.send(message)
    }

    /** «العب ويا ناس»: the server finds a table of people, and fills it with bots if nobody comes. */
    fun playPeople() {
        if (!_state.value.hasInternetServer) return noInternetServer()
        connectTo(_state.value.serverUrl, internet = true)
        client?.send(ClientMessage.FindMatch)
    }

    fun adDone() {
        val now = com.teera.app.nowMillis()
        if (adUpAt > 0) {
            // Gone within a few seconds of the skip appearing: counted as closed at once.
            adMemory = com.teera.core.AdPlanner.closed(adMemory, quick = now - adUpAt < 8_000)
            saveAdMemory()
            adUpAt = 0
        }
        _state.update { it.copy(adShowing = false, houseAd = null) }
        com.teera.app.ui.HouseAdsNow.between = null
        if (nextAfterAd) {
            nextAfterAd = false
            client?.send(ClientMessage.NextGame)
        }
    }

    /**
     * Somebody yawns when the table has waited a long while on one player. Only the wait
     * is timed: it says nothing about anybody's tiles.
     */
    private fun yawnIfSlow(view: PlayerView) {
        yawn?.cancel()
        val waiting = view.phase == com.teera.core.Phase.IN_PLAY || view.phase == com.teera.core.Phase.RESCUE ||
            view.phase == com.teera.core.Phase.TEERA_OFFER
        if (!waiting) return
        yawn = scope.launch {
            delay(YAWN_AFTER_MS)
            _reactions.tryEmit(com.teera.app.sound.Reaction(lines = listOf(com.teera.app.sound.Line("yawn", ""))))
        }
    }
    private var emoteCounter = 0L

    val hostId: String get() = playerId

    fun setName(name: String) {
        prefs.edit().putString(KEY_NAME, name).apply()
        _state.update { it.copy(playerName = name) }
        com.teera.app.ui.CelebrationNow.playerName = name
        // The next hello on either line says the new name (NameBook on the server).
        (presence as? WebSocketGameClient)?.playerName = name
        (client as? WebSocketGameClient)?.playerName = name
    }

    // -- one name, one player (review item 16; NameBook on the server) -----------------

    /** The name last asked to be this player's, for the answer that refuses it. */
    private var askedName = ""
    private var nameWait: Job? = null

    /** Is [name] free? Asked of the server as it is typed; the answer lands in ui.NameDesk. */
    fun checkName(name: String) {
        if (!_state.value.hasInternetServer || testMode()) return
        if (presence == null) startPresence()
        presence?.send(ClientMessage.CheckName(name))
    }

    /**
     * Makes [name] this player's: the server takes it when it is free; with no server, or none
     * answering in a few seconds, the phone keeps it and the next hello settles it.
     */
    fun chooseName(name: String) {
        val clean = com.teera.core.Names.clean(name)
        if (!_state.value.hasInternetServer || testMode()) {
            setName(clean)
            com.teera.app.ui.NameDesk.taken = null
            return
        }
        if (presence == null) startPresence()
        askedName = clean
        com.teera.app.ui.NameDesk.busy = true
        presence?.send(ClientMessage.ClaimName(clean))
        nameWait?.cancel()
        nameWait = scope.launch {
            delay(NAME_WAIT_MS)
            if (com.teera.app.ui.NameDesk.busy) {
                com.teera.app.ui.NameDesk.busy = false
                setName(clean)
                com.teera.app.ui.NameDesk.taken = null
            }
        }
    }

    /** What the server said about names; true when [message] was one. */
    private fun onNames(message: ServerMessage): Boolean {
        val desk = com.teera.app.ui.NameDesk
        when (message) {
            is ServerMessage.NameCheck -> desk.check = message
            is ServerMessage.NameSet -> {
                nameWait?.cancel()
                desk.busy = false
                if (message.ok) {
                    setName(message.name)
                    desk.taken = null
                    desk.check = null
                } else {
                    desk.check = ServerMessage.NameCheck(askedName.ifEmpty { message.name }, false, message.words, message.suggestions)
                }
            }
            is ServerMessage.NameTaken -> {
                // Both lines hear it on hello: shown once.
                setName(message.now)
                if (desk.taken?.now != message.now) desk.taken = message
            }
            else -> return false
        }
        return true
    }

    /**
     * Points this phone at an internet server. Takes whatever somebody is likely to paste
     * - "teera.onrender.com", "https://teera.onrender.com" - and makes a websocket address
     * of it.
     */
    fun setServer(url: String) {
        val address = normaliseServer(url)
        prefs.edit().putString(KEY_SERVER, address).apply()
        _state.update { it.copy(serverUrl = address) }
        com.teera.app.ui.NameDesk.online = _state.value.hasInternetServer && !testMode()
    }

    fun setDraftRules(rules: Rules) {
        _state.update { it.copy(draftRules = rules) }
        client?.send(ClientMessage.SetRules(rules))
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    // -- starting a table ---------------------------------------------------

    fun hostOnline() {
        if (!_state.value.hasInternetServer) return noInternetServer()
        connectTo(_state.value.serverUrl, internet = true)
        client?.send(ClientMessage.CreateRoom(_state.value.draftRules))
    }

    /** [rejoin]: going back to a room, or by its link, which reopens it if the server lost it. */
    fun join(code: String, rejoin: Boolean = false) {
        if (!_state.value.hasInternetServer) return noInternetServer()
        connectTo(_state.value.serverUrl, internet = true)
        client?.send(ClientMessage.JoinRoom(code.trim().uppercase(), rejoin))
    }

    fun rejoin(code: String) = join(code, rejoin = true)

    /**
     * Somebody tapped a room's link. Straight in - unless this phone is already at that
     * table, in which case there is nothing to do.
     */
    fun openLink(code: String) {
        val wanted = code.trim().uppercase()
        if (wanted.length != 4) return
        if (_state.value.room?.code == wanted && _state.value.screen != Screen.Menu) return
        if (_state.value.screen == Screen.Lobby || _state.value.screen == Screen.Table) leave()
        rejoin(wanted)
    }

    /** The address a room's link points at: the internet server's, as a web page. */
    fun linkFor(code: String): String? = roomLink(_state.value.serverUrl, code)

    private fun rememberRoom(code: String?) {
        prefs.edit().apply { if (code == null) remove(KEY_LAST_ROOM) else putString(KEY_LAST_ROOM, code) }.apply()
        _state.update { it.copy(lastRoom = code) }
    }

    /**
     * Until somebody hosts the server on the internet there is nothing to connect to, and
     * trying only produces "unable to resolve host". Say what does work instead.
     */
    private fun noInternetServer() = _state.update {
        it.copy(notice = "اللعب عبر الإنترنت يحتاج سيرفر، ولسه ما منصوب. العبوا على نفس الواي فاي")
    }

    // -- a table on the Wi-Fi -------------------------------------------------

    init {
        // The table view this player picked from the ⋮ menu, kept on the phone.
        com.teera.app.ui.TableViewNow.chosen = prefs.getString(KEY_TABLE_VIEW, null)
        com.teera.app.ui.TableViewNow.onPick = { prefs.edit().putString(KEY_TABLE_VIEW, it).apply() }
    }

    init {
        // The app died mid-match against the bots: keep what was played, as walked out of.
        prefs.getString(KEY_SOLO_OPEN, null)?.let { text ->
            runCatching { com.teera.core.Protocol.json.decodeFromString(com.teera.core.SoloGame.serializer(), text) }.getOrNull()
        }?.let { open ->
            prefs.edit().remove(KEY_SOLO_OPEN).apply()
            if (open.endedAt - open.startedAt >= SOLO_SHORTEST_MS) saveSoloQueue(soloQueue() + open.copy(result = "left"))
        }
    }

    private val lanHost = LanHost()
    private val beacon = LanBeacon(app)
    private var announcedCode: String? = null

    init {
        scope.launch {
            beacon.tables.collect { found -> _state.update { it.copy(wifiTables = found) } }
        }
    }

    /** Called while the menu is showing, so tables on the network appear as they open. */
    fun lookForWifiTables(looking: Boolean) = if (looking) beacon.startLooking() else beacon.stopLooking()

    /** This phone becomes the referee; friends on the same Wi-Fi find it and join. */
    fun hostOnWifi() {
        scope.launch {
            val port = runCatching { withContext(ioDispatcher) { lanHost.start() } }.getOrElse {
                _state.update { it.copy(notice = "ما قدرت أفتح الطاولة على هذا الجهاز") }
                return@launch
            }
            connectTo("ws://127.0.0.1:$port/ws")
            _state.update { it.copy(wifiAddress = localAddress()?.let { ip -> "$ip:$port" }) }
            client?.send(ClientMessage.CreateRoom(_state.value.draftRules))
        }
    }

    fun joinWifiTable(table: WifiTable) {
        scope.launch {
            val code = table.code ?: openRoomAt(table.host, table.port)
            if (code == null) {
                _state.update { it.copy(notice = "الطاولة بدت أو انسدت") }
                return@launch
            }
            connectTo("ws://${table.host}:${table.port}/ws")
            client?.send(ClientMessage.JoinRoom(code))
        }
    }

    /** For a network that hides tables from each other: type the host's address instead. */
    fun joinAddress(address: String) {
        val parts = address.trim().split(":")
        val host = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return
        val port = parts.getOrNull(1)?.toIntOrNull() ?: LanHost.DEFAULT_PORT
        joinWifiTable(WifiTable(name = host, host = host, port = port, code = null))
    }

    /** Puts the hosted table on the network once the room exists and has a code. */
    private fun announceIfHosting(room: RoomInfo) {
        if (!lanHost.isRunning || room.started || announcedCode == room.code) return
        announcedCode = room.code
        beacon.announce(_state.value.playerName, lanHost.port, room.code)
    }

    private fun stopHosting() {
        beacon.stopAnnouncing()
        announcedCode = null
        if (lanHost.isRunning) {
            scope.launch(ioDispatcher) {
                // Give the goodbye a moment to reach the other phones before the referee goes.
                delay(400)
                lanHost.stop()
            }
        }
        _state.update { it.copy(wifiAddress = null) }
    }

    // -- games against the bots: kept on this phone, internet or not, until the server has them --

    /** The match against the bots going on now, as it stands; also kept in [KEY_SOLO_OPEN] in case the app dies. */
    private var soloOpen: com.teera.core.SoloGame? = null
    private var soloDifficulty = Difficulty.NORMAL

    private fun soloQueue(): List<com.teera.core.SoloGame> = prefs.getString(KEY_SOLO_QUEUE, null)?.let { text ->
        runCatching { com.teera.core.Protocol.json.decodeFromString(SOLO_LIST, text) }.getOrNull()
    }.orEmpty()

    private fun saveSoloQueue(games: List<com.teera.core.SoloGame>) {
        prefs.edit().apply {
            if (games.isEmpty()) remove(KEY_SOLO_QUEUE)
            else putString(KEY_SOLO_QUEUE, com.teera.core.Protocol.json.encodeToString(SOLO_LIST, games.takeLast(SOLO_KEEP)))
        }.apply()
    }

    private fun keepSoloOpen(game: com.teera.core.SoloGame?) {
        soloOpen = game
        prefs.edit().apply {
            if (game == null) remove(KEY_SOLO_OPEN)
            else putString(KEY_SOLO_OPEN, com.teera.core.Protocol.json.encodeToString(com.teera.core.SoloGame.serializer(), game))
        }.apply()
    }

    /** The match against the bots is over (or they got up): into the queue for the server. */
    private fun finishSolo(result: String) {
        val open = soloOpen ?: return
        keepSoloOpen(null)
        val game = open.copy(endedAt = nowMillis(), result = result)
        if (game.endedAt - game.startedAt < SOLO_SHORTEST_MS) return
        saveSoloQueue(soloQueue() + game)
        sendSoloGames()
    }

    /** Hands the server what this phone has kept; it answers with what it now has (SoloSaved). */
    private fun sendSoloGames() {
        val queue = soloQueue()
        if (queue.isNotEmpty()) presence?.send(ClientMessage.SoloGames(queue))
    }

    /** A view of the table against the bots: start the match's record, count its games, see how it ended. */
    private fun followSolo(before: PlayerView?, view: PlayerView) {
        if (!_state.value.offline || view.spectating) return
        val over = view.phase == com.teera.core.Phase.MATCH_OVER
        val now = nowMillis()
        val was = soloOpen
        if (was == null && over) return
        val team = com.teera.core.teamOf(view.yourSeat)
        val open = (was ?: com.teera.core.SoloGame(startedAt = now, endedAt = now, difficulty = soloDifficulty.name, target = view.rules.target))
            .let { it.copy(
                endedAt = now,
                games = maxOf(it.games, view.history.size),
                myScore = view.scores.getOrElse(team) { 0 },
                theirScore = view.scores.getOrElse(1 - team) { 0 },
            ) }
        val newlyEnded = (view.phase == com.teera.core.Phase.GAME_OVER || over) &&
            before?.let { it.gameNumber == view.gameNumber && it.phase == view.phase } != true
        // What the player did at the games just finished («تحليل لعبك»), counted on this phone.
        val counted = if (newlyEnded) (client as? com.teera.app.net.LocalGameClient)?.drainInsight() else null
        val withCounts = if (counted == null || counted.isEmpty) open else open.copy(insight = (open.insight ?: com.teera.core.InsightCounts()) + counted)
        // Written down when it starts and after every game, so a dead app loses little.
        if (was == null || newlyEnded) keepSoloOpen(withCounts) else soloOpen = withCounts
        if (over) finishSolo(if (view.losingTeam == team) "lost" else "won")
    }

    /** A table against bots, refereed in this process. */
    fun playOffline(difficulty: Difficulty = Difficulty.NORMAL, rules: Rules = _state.value.draftRules) {
        finishSolo("left")
        soloDifficulty = difficulty
        attach(LocalGameClient(scope, playerId, _state.value.playerName, rules, avatar = _state.value.avatar))
        _state.update { it.copy(offline = true, connecting = false) }
        // The developer's page counts who is playing the bots now; the games themselves are
        // kept on the phone and sent when there is internet (sendSoloGames).
        presence?.send(ClientMessage.PlayingSolo(true, keeps = true))
        for (seat in 1 until Pack.PLAYERS) {
            client?.send(ClientMessage.SetBot(seat, enabled = true, difficulty = difficulty))
        }
        client?.send(ClientMessage.StartMatch)
    }

    private fun connectTo(url: String, internet: Boolean = false) {
        attach(
            WebSocketGameClient(
                url = url,
                scope = scope,
                playerId = playerId,
                playerName = _state.value.playerName,
                wakeFirst = internet,
                avatar = _state.value.avatar,
                photo = if (_state.value.avatar == "photo") myPhotoBase64 else null,
                key = deviceKey,
                onNewId = { fresh -> scope.launch { adoptId(fresh) } },
            ),
        )
        onInternet = internet
        _state.update { it.copy(connecting = true, offline = false) }
    }

    private fun attach(next: GameClient) {
        client?.close()
        pump?.cancel()
        linkWatch?.cancel()
        client = next
        onInternet = false
        _state.update { it.copy(room = null, view = null, chat = emptyList(), notice = null) }
        pump = scope.launch {
            next.incoming.collect(::onMessage)
        }
        listening?.cancel()
        listening = scope.launch(Dispatchers.Default) {
            next.voice.collect(voice::receive)
        }
        linkWatch = scope.launch {
            next.link.collect { link ->
                _state.update { it.copy(link = link) }
                if (link == Link.UNREACHABLE) unreachable()
            }
        }
    }

    /** The client has given up getting through: say so plainly and go back to the menu. */
    private fun unreachable() {
        val where = if (onInternet) "السيرفر" else "الطاولة"
        voice.stopAll()
        listening?.cancel()
        client?.close()
        client = null
        pump?.cancel()
        lastView = null
        stopHosting()
        _state.update {
            it.copy(
                screen = Screen.Menu, room = null, view = null, connecting = false, link = Link.UP,
                notice = "ما قدرت أوصل لـ$where. تأكد من النت وجرّب مرة ثانية",
            )
        }
    }

    private fun onMessage(message: ServerMessage) {
        if (onMoney(message) || onNames(message)) return
        when (message) {
            is ServerMessage.Welcome -> _state.update { it.copy(connecting = false) }

            is ServerMessage.RoomUpdate -> {
                announceIfHosting(message.room)
                if (onInternet) metAt(message.room.seats)
                if (onInternet && message.room.code != _state.value.lastRoom) rememberRoom(message.room.code)
                // A new room hears where this phone's microphone stands.
                if (message.room.code != _state.value.room?.code && voice.micOn.value) client?.send(ClientMessage.MicState(true))
                // Once the deal is done nobody else can sit down, so stop advertising it.
                if (message.room.started) beacon.stopAnnouncing()
                _state.update {
                    it.copy(
                        room = message.room,
                        draftRules = if (message.room.started) it.draftRules else message.room.rules,
                        screen = if (message.room.started) Screen.Table else Screen.Lobby,
                        connecting = false,
                    )
                }
                muteBlocked()
            }

            is ServerMessage.GameUpdate -> {
                // A view can be sent again with nothing played (somebody voting, or their
                // line dropping); the tiles it reports were already heard.
                val before = lastView
                val repeat = before != null && before.events == message.view.events &&
                    before.board == message.view.board && before.actingSeat == message.view.actingSeat &&
                    before.phase == message.view.phase && before.gameNumber == message.view.gameNumber
                if (!repeat) {
                    _reactions.tryEmit(react(before, message.view))
                    countSeason(message.view)
                    askForRating(before, message.view)
                    followCeremony(before, message.view)
                    yawnIfSlow(message.view)
                    adBetweenGames(before, message.view)
                    followSolo(before, message.view)
                    explainDeal(before, message.view)?.let { text -> _state.update { it.copy(notice = text) } }
                }
                // Everybody at the table hears when their game goes on or off the list.
                if (before != null && before.listed != message.view.listed && !message.view.spectating) {
                    val text = if (message.view.listed) "لعبتكم صارت تبين بـ«اللعبات الماشية»، أي واحد يگدر يتفرج"
                    else "لعبتكم ما تبين بعد للكل"
                    _state.update { it.copy(notice = text) }
                }
                lastView = message.view
                val steps = gatherSteps(_state.value.steps, before, message.view)
                _state.update { it.copy(view = message.view, screen = Screen.Table, connecting = false, steps = steps) }
                muteBlocked()
            }

            is ServerMessage.Avatar -> scope.launch(Dispatchers.Default) {
                val picture = decodePhoto(message.photo) ?: return@launch
                _state.update { it.copy(photos = it.photos + (message.playerId to picture)) }
                keepOwnPhoto(message)
            }

            is ServerMessage.EmoteShown -> {
                if (idAtSeat(_state.value, message.seat).let { it in _state.value.blocked || it in _state.value.muted }) return
                if (!message.emote.isFace) _reactions.tryEmit(react(message.emote))
                else if (_state.value.emojiSounds) _reactions.tryEmit(com.teera.app.sound.FACE_POP)
                val shown = ShownEmote(message.seat, message.emote, ++emoteCounter, message.from)
                _state.update { it.copy(emotes = (it.emotes + shown).takeLast(4)) }
                scope.launch {
                    delay(EMOTE_SHOWN_MS)
                    _state.update { s -> s.copy(emotes = s.emotes.filterNot { it.id == shown.id }) }
                }
            }

            // A refused move means the phone and the referee disagreed; the view attached
            // to the refusal is the truth, so take it and say why.
            is ServerMessage.MoveRejected -> _state.update {
                it.copy(view = message.view, notice = message.reason.explain())
            }

            is ServerMessage.Failure -> {
                // A server older than this app: said once, quietly, not after every tap.
                if (message.code == ErrorCode.UNSUPPORTED) {
                    if (toldServerIsOlder) { _state.update { it.copy(connecting = false) }; return }
                    toldServerIsOlder = true
                }
                if (message.code == ErrorCode.ROOM_NOT_FOUND) rememberRoom(null)
                // Sent out by the host: back to the menu, and no way back offered.
                if (message.code == ErrorCode.KICKED && _state.value.room != null) {
                    rememberRoom(null)
                    leave()
                    rememberRoom(null)
                    _state.update { it.copy(notice = message.explain()) }
                    return
                }
                _state.update { it.copy(notice = message.explain(), connecting = false) }
            }

            is ServerMessage.ChatMessage -> _state.update {
                // Somebody blocked writes to the table: this phone does not show it.
                if (idAtSeat(it, message.seat).let { id -> id in it.blocked || id in it.muted }) it
                else it.copy(chat = (it.chat + ChatLine(message.name, message.text, message.seat, message.atEpochMs)).takeLast(60))
            }

            ServerMessage.Pong -> Unit

            is ServerMessage.AlertResult -> {
                val team = _state.value.view?.teamName(message.againstTeam) ?: "الفريق"
                val text = when {
                    !message.upheld -> "ما انقبلت الخاوة على $team (${message.yes} من ${message.needed})"
                    message.penalty > 0 -> "انقبلت الخاوة على $team، وهاي الثالثة: +${message.penalty} عليهم"
                    else -> "انقبلت الخاوة على $team (${message.count} من ${_state.value.view?.rules?.alertsPerPenalty ?: 3})"
                }
                _state.update { it.copy(notice = text) }
            }

            is ServerMessage.UpdateAvailable -> offerUpdate(message)

            is ServerMessage.CafeSound -> _reactions.tryEmit(com.teera.app.sound.Reaction(cafe = listOf(message.name)))

            is ServerMessage.Daily -> onDaily(message)
            // The answer to the games against the bots comes on the presence line (onPresence).
            is ServerMessage.SoloSaved, is ServerMessage.Config, is ServerMessage.Wallet, is ServerMessage.InviteAnswer, is ServerMessage.Progress, is ServerMessage.HouseAdPicture,
            is ServerMessage.Profile, is ServerMessage.ProfileAnswer, is ServerMessage.NameCheck, is ServerMessage.NameSet, is ServerMessage.NameTaken, is ServerMessage.MatchPrice, is ServerMessage.Cup, is ServerMessage.Insight -> Unit

            is ServerMessage.AccountAnswer -> onAccount(message)
            is ServerMessage.SignInKeys -> _state.update { it.copy(signInKeys = message) }

            is ServerMessage.LiveGames -> _state.update { it.copy(liveGames = message.games, liveHidden = message.hidden) }

            is ServerMessage.LeaderboardIs, is ServerMessage.MatchIs, is ServerMessage.TournamentIs -> onPresence(message)

            is ServerMessage.TargetResult -> _state.update {
                it.copy(
                    notice = if (message.passed) "وافق الكل: اللعبة صارت لـ ${message.target}"
                    else "ما وافقوا كلهم، اللعبة تبقى لـ ${it.view?.rules?.target ?: ""}",
                )
            }

            is ServerMessage.TableNote -> _state.update { it.copy(notice = message.text) }

            is ServerMessage.ScreenshotTaken -> _state.update {
                it.copy(notice = "📸 ${message.name} أخذ سكرين شوت", screenshots = it.screenshots + 1)
            }

            is ServerMessage.Online, is ServerMessage.PlayerFound,
            is ServerMessage.Invited, is ServerMessage.InviteSent, is ServerMessage.Record,
            is ServerMessage.FeedbackReceived, is ServerMessage.Announcement, is ServerMessage.JoinAnswer,
            is ServerMessage.AccountDeleted -> onPresence(message)

            is ServerMessage.JoinAsked -> _state.update {
                if (message.playerId in it.blocked) it
                else it.copy(joinAsks = it.joinAsks.filter { a -> a.playerId != message.playerId } + message)
            }
        }
    }

    // -- lobby and play -----------------------------------------------------

    fun setBot(seat: Int, enabled: Boolean, difficulty: Difficulty = Difficulty.NORMAL) =
        client?.send(ClientMessage.SetBot(seat, enabled, difficulty))

    fun startMatch() = client?.send(ClientMessage.StartMatch)

    fun play(move: Move) = client?.send(ClientMessage.MakeMove(move))

    /**
     * "The next game": when the ad is due it plays first, and the next game follows it
     * ([adDone]); otherwise straight on.
     */
    fun nextGame() {
        val config = _state.value.config
        val now = com.teera.app.nowMillis()
        adMemory = com.teera.core.AdPlanner.today(adMemory, adDay())
        if (!testMode() && !_state.value.noAds && com.teera.core.AdPlanner.due(config.adRules, adMemory, now, lastEndWasMatch)) {
            // The mix from the admin page's ads tab: Google first or the game's own first, and
            // whichever has nothing ready leaves the slot to the other.
            val googleFirst = com.teera.core.AdPlanner.googleFirst(config.adRules)
            if (googleFirst && googleBetween(config, now)) return
            val house = if (config.houseAdsOn) com.teera.core.AdPlanner.pick(houseReady(config, com.teera.core.AdSpot.BETWEEN), AppInfo.PLATFORM, com.teera.core.AdSpot.BETWEEN, now, adMemory) else null
            if (house == null && !googleFirst && googleBetween(config, now)) return
            if (house != null) {
                adMemory = com.teera.core.AdPlanner.shown(adMemory, house.id, now, house.group)
                saveAdMemory()
                askHousePicture(house)
                nextAfterAd = true
                adUpAt = now
                _state.update { it.copy(adShowing = true, houseAd = house) }
                com.teera.app.ui.HouseAdsNow.between = house
                tap("house:${house.id}", "seen")
                return
            }
        }
        client?.send(ClientMessage.NextGame)
    }

    /** Google's ad between games, when it is switched on and one is ready; then the next game follows it. */
    private fun googleBetween(config: com.teera.core.AppConfig, now: Long): Boolean {
        if (!config.adsOn || !config.adRules.googleBetween) return false
        if (!ads.showInterstitial(adsFor(config)) { client?.send(ClientMessage.NextGame) }) return false
        tap("google:between", "seen")
        adMemory = com.teera.core.AdPlanner.shown(adMemory, "admob", now)
        saveAdMemory()
        return true
    }

    /** Google's rewarded video, when Google's ads and their videos are on and one is ready. */
    private fun googleRewarded(config: com.teera.core.AppConfig, onReward: () -> Unit): Boolean =
        config.adsOn && config.adRules.googleRewarded &&
            ads.showRewarded(adsFor(config), onReward = { tap("google:reward", "done"); onReward() }, onDone = {})

    /** The switches as this phone's ads use them: the developer's own phones get Google's test units. */
    private fun adsFor(config: com.teera.core.AppConfig): com.teera.core.AppConfig =
        if (config.isAdTester(_state.value.myId)) config.withTestUnits() else config

    /** Asks the server for a house ad's picture or video once (an uploaded one; the built-in ones carry their own). */
    private fun askHousePicture(ad: com.teera.core.HouseAd) {
        if (!ad.uploaded) return
        // A new upload ([HouseAd.media] changed) is fetched again.
        val key = "${ad.id}@${ad.media}"
        if (key in picturesAsked) return
        picturesAsked += key
        val message = ClientMessage.AskHouseAd(ad.id)
        val link = presence
        if (link != null) link.send(message) else client?.send(message)
    }

    /**
     * The game's own ads that can show now (item 26): an uploaded picture or video only once it
     * has come, so a slot never opens on an empty frame; the ones still to come are asked for,
     * ready for the next slot.
     */
    private fun houseReady(config: com.teera.core.AppConfig, spot: String): List<com.teera.core.HouseAd> {
        val now = com.teera.app.nowMillis()
        return config.houseAds.filter { ad ->
            if (!ad.uploaded) return@filter true
            if (ad.liveAt(now, AppInfo.PLATFORM, spot) || (spot == "reward" && com.teera.core.HouseKinds.isVideo(ad.kind))) askHousePicture(ad)
            ad.id in _state.value.housePictures
        }
    }

    /** The game's own video, or poster, for the dinars when Google's has none on this device. */
    private fun rewardHouseAd(): com.teera.core.HouseAd? {
        val config = _state.value.config
        val now = com.teera.app.nowMillis()
        val ready = houseReady(config, "reward")
        com.teera.core.AdPlanner.pickVideo(ready, AppInfo.PLATFORM, now, adMemory)?.let { return it }
        val posters = ready.filter { com.teera.app.ui.isDesignCard(it.kind) }
            .map { if (com.teera.core.AdSpot.BETWEEN in it.spots) it else it.copy(spots = it.spots + com.teera.core.AdSpot.BETWEEN) }
        return com.teera.core.AdPlanner.pick(posters, AppInfo.PLATFORM, com.teera.core.AdSpot.BETWEEN, now, adMemory.copy(seenToday = emptyMap()))
    }

    private val picturesAsked = mutableSetOf<String>()

    /** The home card was closed: not again this sitting. */
    private var homeClosed = false

    private fun myIdNow(): String = _state.value.myId

    /** Sends to the server over the presence link, or the game's link when that is all there is. */
    private fun toPresence(message: ClientMessage) {
        val link = presence
        if (link != null) link.send(message) else if (onInternet) client?.send(message)
    }

    /** Asks for a player's public profile; empty for one's own. */
    fun askProfile(playerId: String) {
        com.teera.app.ui.ProfileNow.myId = _state.value.myId
        com.teera.app.ui.ProfileNow.dinars = _state.value.dinars
        // No link to the server: say so at once rather than wait (review item 12).
        if (presence == null && !(onInternet && client != null)) {
            com.teera.app.ui.ProfileNow.failed = "offline"
            return
        }
        toPresence(ClientMessage.AskProfile(playerId))
    }

    /** Counts a look or a tap for the developer's numbers (ClientMessage.Tapped); nothing personal goes. */
    fun tap(what: String, step: String) {
        if (testMode()) return
        val message = ClientMessage.Tapped(what, step)
        val link = presence
        if (link != null) link.send(message) else if (onInternet) client?.send(message)
    }

    /** The home page's card from the game's own ads, for this sitting. */
    private fun pickHomeAd(config: com.teera.core.AppConfig) {
        if (!config.houseAdsOn || !config.adRules.homeCard || _state.value.noAds) {
            _state.update { if (it.homeAd == null) it else it.copy(homeAd = null) }
            com.teera.app.ui.HouseAdsNow.home = null
            return
        }
        val still = _state.value.homeAd?.let { held -> config.houseAds.firstOrNull { it.id == held.id } }
        val ad = still ?: com.teera.core.AdPlanner.pick(houseReady(config, com.teera.core.AdSpot.HOME), AppInfo.PLATFORM, com.teera.core.AdSpot.HOME, com.teera.app.nowMillis(), adMemory)
        ad?.let(::askHousePicture)
        _state.update { it.copy(homeAd = ad) }
        com.teera.app.ui.HouseAdsNow.home = if (homeClosed) null else ad
    }

    /** The card under a match's result, from the game's own ads; null when none is due. */
    fun afterMatchAd(): com.teera.core.HouseAd? {
        val config = _state.value.config
        if (!config.houseAdsOn || !config.adRules.afterCard || _state.value.noAds) return null
        return com.teera.core.AdPlanner.pick(houseReady(config, com.teera.core.AdSpot.AFTER), AppInfo.PLATFORM, com.teera.core.AdSpot.AFTER, com.teera.app.nowMillis(), adMemory)
            ?.also(::askHousePicture)
    }

    // -- the store tester call and the move to the store (TesterCall, StoreMove) ---------------

    /** Works out which call shows now, if any: the store move first once it is on, then the tester call. */
    private fun decideCall(config: com.teera.core.AppConfig) {
        val now = com.teera.app.nowMillis()
        val platform = AppInfo.PLATFORM
        fun closedRecently(key: String, hours: Int) = now - (prefs.getString(key, null)?.toLongOrNull() ?: 0L) < hours * 3600_000L
        val move = config.storeMove
        val moveUrl = if (platform == "ios") move.iosUrl else if (platform == "android") move.androidUrl else ""
        val tester = config.testers
        val testerUrl = if (platform == "ios") tester.iosUrl else if (platform == "android") tester.androidUrl else ""
        val call = when {
            move.mode != com.teera.core.CallMode.OFF && moveUrl.isNotEmpty() && !AppInfo.FROM_STORE &&
                (move.belowBuild == 0 || AppInfo.VERSION_CODE < move.belowBuild) &&
                (move.mode == com.teera.core.CallMode.BLOCK || !closedRecently(KEY_STORE_CLOSED, move.againHours)) ->
                ShownCall("store", move.mode, move.title, move.text, move.button, moveUrl)
            tester.mode != com.teera.core.CallMode.OFF && testerUrl.isNotEmpty() &&
                !AppInfo.FROM_STORE && !AppInfo.FROM_STORE_TEST &&
                !prefs.getBoolean(KEY_TESTER_JOINED, false) &&
                (tester.mode == com.teera.core.CallMode.BLOCK || !closedRecently(KEY_TESTER_CLOSED, tester.againHours)) ->
                ShownCall(
                    "tester", tester.mode, tester.title, tester.text, tester.button, testerUrl,
                    // Google's group is Google Play's step; TestFlight's link needs none.
                    groupUrl = if (platform == "android") tester.groupUrl else "", groupButton = tester.groupButton,
                    groupDone = prefs.getBoolean(KEY_TESTER_GROUP, false),
                )
            else -> null
        }
        val before = _state.value.call
        _state.update { it.copy(call = call) }
        com.teera.app.ui.HouseAdsNow.call = call
        if (call != null && call != before) tap(call.what, "seen")
    }

    /** The call's button: its link opens; a tester who tapped join is not asked again. */
    fun callTapped() {
        val call = _state.value.call ?: return
        tap(call.what, "click")
        if (call.what == "tester") prefs.edit().putBoolean(KEY_TESTER_JOINED, true).apply()
        // A blocking store move stays until they have the store's version; a tester call goes.
        if (call.what == "tester" || call.mode != com.teera.core.CallMode.BLOCK) {
            _state.update { it.copy(call = null) }
            com.teera.app.ui.HouseAdsNow.call = null
        }
    }

    /** The tester call's first step: Google's group opened; the card stays for the second. */
    fun callGroupTapped() {
        val call = _state.value.call ?: return
        if (call.what != "tester" || call.groupUrl.isEmpty()) return
        tap("tester", "group")
        prefs.edit().putBoolean(KEY_TESTER_GROUP, true).apply()
        val next = call.copy(groupDone = true)
        _state.update { it.copy(call = next) }
        com.teera.app.ui.HouseAdsNow.call = next
    }

    /** A card closed: it comes back after the page's hours. A blocking one cannot be closed. */
    fun callClosed() {
        val call = _state.value.call ?: return
        if (call.mode == com.teera.core.CallMode.BLOCK) return
        tap(call.what, "close")
        prefs.edit().putString(if (call.what == "store") KEY_STORE_CLOSED else KEY_TESTER_CLOSED, com.teera.app.nowMillis().toString()).apply()
        _state.update { it.copy(call = null) }
        com.teera.app.ui.HouseAdsNow.call = null
    }

    fun takeSeat(seat: Int) = client?.send(ClientMessage.TakeSeat(seat))

    fun chat(text: String) {
        if (text.isNotBlank()) client?.send(ClientMessage.Chat(text.trim().take(200)))
    }

    /** Let the watchers see this player's tiles, or stop. */
    fun showHand(shown: Boolean) = client?.send(ClientMessage.ShowHand(shown))

    /** A watcher moves to another player's shoulder. */
    fun watch(seat: Int) = client?.send(ClientMessage.Watch(seat))

    /** Shows the update window, unless this player already put this version off. */
    private fun offerUpdate(update: ServerMessage.UpdateAvailable) {
        if (update.versionCode <= AppInfo.VERSION_CODE) return
        val putOff = prefs.getInt(KEY_UPDATE_LATER, 0)
        if (!update.required && putOff >= update.versionCode) return
        _state.update { if (it.update == update) it else it.copy(update = update) }
    }

    /** "Later": not asked again about this version. */
    fun updateLater() {
        val update = _state.value.update ?: return
        if (update.required) return
        prefs.edit().putInt(KEY_UPDATE_LATER, update.versionCode).apply()
        _state.update { it.copy(update = null) }
    }

    fun setNotify(choice: com.teera.core.NotifyPrefs) {
        prefs.edit().putString(KEY_NOTIFY, com.teera.core.Protocol.json.encodeToString(com.teera.core.NotifyPrefs.serializer(), choice)).apply()
        _state.update { it.copy(notify = choice) }
        presence?.send(ClientMessage.SetNotify(choice))
        // The evening reminders follow their switch here too.
        val remind = choice.allows(com.teera.core.NotifyKind.REMINDER)
        if (remind != _state.value.reminders) setReminders(remind)
    }

    /** «جرّب إشعار»: the server sends a test notification in a few seconds, or says why it can't. */
    fun testPush(allowedOnPhone: Boolean = true) {
        // Switched off for Teera in the phone's own settings: nothing could show.
        if (!allowedOnPhone) {
            _state.update { it.copy(notice = "إشعارات طيرة مقفولة بإعدادات التليفون. شغّلها وارجع جرّب") }
            return
        }
        if (presence == null) startPresence()
        presence?.send(ClientMessage.AppEvent("push_check"))
            ?: _state.update { it.copy(notice = "ماكو اتصال بالسيرفر هسه، جرّب بعد شوية") }
    }

    private fun loadNotify(): com.teera.core.NotifyPrefs = prefs.getString(KEY_NOTIFY, null)?.let {
        runCatching { com.teera.core.Protocol.json.decodeFromString(com.teera.core.NotifyPrefs.serializer(), it) }.getOrNull()
    } ?: com.teera.core.NotifyPrefs(off = if (prefs.getBoolean(KEY_REMINDERS, true)) emptySet() else setOf(com.teera.core.NotifyKind.REMINDER))

    fun setReminders(on: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDERS, on).apply()
        _state.update { it.copy(reminders = on) }
        presence?.send(ClientMessage.Reminders(on))
    }

    /**
     * The look for the whole game. One not opened yet opens first, the way the developer set:
     * with dinars (the server takes them and answers), or with a rewarded ad: Google's when ads
     * are on and one is ready, else the game's own ad, watched to its end.
     */
    fun chooseSkin(skin: com.teera.app.ui.theme.Skin) {
        if (!skin.ready) return
        val looks = com.teera.app.ui.theme.Looks
        if (skin in looks.opened) return useSkin(skin)
        val config = _state.value.config
        if (config.unlockOf(skin.name) == com.teera.core.UnlockMode.DINAR) {
            pendingSkin = skin
            presence?.send(ClientMessage.Unlock(skin.name)) ?: _state.update { it.copy(walletNote = "تحتاج إنترنت حتى تفتحه بالدنانير") }
            return
        }
        if (googleRewarded(config) { openSkin(skin) }) return
        _state.update { it.copy(houseUnlock = skin) }
    }

    /** Sends what the missions page asks for, on whichever line is open. */
    private fun ask(message: ClientMessage) {
        presence?.send(message) ?: client?.send(message) ?: _state.update { it.copy(walletNote = "تحتاج إنترنت") }
    }

    /** The missions and league pages opened (or «حاول مرة ثانية»): ask, opening the line if it is closed. */
    fun askProgress() {
        if (presence == null) startPresence()
        presence?.send(ClientMessage.AskProgress)
    }
    fun claimMission(id: String) = ask(ClientMessage.ClaimMission(id))
    fun claimChest() = ask(ClientMessage.ClaimChest)
    fun buyFreeze() = ask(ClientMessage.BuyFreeze)
    fun claimStep(at: Int, pass: Boolean) = ask(ClientMessage.ClaimStep(at, pass))

    /**
     * Watch a rewarded ad for dinars: Google's when ads are on and one is ready, else the game's
     * own, watched to its end. The server pays, a few times a day at most.
     */
    fun earnWithAd() {
        val config = _state.value.config
        if (_state.value.progress?.adsLeft == 0) {
            _state.update { it.copy(walletNote = "خلصت إعلانات اليوم، ترجع باچر") }
            return
        }
        if (googleRewarded(config) { ask(ClientMessage.AdWatched) }) return
        _state.update { it.copy(houseEarn = true) }
    }

    fun houseEarnDone(watched: Boolean) {
        // One ad, one reward: a second tap on «خذ جائزتك» before the ad closes sends nothing.
        if (!_state.value.houseEarn) return
        _state.update { it.copy(houseEarn = false) }
        val forMatch = earningForMatch
        earningForMatch = false
        if (watched) {
            tap("house:earn", "done")
            if (forMatch) client?.send(ClientMessage.MatchAfterAd) else ask(ClientMessage.AdWatched)
        }
    }

    /**
     * «ضاعف ربحك» under a won match's result: the player chose to watch a video, Google's when
     * its videos are on and one is ready, else the game's own, watched to its end. The server
     * pays the match's dinars again, once, within a while of the win.
     */
    fun doubleWin() {
        if ((_state.value.progress?.doubleWin ?: 0) <= 0) return
        if (googleRewarded(_state.value.config) { doubleAsked = true; ask(ClientMessage.DoubleWin) }) return
        com.teera.app.ui.DoubleWinNow.playing = true
    }

    /** «ضاعف ربحك» was asked of the server: its answer shows in the card's place. */
    private var doubleAsked = false

    fun doubleWinDone(watched: Boolean) {
        com.teera.app.ui.DoubleWinNow.playing = false
        if (watched) {
            tap("house:earn", "done")
            doubleAsked = true
            ask(ClientMessage.DoubleWin)
        }
    }

    /** The house ad playing now pays for a game with people, not for dinars. */
    private var earningForMatch = false

    /** «العب ويا ناس» paid for by an ad: Google's when ads are on and one is ready, else the game's own. */
    fun matchWithAd() {
        val config = _state.value.config
        if (googleRewarded(config) { client?.send(ClientMessage.MatchAfterAd) }) return
        earningForMatch = true
        _state.update { it.copy(houseEarn = true) }
    }

    /** «العب ويا ناس» after the day's free games: this one paid with dinars, as the player chose. */
    fun matchWithDinars() {
        client?.send(ClientMessage.PayMatch) ?: _state.update { it.copy(walletNote = "تحتاج إنترنت") }
    }

    /** Set while a day ticket bought from the play card waits for its wallet, to look for a table then. */
    private var ticketThenMatch = false

    /** «تذكرة اليوم»: bought on the game's line; from the play card the table is looked for once it is held. */
    fun buyDayTicket(thenMatch: Boolean = false) {
        val link = (if (thenMatch) client ?: presence else presence ?: client) ?: return _state.update { it.copy(walletNote = "تحتاج إنترنت") }
        ticketThenMatch = thenMatch && client != null
        link.send(ClientMessage.Unlock(com.teera.core.Store.DAY_TICKET))
    }

    /**
     * Buys a thing of the store with dinars: a frame through its own desk (it is worn at once),
     * a look the way looks open, anything else by name. The server answers with the wallet.
     */
    fun buyItem(item: com.teera.core.StoreItem) {
        when (item.section) {
            com.teera.core.StoreSection.FRAMES -> toPresence(ClientMessage.BuyFrame(item.id.removePrefix("frame:")))
            com.teera.core.StoreSection.THEMES -> com.teera.app.ui.theme.Skin.entries.firstOrNull { it.name == item.id }?.let(::chooseSkin)
            else -> presence?.send(ClientMessage.Unlock(item.id)) ?: _state.update { it.copy(walletNote = "تحتاج إنترنت حتى تشتريه") }
        }
    }

    /** The server said what this player owns, this time the app is open. */
    private var walletHeard = false

    /** What this phone last heard it owns and what the store sells, for before the server answers. */
    private fun loadShelf() {
        val shelf = com.teera.app.ui.Shelf
        shelf.opened = prefs.getString(KEY_OPENED, null).orEmpty().split(",").filter { it.isNotBlank() }.toSet()
        prefs.getString(KEY_STORE_RULES, null)?.let { saved ->
            runCatching { shelf.rules = com.teera.core.Protocol.json.decodeFromString(com.teera.core.StoreRules.serializer(), saved) }
        }
    }

    /**
     * A felt, bones or picture this player no longer has (a new player's pick on a phone that
     * had the old free ones) goes back to the game's own, so the table never shows a locked look.
     */
    private fun keepOwnLooks() {
        // Only once the server said what this player owns: before that, nothing is taken away.
        if (!walletHeard) return
        val shelf = com.teera.app.ui.Shelf
        val looks = com.teera.app.ui.theme.Looks
        if (!shelf.hasFelt(looks.felt)) chooseFelt(com.teera.app.ui.theme.FeltStyle.GREEN)
        if (!shelf.hasBones(looks.bones)) chooseBones(com.teera.app.ui.theme.BoneStyle.IVORY)
        val avatar = _state.value.avatar
        avatar.removePrefix("p:").toIntOrNull()?.takeIf { avatar.startsWith("p:") && !shelf.hasAvatar(it) }?.let { choosePreset(0) }
    }

    /** What the missions, league and store pages need, the same on every platform. */
    fun quests(state: UiState): com.teera.app.ui.Quests = com.teera.app.ui.Quests(
        view = state.progress,
        earning = state.houseEarn,
        onClaim = ::claimMission,
        onChest = ::claimChest,
        onFreeze = ::buyFreeze,
        onStep = ::claimStep,
        onTicket = { at, goal -> ask(ClientMessage.ClaimStep(at, pass = true, goal = goal)) },
        onEarn = ::earnWithAd,
        onEarnDone = ::houseEarnDone,
        onOpen = { askProgress(); askDayQuietly() },
        // The run of days, its gifts by day (the admin page's) and the day's page (item 8).
        day = state.dayKept?.takeIf { state.hasInternetServer }?.let { d ->
            com.teera.app.ui.DayCard(d.streak, d.best, d.cups, state.config.economy.dailyDinars, onOpen = ::showDaily)
        },
        cup = state.cup?.takeIf { state.config.features.weeklyCup && state.hasInternetServer }?.let { view ->
            com.teera.app.ui.CupCard(view, onSignUp = ::cupSignUp, onLeave = ::cupLeave, onOpen = { openCup(view) })
        },
    )

    // -- «بطولة الأسبوع» ---------------------------------------------------------------

    /** Signs up for the week's cup: alone, or beside the friend whose code is [partnerCode]. */
    fun cupSignUp(partnerCode: String = "") {
        if (presence == null) startPresence()
        presence?.send(ClientMessage.CupSignUp(partnerCode.trim().uppercase().filter(Char::isLetterOrDigit).take(6)))
    }

    fun cupLeave() { presence?.send(ClientMessage.CupLeave) }

    /** The cup's bracket, once drawn, on the tournament page as any tournament. */
    private fun openCup(view: com.teera.core.CupView) {
        val id = view.tournamentId ?: return
        cupFromHome = true
        openTournament(id)
    }

    /** The cup's bracket was opened from the home card: back goes home, not to the ranking. */
    private var cupFromHome = false

    /** The game's own ad that opened a look ended: watched to the end opens it. */
    fun houseUnlockDone(watched: Boolean) {
        val skin = _state.value.houseUnlock ?: return
        _state.update { it.copy(houseUnlock = null) }
        if (watched) { tap("house:earn", "done"); openSkin(skin) }
    }

    private var pendingSkin: com.teera.app.ui.theme.Skin? = null

    private fun openSkin(skin: com.teera.app.ui.theme.Skin) {
        val looks = com.teera.app.ui.theme.Looks
        looks.opened = looks.opened + skin
        prefs.edit().putString(KEY_SKINS, looks.opened.joinToString(",") { it.name }).apply()
        useSkin(skin)
    }

    private fun useSkin(skin: com.teera.app.ui.theme.Skin) {
        com.teera.app.ui.theme.Looks.skin = skin
        prefs.edit().putString(KEY_SKIN, skin.name).apply()
    }

    /** Google's ads on this device (AdMob on Android); none elsewhere. Set by the app before it starts. */
    var ads: AdNetwork = AdNetwork.NONE
        set(value) {
            field = value
            value.start(_state.value.config)
        }

    /** The store on this device (Google Play on Android); none elsewhere. */
    var store: Store = Store.NONE

    /** The store's rating window on this device. */
    var reviews: Reviews = Reviews.NONE

    fun walletNoteSeen() = _state.update { it.copy(walletNote = null) }

    fun inviteAnswerSeen() = _state.update { it.copy(inviteAnswer = null) }

    /** A friend's code typed in by somebody new. */
    fun useInvite(code: String) {
        val clean = code.uppercase().filter { it.isLetterOrDigit() }
        if (clean.length != 6) {
            _state.update { it.copy(inviteAnswer = ServerMessage.InviteAnswer(false, "الكود 6 حروف وأرقام")) }
            return
        }
        presence?.send(ClientMessage.UseInvite(clean))
            ?: _state.update { it.copy(inviteAnswer = ServerMessage.InviteAnswer(false, "تحتاج إنترنت")) }
    }

    /** Buys from the store; the server checks the purchase before the dinars come. */
    fun buy(product: String) {
        if (!_state.value.config.purchasesOn) return
        store.buy(product) { bought, token ->
            presence?.send(ClientMessage.Purchased(bought, token, AppInfo.PLATFORM))
            store.handed(token)
        }
    }

    /** As if the server said it: for the screenshots and tests of the store and invite pages. */
    fun hearForTest(message: ServerMessage) {
        onMoney(message)
    }

    /** The server's switches, the dinars, a friend's code: on whichever line they come. */
    private fun onMoney(message: ServerMessage): Boolean {
        when (message) {
            is ServerMessage.Config -> {
                _state.update { it.copy(config = message.config) }
                widgetFeed { it.copy(rules = message.config.widget) }
                // A widget already on a home screen gets its dinars (the server pays once per player).
                if (message.config.features.widget && widgetsOnScreen() > 0) presence?.send(ClientMessage.WidgetAdded(widgetPlatform.orEmpty()))
                considerWidgetAsk(message.config)
                tourHeard = true
                considerTour(message.config.updateTour)
                decideCall(message.config)
                pickHomeAd(message.config)
                com.teera.app.ui.HouseAdsNow.features = message.config.features
                com.teera.app.ui.CelebrationNow.config = message.config.celebration
                com.teera.app.ui.SocialNow.social = message.config.social
                com.teera.app.ui.TableViewNow.adminDefault = com.teera.core.TableViews.valid(message.config.tableView)
                com.teera.app.ui.TableViewNow.adminDefaultBig = message.config.tableViewBig.takeIf { it in com.teera.core.TableViews.ALL }.orEmpty()
                com.teera.app.ui.TableViewNow.oldBendUnits = message.config.oldBendUnits.coerceAtLeast(0)
                com.teera.app.ui.NotifyNow.adminDefault = message.config.notifyDefault
                com.teera.app.ui.ProfileNow.giftChoices = message.config.gifts.choices
                com.teera.app.ui.Shelf.rules = message.config.store
                prefs.edit().putString(KEY_STORE_RULES, com.teera.core.Protocol.json.encodeToString(com.teera.core.StoreRules.serializer(), message.config.store)).apply()
                keepOwnLooks()
                // One's own frame, for the picture on the home page.
                if (message.config.features.frames) askProfile("")
                ads.start(adsFor(message.config))
                if (message.config.purchasesOn) store.prices { p -> _state.update { it.copy(prices = p) } }
            }
            is ServerMessage.Wallet -> {
                // Looks opened with dinars on any phone are open on this one too.
                val looks = com.teera.app.ui.theme.Looks
                val fromServer = message.opened.mapNotNull { name -> com.teera.app.ui.theme.Skin.entries.firstOrNull { it.name == name } }
                if (fromServer.any { it !in looks.opened }) {
                    looks.opened = looks.opened + fromServer
                    prefs.edit().putString(KEY_SKINS, looks.opened.joinToString(",") { it.name }).apply()
                }
                com.teera.app.ui.Shelf.opened = message.opened.toSet()
                prefs.edit().putString(KEY_OPENED, message.opened.joinToString(",")).apply()
                walletHeard = true
                keepOwnLooks()
                pendingSkin?.let { skin -> if (skin.name in message.opened) { pendingSkin = null; useSkin(skin) } }
                if (ticketThenMatch && com.teera.core.Store.hasTicket(message.opened, com.teera.app.ui.Shelf.today())) { ticketThenMatch = false; client?.send(ClientMessage.FindMatch) }
                if (message.note.isNotEmpty()) pendingSkin = null
                _state.update {
                    it.copy(
                        dinars = message.dinars,
                        noAds = com.teera.core.Products.NO_ADS in message.opened,
                        walletNote = message.note.ifEmpty { it.walletNote },
                    )
                }
                com.teera.app.ui.ProfileNow.dinars = message.dinars
                com.teera.app.ui.InsightNow.wallet(message.dinars, com.teera.core.INSIGHT_ITEM in message.opened, message.note)
            }
            is ServerMessage.InviteAnswer -> _state.update { it.copy(inviteAnswer = message) }
            is ServerMessage.MatchPrice -> {
                // The choice replaces the note: an ad for this game, or dinars to earn.
                _state.update { it.copy(walletNote = null) }
                com.teera.app.ui.QuickPlayNow.asked = message
            }
            is ServerMessage.Profile -> {
                val profile = message.profile
                val now = com.teera.app.ui.ProfileNow
                if (profile?.mine == true) seedCups(profile)
                if (profile?.mine == true) {
                    now.myFrame = profile.frame
                    com.teera.app.ui.Shelf.myFrames = profile.frames.toSet()
                }
                if (profile != null && now.open?.playerId == profile.playerId) {
                    now.photos = _state.value.photos
                    now.profile = profile
                }
            }
            is ServerMessage.ProfileAnswer -> {
                val now = com.teera.app.ui.ProfileNow
                now.note = when (message.what) {
                    "like" -> if (message.ok) "وصله اللايك ❤️" else if (message.why == "today") "عجبك اليوم، ارجع باچر" else ""
                    "gift" -> when {
                        message.ok -> "وصلت الهدية 🎁"
                        message.why == "limit" -> "خلص حد هدايا اليوم"
                        message.why == "dinars" -> "ما عندك دنانير كافية"
                        else -> "ما وصلت الهدية"
                    }
                    "giftItem" -> {
                        if (!message.ok) _state.update { s -> s.copy(walletNote = when (message.why) {
                            "owned" -> "صديقك عنده هالشي"
                            "dinars" -> "ما عندك دنانير كافية"
                            "off" -> "الهدايا متوقفة هسه"
                            else -> "ما وصلت الهدية"
                        }) }
                        ""
                    }
                    "frame" -> when {
                        message.ok -> { now.myFrame = message.why; if (message.why.isEmpty()) "شلت الإطار" else "لبست الإطار ✨" }
                        message.why == "dinars" -> "ما عندك دنانير كافية"
                        else -> "هذا الإطار بعده مقفول"
                    }
                    else -> ""
                }
                // The profile again, so the likes, the gifts and the frame show as they are now.
                if (message.ok) now.open?.let { askProfile(if (it.playerId == myIdNow()) "" else it.playerId) }
            }
            is ServerMessage.HouseAdPicture -> if (message.picture.isNotEmpty()) {
                runCatching { @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class) kotlin.io.encoding.Base64.decode(message.picture) }.getOrNull()?.let { bytes ->
                    _state.update { it.copy(housePictures = it.housePictures + (message.id to bytes)) }
                    com.teera.app.ui.HouseAdsNow.pictures = _state.value.housePictures
                }
            }
            is ServerMessage.Progress -> _state.update {
                // A league up (item 29): its cup waits for the match's end.
                val oldTier = it.progress?.league?.tier
                if (oldTier != null && message.view.league.tier > oldTier) {
                    com.teera.app.ui.CelebrationNow.award(com.teera.app.ui.Cups.league(message.view.league.tier, nowMillis()))
                }
                val say = message.note.ifEmpty { message.view.league.note }
                it.copy(progress = message.view, walletNote = say.ifEmpty { null } ?: it.walletNote, season = seasonFrom(message.view, it.season))
            }.also {
                val double = com.teera.app.ui.DoubleWinNow
                double.dinars = message.view.doubleWin
                if (doubleAsked && message.note.isNotEmpty()) { double.said = message.note; doubleAsked = false }
                // A later visit the same day brings no run of days: ask for it, for the badge by the cup (item 8).
                if (_state.value.dayKept == null) askDayQuietly()
            }
            // The week's cup: the home card follows it; a word (signed up, drawn, won) said once.
            is ServerMessage.Cup -> {
                _state.update { it.copy(cup = message.cup, walletNote = message.note.ifEmpty { null } ?: it.walletNote) }
                // A place in the final (item 29): its cup now on the home page, or at the match's end at a table.
                if (message.place in 1..2) com.teera.app.ui.CelebrationNow.award(
                    com.teera.app.ui.Cups.weekly(message.place, message.cup?.partner.orEmpty(), message.dinars, nowMillis()),
                    now = _state.value.view == null,
                )
                // The widget celebrates a cup won (item 28 extra 8, with item 29), once per cup.
                val cup = message.cup
                if (cup != null && cup.mine && cup.champion.isNotBlank() && _state.value.playerName.isNotBlank() && cup.champion.contains(_state.value.playerName)) {
                    widgetFeed { w -> if (w.cupName == cup.name && nowMillis() - w.cupAt < 24 * 3_600_000L) w else w.copy(cupAt = nowMillis(), cupName = cup.name, cupDinars = cup.winnerDinars) }
                }
            }
            // «تحليل لعبك» and «شهرك بطيرة» (ui/Insight.kt).
            is ServerMessage.Insight -> com.teera.app.ui.InsightNow.heard(message.answer)
            else -> return false
        }
        return true
    }

    /**
     * After a match played to its end (not watched), every so many: the store's own rating
     * window, never more than once a month, and nothing given for it.
     */
    private fun askForRating(before: PlayerView?, view: PlayerView) {
        if (view.spectating || view.phase != com.teera.core.Phase.MATCH_OVER || before?.phase == com.teera.core.Phase.MATCH_OVER) return
        // A match won: the widget shows it for a few hours (item 28).
        val mine = com.teera.core.teamOf(view.yourSeat)
        if (view.scores.getOrElse(mine) { 0 } > view.scores.getOrElse(1 - mine) { 0 }) widgetFeed { it.copy(winAt = nowMillis()) }
        val matches = prefs.getInt(KEY_MATCHES_DONE, 0) + 1
        prefs.edit().putInt(KEY_MATCHES_DONE, matches).apply()
        val now = nowMillis()
        if (ReviewPlan.due(matches, _state.value.config.reviewEvery, (prefs.getString(KEY_REVIEW_ASKED, null)?.toLongOrNull() ?: 0L), now)) {
            prefs.edit().putString(KEY_REVIEW_ASKED, now.toString()).apply()
            appEvent("review_asked")
            reviews.ask()
        }
    }

    // -- item 29: the cup ceremony after a whole match ------------------------------------

    init {
        val now = com.teera.app.ui.CelebrationNow
        now.history = now.decodeHistory(prefs.getString(KEY_CUP_HISTORY, null))
        now.seen = now.decodeSeen(prefs.getString(KEY_CUP_SEEN, null))
        now.playerName = _state.value.playerName
        // Players from before the ceremony who have finished matches here: no "first" cups now.
        if (!prefs.getBoolean(KEY_CUP_FIRST_WIN, false) && prefs.getInt(KEY_MATCHES_DONE, 0) >= 3) {
            prefs.edit().putBoolean(KEY_CUP_FIRST_WIN, true).putBoolean(KEY_CUP_FIRST_TEERA, true).apply()
        }
        now.save = {
            prefs.edit()
                .putString(KEY_CUP_HISTORY, now.encodeHistory())
                .putString(KEY_CUP_SEEN, now.encodeSeen())
                // The widget (item 28) shows the newest cup for a day.
                .putString(KEY_CUP_LAST, now.lastForWidget())
                .apply()
        }
    }

    /** What the player had when the match began, for «حصيلة المباراة». */
    private class TallyBase(val dinars: Int, val stars: Int, val done: Set<String>)
    private var tallyBase: TallyBase? = null

    /** Wins against the bots by level, counted here and topped up from the server's count. */
    private fun trainingWins(): Map<String, Int> = prefs.getString(KEY_CUP_TRAINING, null).orEmpty().split(',').mapNotNull {
        val (k, v) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        v.toIntOrNull()?.let { n -> k to n }
    }.toMap()

    private fun keepTrainingWins(wins: Map<String, Int>) {
        prefs.edit().putString(KEY_CUP_TRAINING, wins.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
    }

    /** One's own profile: the server's training wins (so a new phone counts on from there) and the shelf's counts. */
    private fun seedCups(profile: com.teera.core.PublicProfile) {
        val mine = trainingWins()
        val merged = (mine.keys + profile.training.wins.keys).associateWith { maxOf(mine[it] ?: 0, profile.training.wins[it] ?: 0) }
        if (merged != mine) keepTrainingWins(merged)
        // The server's books know this player has won or flown before (another phone): no "first" cup for it.
        profile.record?.let { r ->
            if (r.wins > 0) prefs.edit().putBoolean(KEY_CUP_FIRST_WIN, true).apply()
            if (r.teeras > 0) prefs.edit().putBoolean(KEY_CUP_FIRST_TEERA, true).apply()
        }
        com.teera.app.ui.CelebrationNow.serverCounts =
            profile.training.cups.mapKeys { "${com.teera.app.ui.CupKinds.TRAINING}-${it.key}" } + (com.teera.app.ui.CupKinds.DAYS to profile.cups)
    }

    /**
     * Item 29: a match beginning keeps what the player had; a match played to its end (not
     * watched) brings its cups: a training cup every ten wins at a level against the bots, and
     * the records (first win, first teera, a new longest run of wins). They are shown when the
     * result is closed (CelebrationNow.matchClosed), never mid-game.
     */
    private fun followCeremony(before: PlayerView?, view: PlayerView) {
        if (view.spectating) return
        val over = view.phase == com.teera.core.Phase.MATCH_OVER
        val began = !over && (before == null || before.phase == com.teera.core.Phase.MATCH_OVER || view.gameNumber < before.gameNumber)
        if (began) {
            val p = _state.value.progress
            tallyBase = TallyBase(_state.value.dinars ?: 0, p?.stars ?: 0, p?.missions.orEmpty().filter { it.done }.map { it.id }.toSet())
            return
        }
        if (!over || before?.phase == com.teera.core.Phase.MATCH_OVER) return
        val now = nowMillis()
        val cups = com.teera.app.ui.CelebrationNow
        val won = view.losingTeam != view.yourTeam
        if (won && _state.value.offline) {
            val level = soloDifficulty.name
            val wins = trainingWins().toMutableMap()
            val n = (wins[level] ?: 0) + 1
            wins[level] = n
            keepTrainingWins(wins)
            if (n % com.teera.core.Training.PER_CUP == 0) cups.award(com.teera.app.ui.Cups.training(level, n / com.teera.core.Training.PER_CUP, now))
        }
        if (won && !prefs.getBoolean(KEY_CUP_FIRST_WIN, false)) {
            prefs.edit().putBoolean(KEY_CUP_FIRST_WIN, true).apply()
            cups.award(com.teera.app.ui.Cups.firstWin(now))
        }
        val flew = view.history.any { it.end == com.teera.core.GameEnd.TEERA && it.winnerSeat == view.yourSeat }
        if (flew && !prefs.getBoolean(KEY_CUP_FIRST_TEERA, false)) {
            prefs.edit().putBoolean(KEY_CUP_FIRST_TEERA, true).apply()
            cups.award(com.teera.app.ui.Cups.firstTeera(now))
        }
        val run = if (won) prefs.getInt(KEY_CUP_RUN, 0) + 1 else 0
        val best = prefs.getInt(KEY_CUP_BEST, 0)
        prefs.edit().putInt(KEY_CUP_RUN, run).apply()
        if (run > best) {
            prefs.edit().putInt(KEY_CUP_BEST, run).apply()
            if (run >= cups.config.streakFrom) cups.award(com.teera.app.ui.Cups.streak(run, now))
        }
        // The tally is read when the result is closed: the server's dinars and stars have come by then.
        val base = tallyBase
        tallyBase = null
        cups.tally = {
            base?.let { b ->
                val s = _state.value
                val p = s.progress
                val stars = p?.stars ?: 0
                val next = p?.road.orEmpty().firstOrNull { !it.claimed && it.at > b.stars }
                com.teera.app.ui.MatchTally(
                    dinars = ((s.dinars ?: 0) - b.dinars).coerceAtLeast(0),
                    stars = (stars - b.stars).coerceAtLeast(0),
                    starsHave = stars,
                    nextAt = next?.at ?: 0,
                    nextPrize = next?.text.orEmpty(),
                    missions = p?.missions.orEmpty().filter { it.done && it.id !in b.done }.map { it.text },
                )
            }
        }
    }

    fun setEmojiSounds(on: Boolean) {
        prefs.edit().putBoolean(KEY_EMOJI_SOUNDS, on).apply()
        _state.update { it.copy(emojiSounds = on) }
    }

    /**
     * The season as the server counts it (every device of the player's, item 6): its matches
     * won are the ticket's; the games and the night keep whichever count is further along.
     */
    private fun seasonFrom(view: com.teera.core.ProgressView, mine: SeasonProgress): SeasonProgress {
        if (view.seasonStarts <= 0) return mine
        val next = SeasonProgress(maxOf(mine.played, view.seasonPlayed), view.seasonWon, mine.newYearNight || view.seasonNight)
        if (next != mine) prefs.edit().putString(KEY_SEASON, "${next.played},${next.won},${next.newYearNight}").apply()
        return next
    }

    /** A finished game, counted for the season when it is on. */
    private fun countSeason(view: PlayerView) {
        val now = nowMillis()
        if (!WinterSeason.on(now)) return
        val (_, won) = seasonGame(view) ?: return
        val old = _state.value.season
        // Once the server counts the season, its wins (matches, as the ticket asks) are the ones shown.
        val serverCounts = (_state.value.progress?.seasonStarts ?: 0L) > 0
        val next = old.copy(
            played = old.played + 1,
            won = old.won + if (won && !serverCounts) 1 else 0,
            newYearNight = old.newYearNight || WinterSeason.newYearNight(now),
        )
        prefs.edit().putString(KEY_SEASON, "${next.played},${next.won},${next.newYearNight}").apply()
        _state.update { it.copy(season = next) }
    }

    fun chooseFelt(style: com.teera.app.ui.theme.FeltStyle) {
        com.teera.app.ui.theme.Looks.felt = style
        prefs.edit().putString(KEY_FELT, style.name).apply()
    }

    fun chooseBones(style: com.teera.app.ui.theme.BoneStyle) {
        com.teera.app.ui.theme.Looks.bones = style
        prefs.edit().putString(KEY_BONES, style.name).apply()
    }

    /** The lesson for somebody new; it opens by itself the first time the app does. */
    fun showTutorial() = _state.update { it.copy(screen = Screen.Tutorial) }

    fun closeTutorial() {
        // Somebody new has just learnt the game as it is now: this version's tour tells them nothing.
        prefs.edit().putBoolean(KEY_TUTORIAL_SEEN, true).putString(KEY_TOUR_SEEN, _state.value.config.updateTour.id)
            .putString(KEY_NEWS_SEEN, AppInfo.VERSION_NAME).apply()
        com.teera.app.ui.NewsDot.on = false
        _state.update { if (it.screen == Screen.Tutorial) it.copy(screen = Screen.Menu) else it }
    }

    // -- the update tour (item 7) ------------------------------------------------------------

    /** The server's tour came (or its time to come passed); later words change nothing shown. */
    private var tourHeard = false

    /**
     * Shows [tour] over the home if this player knew the game before (they have had the lesson),
     * this build is at least the version it tells of, and they have not seen this one yet.
     */
    private fun considerTour(tour: com.teera.core.UpdateTour) {
        if (testMode() || !prefs.getBoolean(KEY_TUTORIAL_SEEN, false)) return
        val now = com.teera.app.ui.UpdateTourNow.tour
        // Only the pages this app can show (a widget page is for phones): none left, no tour.
        val shown = tour.copy(pages = tour.pagesFor(com.teera.app.ui.UpdateTourNow.HAS_WIDGETS))
        when {
            shown.dueFor(AppInfo.VERSION_NAME, prefs.getString(KEY_TOUR_SEEN, null).orEmpty()) -> if (now == null || now.id == tour.id) com.teera.app.ui.UpdateTourNow.tour = shown
            // Switched off from the admin page while it was waiting: it goes.
            now != null && now.id == tour.id -> com.teera.app.ui.UpdateTourNow.tour = null
        }
    }

    /** The tour ends, read through or skipped: it is not shown again until the admin page asks. */
    private fun tourDone(read: Boolean) {
        val tour = com.teera.app.ui.UpdateTourNow.tour ?: return
        prefs.edit().putString(KEY_TOUR_SEEN, tour.id).apply()
        com.teera.app.ui.UpdateTourNow.tour = null
        appEvent((if (read) "tour_done:" else "tour_skipped:") + tour.id)
    }

    /** From the lesson's last page: a first game, against easy bots. */
    fun tryFromTutorial() {
        closeTutorial()
        playOffline(Difficulty.EASY)
    }

    // -- tournaments ------------------------------------------------------------------

    private var creatingTournament = false

    private fun knownTournaments(): List<String> =
        prefs.getString(KEY_TOURNAMENTS, null).orEmpty().split(',').filter { it.isNotBlank() }

    private fun rememberTournament(id: String) {
        val ids = (listOf(id) + knownTournaments().filter { it != id }).take(20)
        prefs.edit().putString(KEY_TOURNAMENTS, ids.joinToString(",")).apply()
    }

    fun createTournament(name: String, teams: List<String>) {
        if (presence == null) startPresence()
        creatingTournament = true
        presence?.send(ClientMessage.CreateTournament(name, teams))
    }

    /** Opens a tournament by its code (one made here, or a friend's). */
    fun openTournament(id: String) {
        val code = id.trim().uppercase().filter(Char::isLetterOrDigit)
        if (code.isEmpty()) return
        if (presence == null) startPresence()
        _state.update { it.copy(screen = Screen.Tournament, tournamentId = code) }
        presence?.send(ClientMessage.AskTournament(code))
    }

    fun closeTournament() {
        val home = cupFromHome
        cupFromHome = false
        _state.update { if (it.screen == Screen.Tournament) it.copy(screen = if (home) Screen.Menu else Screen.Ranking) else it }
    }

    /** Opens the room for a tournament match (or joins it, if it is being played). */
    fun playTournamentMatch(id: String, round: Int, index: Int) {
        if (!_state.value.hasInternetServer) return noInternetServer()
        connectTo(_state.value.serverUrl, internet = true)
        client?.send(ClientMessage.PlayTournamentMatch(id, round, index))
    }

    fun setTournamentWinner(id: String, round: Int, index: Int, team: Int) =
        presence?.send(ClientMessage.SetTournamentWinner(id, round, index, team))

    /** The ranking: players, and the strongest pairs. */
    fun showRanking() {
        if (presence == null) startPresence()
        _state.update { it.copy(screen = Screen.Ranking, leaderboardLoading = true) }
        presence?.send(ClientMessage.AskLeaderboard)
        knownTournaments().forEach { presence?.send(ClientMessage.AskTournament(it)) }
        scope.launch {
            delay(RECORD_WAIT_MS)
            _state.update { if (it.leaderboardLoading) it.copy(leaderboardLoading = false) else it }
        }
    }

    fun closeRanking() = _state.update { if (it.screen == Screen.Ranking) it.copy(screen = Screen.Menu) else it }

    /** One of this player's matches, game by game. */
    fun openMatch(matchId: String, seat: Int) {
        if (matchId.isBlank()) return
        if (presence == null) startPresence()
        _state.update { it.copy(screen = Screen.Match, match = null, matchSeat = seat, matchLoading = true) }
        presence?.send(ClientMessage.AskMatch(matchId))
        scope.launch {
            delay(RECORD_WAIT_MS)
            _state.update { if (it.matchLoading) it.copy(matchLoading = false) else it }
        }
    }

    fun closeMatch() = _state.update { if (it.screen == Screen.Match) it.copy(screen = Screen.Profile) else it }

    /** The list of games being played, kept fresh while it is open. */
    fun showLive() {
        if (presence == null) startPresence()
        _state.update { it.copy(screen = Screen.Live) }
        livePoll?.cancel()
        livePoll = scope.launch {
            while (_state.value.screen == Screen.Live) {
                presence?.send(ClientMessage.ListLiveGames)
                delay(LIVE_POLL_MS)
            }
        }
    }

    fun closeLive() {
        livePoll?.cancel()
        _state.update { if (it.screen == Screen.Live) it.copy(screen = Screen.Menu) else it }
    }

    /** Walks into a listed game; it is already being played, so they watch. */
    fun watchLive(code: String) {
        livePoll?.cancel()
        join(code)
    }

    private var livePoll: Job? = null

    /** Lets anyone watch this table from the list, or takes it off. */
    fun setListed(listed: Boolean) = client?.send(ClientMessage.SetListed(listed))

    fun proposeTarget(target: Int) = client?.send(ClientMessage.ProposeTarget(target))

    fun voteTarget(yes: Boolean) = client?.send(ClientMessage.VoteTarget(yes))

    /** This phone took a screenshot while at a table: the others are told. */
    fun screenCaptured() {
        if (_state.value.screen == Screen.Table) client?.send(ClientMessage.ScreenCaptured)
    }

    /** A watcher plays a dropped player's chair; null hands it back. */
    fun standIn(seat: Int?) = client?.send(ClientMessage.StandIn(seat))

    fun sendEmote(emote: Emote) = client?.send(ClientMessage.SendEmote(emote))

    fun raiseAlert() = client?.send(ClientMessage.RaiseAlert)

    fun voteAlert(yes: Boolean) = client?.send(ClientMessage.VoteAlert(yes))

    // -- talking -----------------------------------------------------------------

    /** The screen has made sure of the microphone permission before switching it on. */
    fun setMic(on: Boolean) {
        if (on && _state.value.offline) return
        voice.setMic(on)
        if (on && !voice.micOn.value) {
            _state.update { it.copy(notice = "ما قدرت أشغّل المايك") }
        }
    }

    fun micRefused() = _state.update {
        it.copy(notice = "حتى تحچي ويا أصحابك لازم تسمح للتطبيق يستعمل المايك")
    }

    fun setHearing(on: Boolean) = voice.setHearing(on)

    /** The app has gone into the background: close the mic, nobody should be overheard. */
    fun pauseVoice() = voice.setMic(false)

    fun showRules() = _state.update { it.copy(screen = Screen.Rules) }

    // -- people and invitations --------------------------------------------------

    /**
     * A quiet connection to the internet server held while the app is open, on any screen:
     * it is how friends see this player online and how their invitations arrive. It also
     * wakes a sleeping server before anybody asks it for a room.
     */
    private var presence: GameClient? = null
    private var presencePump: Job? = null
    private var onlinePoll: Job? = null

    init {
        _state.update { it.copy(friends = loadFriends(), blocked = loadBlocked(), reminders = prefs.getBoolean(KEY_REMINDERS, true), notify = loadNotify()) }
        // The felt and bones this phone picked.
        runCatching { com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.valueOf(prefs.getString(KEY_FELT, null) ?: "GREEN") }
        runCatching { com.teera.app.ui.theme.Looks.bones = com.teera.app.ui.theme.BoneStyle.valueOf(prefs.getString(KEY_BONES, null) ?: "IVORY") }
        // The look for the whole game, the ones opened, the season so far, and the faces' sound.
        runCatching {
            val opened = prefs.getString(KEY_SKINS, null).orEmpty().split(",").filter { it.isNotBlank() }
                .mapNotNull { name -> runCatching { com.teera.app.ui.theme.Skin.valueOf(name) }.getOrNull() }
            com.teera.app.ui.theme.Looks.opened = opened.toSet() + com.teera.app.ui.theme.Skin.CLASSIC
            val skin = com.teera.app.ui.theme.Skin.valueOf(prefs.getString(KEY_SKIN, null) ?: "CLASSIC")
            if (skin in com.teera.app.ui.theme.Looks.opened) com.teera.app.ui.theme.Looks.skin = skin
        }
        runCatching {
            prefs.getString(KEY_SEASON, null)?.split(",")?.let { (p, w, n) ->
                _state.update { it.copy(season = SeasonProgress(p.toInt(), w.toInt(), n.toBoolean())) }
            }
        }
        _state.update { it.copy(emojiSounds = prefs.getBoolean(KEY_EMOJI_SOUNDS, true)) }
        // The game's own ads and calls, for every screen (ui/HouseAdView.kt).
        com.teera.app.ui.HouseAdsNow.tap = ::tap
        com.teera.app.ui.ProfileNow.ask = ::askProfile
        com.teera.app.ui.NameDesk.ask = ::checkName
        com.teera.app.ui.NameDesk.choose = ::chooseName
        com.teera.app.ui.NameDesk.keep = { com.teera.app.ui.NameDesk.taken?.let { chooseName(it.now) } }
        com.teera.app.ui.NameDesk.online = _state.value.hasInternetServer && !testMode()
        com.teera.app.ui.QuickPlayNow.onAd = ::matchWithAd
        com.teera.app.ui.QuickPlayNow.onEarn = ::earnWithAd
        com.teera.app.ui.QuickPlayNow.onPay = ::matchWithDinars
        com.teera.app.ui.QuickPlayNow.onTicket = { buyDayTicket(thenMatch = true) }
        // The store (ShopPage.kt): what this phone last heard it owns, and what it may do there.
        loadShelf()
        com.teera.app.ui.Shelf.buy = ::buyItem
        com.teera.app.ui.Shelf.earn = ::earnWithAd
        com.teera.app.ui.Shelf.hear = { emote -> _reactions.tryEmit(react(emote)) }
        com.teera.app.ui.Shelf.useFelt = ::chooseFelt
        com.teera.app.ui.Shelf.useBones = ::chooseBones
        com.teera.app.ui.Shelf.useAvatar = ::choosePreset
        com.teera.app.ui.Shelf.ticket = { buyDayTicket(thenMatch = false) }
        com.teera.app.ui.Shelf.gift = { item, friend -> toPresence(ClientMessage.GiftItem(friend, item.id)) }
        com.teera.app.ui.Shelf.useTheme = { name -> com.teera.app.ui.theme.Skin.entries.firstOrNull { it.name == name }?.let(::chooseSkin) }
        com.teera.app.ui.ProfileNow.like = { id -> toPresence(ClientMessage.Like(id)) }
        com.teera.app.ui.ProfileNow.gift = { id, dinars -> toPresence(ClientMessage.Gift(id, dinars)) }
        com.teera.app.ui.ProfileNow.wear = { frame -> toPresence(ClientMessage.SetFrame(frame)) }
        com.teera.app.ui.ProfileNow.buy = { frame -> toPresence(ClientMessage.BuyFrame(frame)) }
        com.teera.app.ui.InsightNow.ask = { toPresence(ClientMessage.AskInsight) }
        com.teera.app.ui.InsightNow.buy = { toPresence(ClientMessage.Unlock(com.teera.core.INSIGHT_ITEM)) }
        com.teera.app.ui.HouseAdsNow.onCall = ::callTapped
        com.teera.app.ui.HouseAdsNow.onCallClosed = ::callClosed
        com.teera.app.ui.HouseAdsNow.onCallGroup = ::callGroupTapped
        com.teera.app.ui.HouseAdsNow.afterMatch = ::afterMatchAd
        com.teera.app.ui.HouseAdsNow.reward = ::rewardHouseAd
        com.teera.app.ui.DoubleWinNow.onDouble = ::doubleWin
        com.teera.app.ui.DoubleWinNow.onPlayed = ::doubleWinDone
        com.teera.app.ui.HouseAdsNow.onHomeClosed = { homeClosed = true; com.teera.app.ui.HouseAdsNow.home = null }
        com.teera.app.ui.UpdateTourNow.onDone = ::tourDone
        // «جديد» on «شنو الجديد» (item 7 idea 3): for somebody who knew the game before, until
        // they open this version's list once. Somebody new learnt it as it is: no dot.
        com.teera.app.ui.NewsDot.on = !testMode() && prefs.getBoolean(KEY_TUTORIAL_SEEN, false) &&
            prefs.getString(KEY_NEWS_SEEN, null) != AppInfo.VERSION_NAME
        com.teera.app.ui.NewsDot.onSeen = {
            if (com.teera.app.ui.NewsDot.on) prefs.edit().putString(KEY_NEWS_SEEN, AppInfo.VERSION_NAME).apply()
            com.teera.app.ui.NewsDot.on = false
        }
        // No word from the server in a while (no internet, or it is asleep): the tour this build
        // carries, so somebody who updated still hears what is new.
        scope.launch {
            delay(TOUR_FALLBACK_MS)
            if (!tourHeard) considerTour(com.teera.core.UpdateTour())
        }
        // Somebody new starts with the lesson (never in a test, which drives the menu itself).
        // Asked to sign in first: a player coming back on a new phone gets their own back
        // before any lesson; the lesson follows for somebody new.
        if (!prefs.getBoolean(KEY_TUTORIAL_SEEN, false) && !testMode() && !_state.value.askToLink) {
            _state.update { it.copy(screen = Screen.Tutorial) }
        }
    }

    fun setForeground(foreground: Boolean) {
        if (foreground) startPresence() else stopPresence()
        // At a table: say whether the app is in sight, so the server can call this phone
        // back with a notification when the table is waiting on it.
        if (_state.value.room != null && onInternet) client?.send(ClientMessage.Away(!foreground))
    }

    private fun startPresence() {
        if (presence != null || !_state.value.hasInternetServer) return
        if (testMode()) return
        val link = WebSocketGameClient(
            url = _state.value.serverUrl,
            scope = scope,
            playerId = playerId,
            playerName = _state.value.playerName,
            wakeFirst = true,
            // The photo goes with it (point 9): the server keeps it with the account, for any
            // phone the player signs in on, and sends it back to a phone that lost it.
            avatar = _state.value.avatar,
            photo = if (_state.value.avatar == "photo") myPhotoBase64 else null,
            key = deviceKey,
            onNewId = { fresh -> scope.launch { adoptId(fresh) } },
        )
        presence = link
        presencePump = scope.launch {
            launch {
                // A line that never got through (the phone woke with no internet, or the server slept
                // through the wake) stops trying for good. Let it go, so the next thing that needs the
                // server - «سجلّي», the friends, the day's missions - opens a fresh one instead of
                // queueing on a dead line until the app is closed (item 20: «سجلّي» showed only sometimes).
                link.link.collect { state ->
                    if (state == Link.UNREACHABLE && presence === link) {
                        stopPresence()
                        _state.update { if (it.recordLoading) it.copy(recordLoading = false) else it }
                        // And try again in a while by itself, asking for the record again if it is on screen.
                        scope.launch {
                            delay(PRESENCE_RETRY_MS)
                            if (presence == null && _state.value.hasInternetServer) {
                                startPresence()
                                if (_state.value.screen == Screen.Profile) askForRecord()
                            }
                        }
                    }
                }
            }
            link.incoming.collect(::onPresence)
        }
        // Where to reach this phone with the app closed, for invitations and "your turn".
        pushToken { token -> presence?.send(ClientMessage.PushToken(token)) }
        // The server keeps this player's choice about reminders; say it on every connection.
        link.send(ClientMessage.Reminders(_state.value.reminders))
        link.send(ClientMessage.SetNotify(_state.value.notify))
        // Back from the browser with the connection made afresh: wait on the sign-in again.
        browserKey?.let { link.send(ClientMessage.SignInWith("browser", it)) }
        if (_state.value.offline && client != null) link.send(ClientMessage.PlayingSolo(true, keeps = true))
        // Games against the bots played while there was no internet (or not yet heard of).
        soloQueue().takeIf { it.isNotEmpty() }?.let { link.send(ClientMessage.SoloGames(it)) }
        onlinePoll = scope.launch {
            var polls = 0
            while (true) {
                askWhoIsOnline()
                presence?.send(ClientMessage.ListLiveGames)
                // The week's cup changes slowly: about once a minute is enough for its card.
                if (polls++ % 4 == 0 && _state.value.config.features.weeklyCup) presence?.send(ClientMessage.AskCup)
                delay(ONLINE_POLL_MS)
            }
        }
    }

    private fun stopPresence() {
        onlinePoll?.cancel()
        presencePump?.cancel()
        presence?.close()
        presence = null
    }

    private fun askWhoIsOnline() {
        val ids = _state.value.friends.map { it.id }
        if (ids.isNotEmpty()) presence?.send(ClientMessage.WhoIsOnline(ids))
    }

    private fun onPresence(message: ServerMessage) {
        if (onMoney(message) || onNames(message)) return
        when (message) {
            is ServerMessage.Daily -> onDaily(message)
            is ServerMessage.SoloSaved -> {
                val kept = message.startedAt.toSet()
                saveSoloQueue(soloQueue().filter { it.startedAt !in kept })
            }
            is ServerMessage.AccountAnswer -> onAccount(message)
            is ServerMessage.SignInKeys -> _state.update { it.copy(signInKeys = message) }
            is ServerMessage.Online -> {
                _state.update { it.copy(online = message.playerIds.toSet()) }
                feedFriends()
            }
            is ServerMessage.PlayerFound -> {
                val id = message.playerId
                if (id == null || id == playerId) {
                    _state.update { it.copy(notice = if (id == playerId) "هذا رمزك إنت" else "ماكو أحد فاتح التطبيق بهذا الرمز") }
                } else {
                    remember(Friend(id, message.name, message.avatar))
                    _state.update { it.copy(notice = "انضاف ${message.name} لجماعتك", online = it.online + id) }
                }
            }
            is ServerMessage.Invited -> _state.update {
                // The same invitation can arrive on both connections; show it once. Nothing
                // from somebody blocked.
                if (it.invite == message || it.room?.code == message.code || message.fromId in it.blocked) it
                else it.copy(invite = message)
            }
            is ServerMessage.UpdateAvailable -> offerUpdate(message)
            is ServerMessage.LiveGames -> _state.update { it.copy(liveGames = message.games, liveHidden = message.hidden) }
            is ServerMessage.LeaderboardIs -> _state.update {
                it.copy(leaderboard = message.board ?: it.leaderboard, leaderboardLoading = false, recordKept = message.board != null)
            }
            is ServerMessage.TournamentIs -> {
                val t = message.tournament
                if (t == null) {
                    if (_state.value.tournamentId == message.id) _state.update { it.copy(notice = "ما لگيت بطولة بهالكود") }
                } else {
                    rememberTournament(t.id)
                    _state.update { it.copy(tournaments = it.tournaments + (t.id to t)) }
                    // Just made here: open it.
                    if (creatingTournament) {
                        creatingTournament = false
                        _state.update { it.copy(screen = Screen.Tournament, tournamentId = t.id) }
                    }
                }
            }
            is ServerMessage.MatchIs -> _state.update {
                if (it.screen != Screen.Match) it
                else it.copy(match = message.detail, matchLoading = false, notice = if (message.detail == null) "ما لگيت هالمباراة" else it.notice)
            }
            is ServerMessage.Record -> _state.update {
                it.copy(record = message.record ?: it.record, recordLoading = false, recordKept = message.record != null)
            }
            is ServerMessage.FeedbackReceived -> _state.update {
                it.copy(notice = if (message.ok) "وصل، شكراً! راح نقراه" else "ما وصل. جرّب بعد شوية")
            }
            is ServerMessage.Announcement -> _state.update { it.copy(announcement = message.text) }
            // A short word from the server off the table, such as the answer to «جرّب إشعار».
            is ServerMessage.TableNote -> _state.update { it.copy(notice = message.text) }
            // This player's own photo, kept with the account on the server (point 9).
            is ServerMessage.Avatar -> if (message.playerId == playerId) scope.launch(Dispatchers.Default) {
                decodePhoto(message.photo)?.let { picture -> _state.update { it.copy(photos = it.photos + (playerId to picture)) } }
                keepOwnPhoto(message)
            }
            is ServerMessage.AccountDeleted -> accountDeleted(message.ok)
            is ServerMessage.JoinAnswer -> {
                _state.update { it.copy(askedRooms = emptySet()) }
                val code = message.code
                if (message.yes && code != null) {
                    _state.update { it.copy(notice = "${message.by} قبلك، تفضّل") }
                    watchLive(code)
                } else {
                    _state.update {
                        it.copy(notice = if (message.roomName.isEmpty()) "الطاولة ما بقت" else "ما قبلوا هسه. جرّب طاولة ثانية")
                    }
                }
            }
            is ServerMessage.InviteSent -> if (!message.delivered) {
                val name = _state.value.friends.firstOrNull { it.id == message.playerId }?.name ?: "صاحبك"
                _state.update {
                    it.copy(
                        notice = if (message.pushed) "$name مو فاتح التطبيق، وصلته العزيمة إشعار بتليفونه"
                        else "$name مو فاتح التطبيق هسه، دزله اللنك",
                    )
                }
            } else {
                _state.update { it.copy(notice = "انرسلت العزيمة") }
            }
            else -> Unit
        }
    }

    /** The widget's friends (item 28): who is online now, and everyone for the friend's widget. */
    private fun feedFriends() {
        val s = _state.value
        val now = nowMillis()
        val on = s.friends.filter { it.id in s.online }.map { com.teera.core.WidgetPal(it.id, it.name, it.avatar, seenAt = now) }
        widgetFeed { w ->
            val seen = w.pals.associateBy { it.id }
            w.copy(
                pals = s.friends.map { f -> com.teera.core.WidgetPal(f.id, f.name, f.avatar, seen[f.id]?.streak ?: 0, if (f.id in s.online) now else seen[f.id]?.seenAt ?: 0L, seen[f.id]?.playedDay ?: -1) },
                online = if (on.isNotEmpty()) on else w.online,
                onlineAt = if (on.isNotEmpty()) now else w.onlineAt,
            )
        }
    }

    /**
     * The first-open ask to put the widget on the home screen (Ali, 20 Dec), after the name,
     * the tour and the day's page; again after the admin page's days if they said later.
     */
    private fun considerWidgetAsk(config: com.teera.core.AppConfig) {
        val r = config.widget
        val phone = widgetPlatform ?: return
        if (!config.features.widget || !r.ask || com.teera.app.testMode() || widgetsOnScreen() > 0) return
        if (com.teera.app.ui.WidgetAskNow.ask != null) return
        val asked = prefs.getString(KEY_WIDGET_ASKED, null)?.toLongOrNull()
        if (asked != null && (r.askAgainDays == 0 || nowMillis() - asked < r.askAgainDays * 86_400_000L)) return
        com.teera.app.ui.WidgetAskNow.ask = com.teera.app.ui.WidgetAsk(reward = r.reward, look = r.look, iphone = phone == "ios")
        com.teera.app.ui.WidgetAskNow.onLater = {
            prefs.edit().putString(KEY_WIDGET_ASKED, nowMillis().toString()).apply()
            com.teera.app.ui.WidgetAskNow.ask = null
            tap("widgetask", "close")
        }
        com.teera.app.ui.WidgetAskNow.onAdd = {
            prefs.edit().putString(KEY_WIDGET_ASKED, nowMillis().toString()).apply()
            tap("widgetask", "click")
            val ask = com.teera.app.ui.WidgetAskNow.ask
            // Android asks the launcher; where it cannot (and on the iPhone) the steps stay up to follow.
            if (askToPinWidget()) com.teera.app.ui.WidgetAskNow.ask = null
            else if (ask != null && !ask.showSteps) com.teera.app.ui.WidgetAskNow.ask = ask.copy(showSteps = true)
            else com.teera.app.ui.WidgetAskNow.ask = null
        }
        tap("widgetask", "seen")
    }

    /** A widget was put on the home screen (item 28): the server gives its dinars once. */
    fun widgetAdded(platform: String) {
        if (presence == null) startPresence()
        presence?.send(ClientMessage.WidgetAdded(platform))
        appEvent("widget_added")
    }

    fun showFriends() {
        askWhoIsOnline()
        _state.update { it.copy(screen = Screen.Friends) }
    }

    fun closeFriends() = _state.update { if (it.screen == Screen.Friends) it.copy(screen = Screen.Menu) else it }

    fun addFriend(code: String) {
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() }
        if (clean.length != 6) return
        if (presence == null) startPresence()
        presence?.send(ClientMessage.FindPlayer(clean))
    }

    fun forget(friend: Friend) {
        val next = _state.value.friends.filterNot { it.id == friend.id }
        saveFriends(next)
        _state.update { it.copy(friends = next) }
    }

    /** A problem ("problem") or a suggestion ("idea") for the developer. */
    fun sendFeedback(kind: String, text: String, image: Picture? = null) {
        if (!_state.value.hasInternetServer) {
            _state.update { it.copy(notice = "يحتاج نت حتى يوصل") }
            return
        }
        if (presence == null) startPresence()
        val room = _state.value.room?.code
        scope.launch {
            // A picture goes small: a JPEG no wider than 720, so it travels in one message.
            val picture = image?.let { withContext(Dispatchers.Default) { Pictures.jpegBase64(it, 720, 1280, 70) } }
            (presence ?: client)?.send(ClientMessage.Feedback(kind, text.trim(), roomCode = room, image = picture))
        }
    }

    fun dismissAnnouncement() = _state.update { it.copy(announcement = null) }

    /** Asks to come into a room from the list that is not open to all. */
    fun askToJoin(game: com.teera.core.LiveGame) {
        if (presence == null) startPresence()
        presence?.send(ClientMessage.AskToJoin(game.ref))
        _state.update { it.copy(askedRooms = it.askedRooms + game.ref, notice = "انرسل طلبك لـ${game.name}. ننتظر جوابهم") }
    }

    /** Somebody here answers a request to come in. */
    fun answerJoin(playerId: String, yes: Boolean) {
        client?.send(ClientMessage.AnswerJoin(playerId, yes))
        _state.update { it.copy(joinAsks = it.joinAsks.filter { a -> a.playerId != playerId }) }
    }

    /** The host names the room. */
    fun renameRoom(name: String) = client?.send(ClientMessage.RenameRoom(name))

    fun invite(friend: Friend) {
        val code = _state.value.room?.code ?: return
        if (presence == null) startPresence()
        presence?.send(ClientMessage.Invite(friend.id, code))
    }

    fun acceptInvite() {
        val invite = _state.value.invite ?: return
        _state.update { it.copy(invite = null) }
        openLink(invite.code)
    }

    fun dismissInvite() = _state.update { it.copy(invite = null) }

    /** Everyone at an internet table becomes somebody this player knows. */
    private fun metAt(seats: List<com.teera.core.Seat>) {
        seats.filter { !it.isBot && it.playerId.isNotEmpty() && it.playerId != playerId }
            .forEach { remember(Friend(it.playerId, it.name, it.avatar)) }
    }

    private fun remember(friend: Friend) {
        val current = _state.value.friends
        val known = current.firstOrNull { it.id == friend.id }
        if (known == friend) return
        val next = listOf(friend) + current.filterNot { it.id == friend.id }
        saveFriends(next.take(MAX_FRIENDS))
        _state.update { it.copy(friends = next.take(MAX_FRIENDS)) }
    }

    // -- blocking -------------------------------------------------------------------

    /** Blocks [playerId]: no invitations from them, and at a table their voice and writing are hidden. */
    fun block(playerId: String, name: String) {
        if (playerId.isBlank() || playerId == this.playerId) return
        _state.update { it.copy(blocked = it.blocked + (playerId to name), notice = "حظرت $name") }
        saveBlocked()
        muteBlocked()
    }

    fun unblock(playerId: String) {
        _state.update { it.copy(blocked = it.blocked - playerId) }
        saveBlocked()
        muteBlocked()
    }

    private fun loadBlocked(): Map<String, String> =
        prefs.getString(KEY_BLOCKED, null).orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()

    private fun saveBlocked() {
        val text = _state.value.blocked.entries.joinToString("\n") { (id, name) -> id + "\t" + name.replace('\t', ' ').replace('\n', ' ') }
        prefs.edit().putString(KEY_BLOCKED, text).apply()
    }

    /** Who sits at [seat] (a chair, or a watcher's seat from 4 up), as far as this phone knows. */
    private fun idAtSeat(state: UiState, seat: Int): String? =
        state.view?.seats?.firstOrNull { it.seat == seat }?.playerId
            ?: state.view?.spectators?.firstOrNull { it.seat == seat }?.playerId
            ?: state.room?.seats?.firstOrNull { it.seat == seat }?.playerId
            ?: state.room?.spectators?.firstOrNull { it.seat == seat }?.playerId

    /** Keeps blocked people's voices quiet, wherever they sit now. */
    private fun muteBlocked() {
        val state = _state.value
        val seats = (state.view?.seats.orEmpty() + state.view?.spectators.orEmpty() + state.room?.seats.orEmpty() + state.room?.spectators.orEmpty())
            .filter { it.playerId in state.blocked || it.playerId in state.muted }.map { it.seat }.toSet()
        voice.mutedSeats = seats
    }

    /** Mutes [playerId] at the table for now: their voice, writing and faces, until the app closes. */
    fun mute(playerId: String, on: Boolean) {
        if (playerId.isBlank() || playerId == this.playerId) return
        _state.update { it.copy(muted = if (on) it.muted + playerId else it.muted - playerId) }
        muteBlocked()
    }

    // -- reporting a player, and deleting one's own account ------------------------------

    /** Tells the developer how [playerId] behaves ([com.teera.core.REPORT_REASONS]); blocking them too when asked. */
    fun report(playerId: String, name: String, reason: String, text: String, alsoBlock: Boolean) {
        if (playerId.isBlank() || playerId == this.playerId) return
        if (!_state.value.hasInternetServer) {
            _state.update { it.copy(notice = "يحتاج نت حتى يوصل") }
            return
        }
        if (presence == null) startPresence()
        (presence ?: client)?.send(ClientMessage.ReportPlayer(playerId, name, reason, text.trim(), _state.value.room?.code))
        if (alsoBlock) block(playerId, name)
    }

    /**
     * Deletes this player on the server for good, then starts this device afresh as
     * somebody new: no account, record, people or settings of the old one stay.
     */
    fun deleteAccount() {
        if (!_state.value.hasInternetServer) {
            _state.update { it.copy(notice = "يحتاج نت حتى ينحذف الحساب") }
            return
        }
        if (presence == null) startPresence()
        val line = presence ?: run {
            _state.update { it.copy(notice = "ما گدرنا نوصل للسيرفر. جرّب بعد شوية") }
            return
        }
        leave()
        _state.update { it.copy(deleting = true) }
        line.send(ClientMessage.DeleteAccount)
    }

    private fun accountDeleted(ok: Boolean) {
        if (!ok) {
            _state.update { it.copy(deleting = false, notice = "ما انحذف الحساب. جرّب بعد شوية") }
            return
        }
        stopPresence()
        val fresh = randomId()
        playerId = fresh
        prefs.edit().apply {
            listOf(
                KEY_ACCOUNT, KEY_NAME, KEY_LAST_ROOM, KEY_AVATAR, KEY_FRIENDS, KEY_SOLO_QUEUE, KEY_SOLO_OPEN,
                KEY_BLOCKED, KEY_TOURNAMENTS, KEY_LINK_ASKED,
            ).forEach(::remove)
            putString(KEY_ID, fresh)
        }.apply()
        _state.update {
            it.copy(
                myId = fresh,
                accountEmail = null,
                playerName = "Player",
                avatar = "p:${kotlin.random.Random.nextInt(8)}",
                friends = emptyList(),
                blocked = emptyMap(),
                muted = emptySet(),
                record = null,
                lastRoom = null,
                deleting = false,
                screen = Screen.Menu,
                notice = "انحذف حسابك وكل شي محفوظ عنه",
            )
        }
        startPresence()
    }

    // -- the host's say over the room -------------------------------------------------

    fun kick(playerId: String) = client?.send(ClientMessage.Kick(playerId))
    fun letBack(playerId: String) = client?.send(ClientMessage.LetBack(playerId))

    /** After the match: the whole table goes back to the room's lobby for another. */
    fun backToLobby() = client?.send(ClientMessage.BackToLobby)

    /** The host puts a watcher in a chair, and its player (or bot, "bot-N") out to watch. */
    fun swap(seated: String, watcher: String) = client?.send(ClientMessage.Swap(seated, watcher))

    fun setLocked(locked: Boolean) = client?.send(ClientMessage.SetLocked(locked))

    private fun loadFriends(): List<Friend> =
        prefs.getString(KEY_FRIENDS, null).orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size == 3) Friend(parts[0], parts[1], parts[2]) else null
        }

    private fun saveFriends(friends: List<Friend>) {
        val text = friends.joinToString("\n") { listOf(it.id, it.name.replace('\t', ' ').replace('\n', ' '), it.avatar).joinToString("\t") }
        prefs.edit().putString(KEY_FRIENDS, text).apply()
    }

    // -- profile ---------------------------------------------------------------


    /** This player's photo as it goes over the wire, read once. */
    private var myPhotoBase64: String? = null

    /**
     * The server sent this player's own photo back (point 9): a phone signed in to the account
     * without the photo (a new phone, a reinstall) keeps it from now on.
     */
    private fun keepOwnPhoto(message: ServerMessage.Avatar) {
        if (message.playerId != playerId || myPhotoBase64 != null || message.photo.isBlank()) return
        val bytes = runCatching { @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class) kotlin.io.encoding.Base64.decode(message.photo) }.getOrNull() ?: return
        scope.launch(ioDispatcher) { writeData(PHOTO_FILE, bytes) }
        myPhotoBase64 = message.photo
        prefs.edit().putString(KEY_AVATAR, "photo").apply()
        _state.update { it.copy(avatar = "photo") }
    }

    init {
        // The table shows who has their microphone on: tell it whenever ours changes.
        scope.launch {
            voice.micOn.collect { on -> if (_state.value.room != null) client?.send(ClientMessage.MicState(on)) }
        }
        // Everybody starts with one of the drawn pictures, kept from then on.
        if (prefs.getString(KEY_AVATAR, null) == null) prefs.edit().putString(KEY_AVATAR, _state.value.avatar).apply()
        // A photo chosen on an earlier run.
        scope.launch(ioDispatcher) {
            val bytes = readData(PHOTO_FILE)?.takeIf { it.isNotEmpty() } ?: return@launch
            myPhotoBase64 = base64(bytes)
            decodePhoto(myPhotoBase64!!)?.let { picture ->
                _state.update { it.copy(photos = it.photos + (playerId to picture)) }
            }
        }
    }

    fun showProfile() {
        _state.update { it.copy(screen = Screen.Profile) }
        askForRecord()
    }

    /** Asks the server's books for this player's record; the answer lands in [UiState.record]. */
    private fun askForRecord() {
        if (!_state.value.hasInternetServer || testMode()) return
        if (presence == null) startPresence()
        val link = presence ?: return
        _state.update { it.copy(recordLoading = true) }
        link.send(ClientMessage.MyRecord)
        // A sleeping server can take a while; stop the spinner rather than spin forever.
        scope.launch {
            delay(RECORD_WAIT_MS)
            _state.update { if (it.recordLoading) it.copy(recordLoading = false) else it }
        }
    }

    fun closeProfile() = _state.update { if (it.screen == Screen.Profile) it.copy(screen = Screen.Menu) else it }

    fun choosePreset(index: Int) {
        val ref = "p:$index"
        prefs.edit().putString(KEY_AVATAR, ref).apply()
        _state.update { it.copy(avatar = ref) }
    }

    /**
     * Takes a photo from the gallery: squared off from the middle, shrunk to 160 pixels
     * and saved as a small JPEG, which is all a seat at the table needs.
     */
    fun choosePhoto(source: PhotoSource) {
        scope.launch(ioDispatcher) {
            val bytes = Pictures.squareJpeg(platformApp, source, PHOTO_SIZE, 78)
            val picture = bytes?.let(Pictures::decode)
            if (bytes == null || picture == null) {
                _state.update { it.copy(notice = "ما قدرت أفتح الصورة") }
                return@launch
            }
            writeData(PHOTO_FILE, bytes)
            myPhotoBase64 = base64(bytes)
            prefs.edit().putString(KEY_AVATAR, "photo").apply()
            _state.update { it.copy(avatar = "photo", photos = it.photos + (playerId to picture)) }
        }
    }

    fun closeRules() = _state.update { if (it.screen == Screen.Rules) it.copy(screen = Screen.Menu) else it }

    fun leave() {
        // Walking out of a match keeps the chair on the server; keep the way back to it too.
        val keepSeat = _state.value.view?.let { !it.spectating && it.phase != com.teera.core.Phase.MATCH_OVER } == true
        if (_state.value.offline) {
            finishSolo("left")
            presence?.send(ClientMessage.PlayingSolo(false))
        }
        voice.stopAll()
        listening?.cancel()
        client?.send(ClientMessage.LeaveRoom)
        client?.close()
        client = null
        pump?.cancel()
        linkWatch?.cancel()
        if (onInternet && !keepSeat) rememberRoom(null)
        onInternet = false
        lastView = null
        stopHosting()
        _state.update {
            it.copy(
                screen = Screen.Menu, room = null, view = null, chat = emptyList(),
                offline = false, connecting = false, link = Link.UP,
            )
        }
    }

    fun back() {
        when (_state.value.screen) {
            Screen.Lobby, Screen.Table -> leave()
            Screen.Rules -> closeRules()
            Screen.Profile -> closeProfile()
            Screen.Friends -> closeFriends()
            Screen.Live -> closeLive()
            Screen.Ranking -> closeRanking()
            Screen.Tutorial -> closeTutorial()
            Screen.Tournament -> closeTournament()
            Screen.Match -> closeMatch()
            Screen.Menu -> Unit
        }
    }

    override fun onCleared() {
        stopPresence()
        voice.stopAll()
        client?.close()
        beacon.close()
        lanHost.stop()
        super.onCleared()
    }

    private companion object {
        const val EMOTE_SHOWN_MS = 2_600L
        /** How long the table waits on one player before somebody yawns. */
        const val YAWN_AFTER_MS = 15_000L
        const val KEY_ID = "playerId"
        const val KEY_DEVICE_KEY = "deviceKey"
        const val KEY_WIDGET_ASKED = "widgetAskedAt"
        const val KEY_ACCOUNT = "accountEmail"
        const val KEY_LINK_ASKED = "linkAsked"
        const val KEY_NAME = "playerName"
        const val KEY_SERVER = "serverUrl"
        const val KEY_LAST_ROOM = "lastRoom"
        const val KEY_AVATAR = "avatar"
        const val KEY_TABLE_VIEW = "tableView"
        const val KEY_FRIENDS = "friends"
        const val KEY_SOLO_QUEUE = "soloQueue"
        const val KEY_SOLO_OPEN = "soloOpen"
        /** Matches against the bots kept on the phone at most, and the shortest that counts. */
        const val SOLO_KEEP = 300
        const val SOLO_SHORTEST_MS = 20_000L
        private val SOLO_LIST = kotlinx.serialization.builtins.ListSerializer(com.teera.core.SoloGame.serializer())
        const val MAX_FRIENDS = 60
        const val ONLINE_POLL_MS = 15_000L
        /** How long a chosen name waits on the server before the phone keeps it anyway. */
        const val NAME_WAIT_MS = 8_000L
        const val RECORD_WAIT_MS = 75_000L
        /** How long after a line to the server gave up before another is tried. */
        const val PRESENCE_RETRY_MS = 45_000L
        const val LIVE_POLL_MS = 8_000L
        const val KEY_TUTORIAL_SEEN = "tutorialSeen"
        /** The id of the last update tour this phone showed (UpdateTour.id). */
        const val KEY_TOUR_SEEN = "tourSeen"
        const val KEY_LANGUAGE = "language"
        const val KEY_NEWS_SEEN = "newsSeen"
        /** How long to wait for the server's tour before showing the one the build carries. */
        const val TOUR_FALLBACK_MS = 12_000L
        const val KEY_BLOCKED = "blocked"
        const val KEY_REMINDERS = "reminders"
        const val KEY_NOTIFY = "notifyPrefs"
        const val KEY_TOURNAMENTS = "tournaments"
        const val KEY_FELT = "feltStyle"
        const val KEY_BONES = "boneStyle"
        const val KEY_SKIN = "skin"
        const val KEY_SKINS = "skinsOpened"
        const val KEY_OPENED = "storeOpened"
        const val KEY_STORE_RULES = "storeRules"
        const val KEY_SEASON = "winterSeason"
        const val KEY_CUP_HISTORY = "cupHistory"
        const val KEY_CUP_SEEN = "cupSeen"
        /** The newest cup for the widget (item 28): "kind|metal|title|epoch ms". */
        const val KEY_CUP_LAST = "cupLast"
        const val KEY_CUP_TRAINING = "cupTrainingWins"
        const val KEY_CUP_FIRST_WIN = "cupFirstWin"
        const val KEY_CUP_FIRST_TEERA = "cupFirstTeera"
        const val KEY_CUP_RUN = "cupRun"
        const val KEY_CUP_BEST = "cupBest"
        const val KEY_EMOJI_SOUNDS = "emojiSounds"
        const val KEY_MATCHES_DONE = "matchesDone"
        const val KEY_REVIEW_ASKED = "reviewAskedAt"
        const val KEY_UPDATE_LATER = "updateLater"
        const val KEY_AD_MEMORY = "adMemory"
        const val KEY_TESTER_CLOSED = "testerClosedAt"
        const val KEY_TESTER_JOINED = "testerJoined"
        const val KEY_TESTER_GROUP = "testerGroup"
        const val KEY_STORE_CLOSED = "storeClosedAt"
        const val PHOTO_SIZE = 160
        const val PHOTO_FILE = "avatar.jpg"
    }
}

/** wss://host/ws and a code → https://host/j/CODE; null for a table on the Wi-Fi. */
fun roomLink(serverUrl: String, code: String): String? {
    if (!serverUrl.startsWith("wss://")) return null
    val host = serverUrl.removePrefix("wss://").substringBefore('/')
    return "https://$host/j/$code"
}

/** The room code in a link the app was opened with: https://host/j/CODE or teera://join/CODE. */
fun codeFromLink(link: String?): String? {
    val uri = link ?: return null
    val code = when {
        uri.startsWith("teera://join/") -> uri.removePrefix("teera://join/")
        "/j/" in uri -> uri.substringAfter("/j/")
        else -> return null
    }.substringBefore('?').substringBefore('/').uppercase().filter { it.isLetterOrDigit() }
    return code.takeIf { it.length == 4 }
}

/** A base64 JPEG from the wire, or null if it is not one. */
private fun decodePhoto(base64: String): androidx.compose.ui.graphics.ImageBitmap? =
    unbase64(base64)?.let(Pictures::decode)

/** The server writes its refusals in English for the logs; the table reads them in Arabic. */
private fun ServerMessage.Failure.explain(): String = when (code) {
    ErrorCode.ROOM_NOT_FOUND -> "ماكو غرفة بهذا الكود. يمكن خلصت أو انسدت"
    ErrorCode.ROOM_FULL -> "الغرفة مليانة"
    ErrorCode.ROOM_ALREADY_STARTED -> "اللعب بدأ بهذي الغرفة"
    ErrorCode.NOT_HOST -> "بس صاحب الغرفة يقدر يسويها"
    ErrorCode.SEAT_TAKEN -> "هذا الكرسي محجوز"
    ErrorCode.NOT_ENOUGH_PLAYERS -> "لازم أربعة، أو كمّلوا ببوتات"
    ErrorCode.VERSION_MISMATCH -> "نسختك قديمة، نزّل النسخة الجديدة من التطبيق"
    ErrorCode.UNSUPPORTED -> "هذا الشي يشتغل بعد ما يتحدّث السيرفر، جرّب بعد شوي"
    ErrorCode.INTERNAL -> message.takeIf(::isArabic) ?: "صار خلل بالسيرفر، جرّب بعد شوي"
    // The server's own words go to the table only when they are written for it, in Arabic;
    // its English is for the logs ("Could not read that message").
    else -> message.takeIf(::isArabic) ?: "صار خلل بالاتصال، جرّب مرة ثانية"
}

private fun isArabic(text: String): Boolean = text.any { it in '\u0600'..'\u06FF' }

private fun com.teera.core.Rejection.explain(): String = when (this) {
    com.teera.core.Rejection.NOT_YOUR_TURN -> "مو دورك"
    com.teera.core.Rejection.WRONG_PHASE -> "مو وقت هذي الحركة"
    com.teera.core.Rejection.TILE_NOT_IN_HAND -> "هذا البول مو بيدك"
    com.teera.core.Rejection.MUST_OPEN_WITH_A_DOUBLE -> "الگيم يُفتح بچفت"
    com.teera.core.Rejection.MUST_OPEN_WITH_THE_SIX -> "أول گيم يُفتح بالست ست"
    com.teera.core.Rejection.MUST_OPEN_A_FRESH_SIDE -> "لازم تسد جهة جديدة من الچفت"
    com.teera.core.Rejection.TILE_DOES_NOT_MATCH -> "البول ما يطابق الطرف"
    com.teera.core.Rejection.NO_ARM_GIVEN -> "اختر الجهة"
    com.teera.core.Rejection.MUST_PLAY_IF_ABLE -> "عندك بول تلعبه"
    com.teera.core.Rejection.CANNOT_PLAY_FOR_THEM -> "ما تقدر تلعب هذا البول"
    com.teera.core.Rejection.TOO_HEAVY_FOR_A_TEERA -> "بيدك أكثر من نقطة وحدة"
}
