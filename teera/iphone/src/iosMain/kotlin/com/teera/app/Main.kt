package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import com.teera.app.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.teera.app.net.Link
import com.teera.core.liveState
import kotlinx.coroutines.launch
import com.teera.app.sound.SoundEngine
import com.teera.app.ui.LobbyScreen
import com.teera.app.ui.MenuScreen
import com.teera.app.ui.RulesScreen
import com.teera.app.ui.SoundSettings
import com.teera.app.ui.TableScreen
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/** One app, one view model, for as long as the app is open. */
private val app by lazy { IosApp() }
internal val model by lazy { GameViewModel(app) }
private val sound by lazy { SoundEngine(app.prefs) }

/**
 * The whole game as one screen, for the Swift app to show full screen (TeeraApp.swift):
 * the same screens as the phone's and the computer's.
 */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController {
    LaunchedEffect(Unit) { model.setForeground(true) }
    TeeraTheme(dark = true) {
        TeeraApp(sound, model)
    }
}

/** The app went to the background (true) or came back (false): Swift tells us. */
@Suppress("unused")
fun appInBackground(background: Boolean) {
    model.setForeground(!background)
    // Item 22: the table on the lock screen and in the Dynamic Island while out of sight.
    if (background) IosLive.watch(model) else IosLive.stop()
    // Item 28: the widget's faces drawn again from now on, the hours having moved.
    if (background) IosWidgets.refresh()
    // Out of sight, the mic closes: nobody at the table should overhear the room.
    if (background) model.pauseVoice()
    if (background) sound.table(false) else if (model.state.value.screen == Screen.Table) sound.table(true)
}

/** Opened from a room's link (teera://join/CODE or https://.../j/CODE). */
@Suppress("unused")
fun openLink(link: String) {
    // Item 28: the widget, its buttons and the friend's widget (teera://widget/FACE, teera://people, teera://friend/ID).
    when {
        link.startsWith("teera://people") -> { model.tap("widget", "click"); model.playPeople(); return }
        link.startsWith("teera://friend") -> { model.tap("widget:friend", "click"); model.showFriends(); return }
        link.startsWith("teera://widget") -> { model.tap("widget:" + link.substringAfter("teera://widget/").take(12), "open"); return }
    }
    codeFromLink(link)?.let(model::openLink)
}

/**
 * Sign in with Apple, done by the Swift app with Apple's own sheet (AppleSignIn in
 * TeeraApp.swift): it hands itself over at start, Kotlin asks it to begin, and it answers
 * with Apple's identity token, which the server checks with Apple (SocialIdentities).
 */
interface AppleSignInStarter {
    fun start()
}

private var appleStarter: AppleSignInStarter? = null

@Suppress("unused")
fun useAppleSignIn(starter: AppleSignInStarter) {
    appleStarter = starter
}

/** The Swift app's notifications part (PushBridge in TeeraApp.swift), handed over at start. */
@Suppress("unused")
fun usePush(starter: PushStarter) = IosPush.use(starter)

/** Apple's device token for this iPhone, in hex, once Apple gave it. */
@Suppress("unused")
fun pushTokenArrived(token: String) = onMain { IosPush.arrived(token) }

/** A notification was tapped; [code] is the room it was about, if any. */
@Suppress("unused")
fun pushOpened(code: String) = onMain { if (code.isNotBlank()) model.openLink(code) }

@Suppress("unused")
fun appleSignedIn(token: String) = onMain { model.signInWith("apple", token) }

@Suppress("unused")
fun appleSignInStopped() = onMain { model.socialSignInStopped(null) }

/**
 * Google's ads and Apple's rating window, done by the Swift app (Ads.swift): it hands itself
 * over at start. Swift asks the tracking question (App Tracking Transparency) before it starts
 * the ads, and only once the developer switched ads on.
 */
interface IosAdsBridge {
    /** Gets ready with these ad units: the tracking question first, then Google's ads. */
    fun start(rewarded: String, interstitial: String)

    /** Shows the ad if one is loaded; Swift answers with [adRewarded] and [adClosed]. */
    fun showRewarded(): Boolean

    fun showInterstitial(): Boolean

    /** Apple's own rating window; Apple decides whether it shows. */
    fun askReview()

    /** Whether the law wants a way back to Google's consent form here (Europe, the UK). */
    val needsPrivacyOptions: Boolean

    /** Google's consent form again, to change one's mind. */
    fun privacyOptions()
}

private var adsBridge: IosAdsBridge? = null
private var onAdReward: (() -> Unit)? = null
private var onAdClosed: (() -> Unit)? = null

@Suppress("unused")
fun useAds(bridge: IosAdsBridge) {
    adsBridge = bridge
    model.ads = IosAds
    model.reviews = Reviews { bridge.askReview() }
}

@Suppress("unused")
fun adRewarded() = onMain { onAdReward?.invoke(); onAdReward = null }

@Suppress("unused")
fun adClosed() = onMain { onAdClosed?.invoke(); onAdClosed = null; onAdReward = null }

/** The game's side of the Swift ads. */
private object IosAds : AdNetwork {
    override fun start(config: com.teera.core.AppConfig) {
        if (config.adsOn) adsBridge?.start(config.iosRewarded, config.iosInterstitial)
    }

    override fun showRewarded(config: com.teera.core.AppConfig, onReward: () -> Unit, onDone: () -> Unit): Boolean {
        val bridge = adsBridge ?: return false
        onAdReward = onReward
        onAdClosed = onDone
        return bridge.showRewarded().also { if (!it) { onAdReward = null; onAdClosed = null } }
    }

    override fun showInterstitial(config: com.teera.core.AppConfig, onDone: () -> Unit): Boolean {
        val bridge = adsBridge ?: return false
        onAdClosed = onDone
        return bridge.showInterstitial().also { if (!it) onAdClosed = null }
    }

    override val needsPrivacyOptions: Boolean get() = adsBridge?.needsPrivacyOptions == true

    override fun privacyOptions() { adsBridge?.privacyOptions() }
}

/** Runs [block] on the main thread (answers from iOS can come on any). */
fun onMain(block: () -> Unit) = platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) { block() }

/** The iPhone's share sheet with [text] in it. */
fun share(text: String) {
    val top = topController() ?: return
    val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
    // On an iPad the sheet needs somewhere to point from.
    sheet.popoverPresentationController?.sourceView = top.view
    top.presentViewController(sheet, animated = true, completion = null)
}

@Composable
fun TeeraApp(sound: SoundEngine?, viewModel: GameViewModel) {
    val state by viewModel.state.collectAsState()
    // Google and Facebook: their own buttons on the server's page in the browser (BrowserSignIn).
    fun browser(provider: String): () -> Unit = { viewModel.browserSignIn(provider)?.let { url -> NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any?>(), completionHandler = null) } } }
    val googleSignIn = state.signInKeys?.takeIf { it.googleClientId.isNotBlank() }?.let { browser("google") }
    val facebookSignIn = state.signInKeys?.takeIf { it.facebookAppId.isNotBlank() }?.let { browser("facebook") }
    // Offered wherever Google and Facebook are, as Apple asks (guideline 4.8).
    val appleSignIn: (() -> Unit)? = appleStarter?.takeIf { state.hasInternetServer }?.let { starter -> { starter.start() } }
    val snackbars = remember { SnackbarHostState() }
    /** The iPhone's own share sheet: WhatsApp, Telegram, Messages... */
    @Suppress("UNUSED_PARAMETER")
    fun copy(text: String, said: String = "") = share(text)

    fun shareRoomCode(code: String, link: String?) = copy(
        if (link != null) {
            "تعال نلعب 🎲\nدوس هنا وتدخل الغرفة مباشرة:\n$link\n\n(أو افتح التطبيق واكتب الكود: $code)"
        } else {
            "تعال نلعب 🎲\nكود الغرفة: $code"
        },
        said = "انسخ لنك الغرفة. الصقه لجماعتك بالواتساب",
    )

    // Table talk: the microphone is asked for the first time it is switched on, and only then.
    val micOn by viewModel.voice.micOn.collectAsState()
    val talking by viewModel.voice.talking.collectAsState()
    val hearing by viewModel.voice.hearing.collectAsState()
    val speaking by viewModel.voice.speaking.collectAsState()
    val talk = com.teera.app.ui.Talk(
        micOn = micOn,
        talking = talking,
        hearing = hearing,
        speaking = speaking,
        onMic = {
            when {
                micOn -> viewModel.setMic(false)
                viewModel.voice.allowed -> viewModel.setMic(true)
                else -> viewModel.voice.askForMic { granted ->
                    onMain { if (granted) viewModel.setMic(true) else viewModel.micRefused() }
                }
            }
        },
        onHearing = { viewModel.setHearing(!hearing) },
    ).takeUnless { state.offline }

    // Tables on the Wi-Fi others host: joined by address (an iPhone does not look for them).
    LaunchedEffect(state.screen) { viewModel.lookForWifiTables(state.screen == Screen.Menu) }

    var effectsOn by remember { mutableStateOf(sound?.effectsOn ?: false) }
    var musicOn by remember { mutableStateOf(sound?.musicOn ?: false) }
    var cafeOn by remember { mutableStateOf(sound?.cafeOn ?: false) }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbars.showSnackbar(it)
            viewModel.dismissNotice()
        }
    }

    LaunchedEffect(sound) {
        val engine = sound ?: return@LaunchedEffect
        viewModel.reactions.collect { reaction ->
            reaction.cues.forEach(engine::play)
            reaction.lines.forEach { engine.say(it.key, it.text) }
            reaction.mood?.let(engine::setMood)
            reaction.cafe.forEach(engine::cafeSound)
        }
    }

    LaunchedEffect(state.screen, sound) {
        sound?.table(state.screen == Screen.Table)
    }

    BackPress(enabled = state.screen != Screen.Menu) { viewModel.back() }

    var inviting by remember { mutableStateOf(false) }
    LaunchedEffect(state.screen) { if (state.screen != Screen.Lobby) inviting = false }

    val seatPicture: @Composable (com.teera.core.Seat?, androidx.compose.ui.unit.Dp) -> Unit = { seat, size ->
        when {
            seat == null || seat.playerId.isEmpty() -> com.teera.app.ui.Initial("", size)
            seat.isBot -> com.teera.app.ui.Initial("ب", size)
            else -> com.teera.app.ui.Avatar(seat.avatar, seat.name, size, state.photos[seat.playerId])
        }
    }

    // Behind the notch and the home bar: the wood of the café, not the felt's colour.
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.background(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Felt.RailTop, Felt.Rail, Felt.RailFoot)),
        ),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // A player's public profile, over whichever screen opened it (points 5, 10, 18).
            com.teera.app.ui.ProfileNow.share = { t -> copy(t) }
            com.teera.app.ui.ProfileNow.sharePicture = { picture, t ->
                if (Pictures.png(picture)?.let { viewModel.sharePicture(it, t) } == null) copy(t)
            }
            viewModel.linkFor("")?.substringBefore("/j/")?.let { com.teera.app.ui.ProfileNow.link = "$it/download" }
            com.teera.app.ui.ProfileLayer(Modifier.zIndex(5f))
            com.teera.app.ui.InsightLayer(Modifier.zIndex(5f))
            com.teera.app.ui.LanguageLayer(Modifier.zIndex(8f))
            // The store's buy card, over everything, from wherever a locked thing was tapped.
            Box(Modifier.zIndex(6f)) { com.teera.app.ui.StoreOffer(); com.teera.app.ui.GiftPicker() }
            androidx.compose.runtime.SideEffect { com.teera.app.ui.Shelf.myAvatar = state.avatar; com.teera.app.ui.Shelf.myName = state.playerName; com.teera.app.ui.Shelf.friends = state.friends.map { it.id to it.name } }
            when (state.screen) {
                Screen.Menu -> MenuScreen(
                    playerName = state.playerName,
                    onNameChange = viewModel::setName,
                    onHost = viewModel::hostOnline,
                    onJoin = viewModel::join,
                    onSolo = { level, rules -> viewModel.playOffline(level, rules) },
                    connecting = state.connecting,
                    onHostWifi = viewModel::hostOnWifi,
                    wifiTables = state.wifiTables,
                    onJoinWifi = viewModel::joinWifiTable,
                    onJoinAddress = viewModel::joinAddress,
                    hasInternetServer = state.hasInternetServer,
                    waking = state.link == Link.WAKING,
                    lastRoom = state.lastRoom,
                    onRules = viewModel::showRules,
                    onProfile = viewModel::showProfile,
                    onRejoin = viewModel::rejoin,
                    onFriends = viewModel::showFriends,
                    onFeedback = { kind, text, image -> viewModel.sendFeedback(kind, text, image) },
                    onLive = viewModel::showLive,
                    onPlayPeople = viewModel::playPeople,
                    onRanking = viewModel::showRanking,
                    liveCount = state.liveGames.size,
                    friends = state.friends.map { f ->
                        com.teera.app.ui.FriendCard(f.id, f.name, f.id in state.online) { size ->
                            com.teera.app.ui.Avatar(f.avatar, f.name, size, state.photos[f.id])
                        }
                    },
                    streak = state.streak,
                    title = state.record?.titles?.firstOrNull(),
                    season = state.season,
                    onSkin = viewModel::chooseSkin,
                    money = com.teera.app.ui.Money(
                        myCode = state.myCode,
                        dinars = state.dinars,
                        config = state.config,
                        inviteAnswer = state.inviteAnswer,
                        walletNote = state.walletNote,
                        houseUnlock = state.houseUnlock,
                        prices = state.prices,
                        noAds = state.noAds,
                        onShare = { t -> viewModel.appEvent("invite_shared"); copy(t, said = "انسخ الرابط. دزّه لصديقك") },
                        onUseInvite = viewModel::useInvite,
                        onAnswerSeen = viewModel::inviteAnswerSeen,
                        onNoteSeen = viewModel::walletNoteSeen,
                        onHouseUnlockDone = viewModel::houseUnlockDone,
                        onBuy = viewModel::buy,
                        onAdAudio = { on -> sound?.adAudio(on) },
                    ),
                    quests = viewModel.quests(state),
                    friendsOnline = state.friends.count { it.id in state.online },
                    avatar = { size ->
                        com.teera.app.ui.Avatar(state.avatar, state.playerName, size, state.photos[state.myId])
                    },
                    daily = state.daily,
                    onDailySeen = viewModel::dailySeen,
                    onDaily = viewModel::showDaily.takeIf { state.hasInternetServer },
                    myId = state.myId,
                    askToLink = state.askToLink,
                    onLinkAnswered = viewModel::linkAsked,
                    onLinkEmail = viewModel::linkByEmail,
                    linkBusy = state.accountBusy,
                    onLinkGoogle = googleSignIn,
                    onLinkFacebook = facebookSignIn,
                    onLinkApple = appleSignIn,
                )

                Screen.Rules -> RulesScreen(onClose = viewModel::closeRules, onTutorial = viewModel::showTutorial)

                Screen.Tutorial -> com.teera.app.ui.TutorialScreen(
                    onTry = viewModel::tryFromTutorial,
                    onClose = viewModel::closeTutorial,
                )

                Screen.Ranking -> com.teera.app.ui.RankingScreen(
                    board = state.leaderboard,
                    loading = state.leaderboardLoading,
                    kept = state.recordKept,
                    myId = state.myId,
                    onClose = viewModel::closeRanking,
                    tournaments = state.tournaments.values.sortedByDescending { it.createdAtEpochMs },
                    onOpenTournament = viewModel::openTournament,
                    onCreateTournament = viewModel::createTournament,
                )

                Screen.Tournament -> com.teera.app.ui.TournamentScreen(
                    tournament = state.tournamentId?.let { state.tournaments[it] },
                    myId = state.myId,
                    onPlay = { round, index -> state.tournamentId?.let { viewModel.playTournamentMatch(it, round, index) } },
                    onWinner = { round, index, team -> state.tournamentId?.let { viewModel.setTournamentWinner(it, round, index, team) } },
                    onShare = { t ->
                        copy("بطولة طيرة: ${t.name} 🏆\nافتح طيرة ← الكأس ← البطولات، واكتب الكود: ${t.id}\n\nما عندك اللعبة؟ ${viewModel.linkFor("")?.substringBefore("/j/") ?: "https://teera.techvisi0n.com"}/download")
                    },
                    onClose = viewModel::closeTournament,
                )

                Screen.Match -> com.teera.app.ui.MatchScreen(
                    match = state.match,
                    loading = state.matchLoading,
                    mySeat = state.matchSeat,
                    onClose = viewModel::closeMatch,
                )

                Screen.Live -> com.teera.app.ui.LiveGamesScreen(
                    games = state.liveGames,
                    hidden = state.liveHidden,
                    onWatch = viewModel::watchLive,
                    onClose = viewModel::closeLive,
                    onAsk = viewModel::askToJoin,
                    asked = state.askedRooms,
                )

                Screen.Friends -> com.teera.app.ui.FriendsScreen(
                    myCode = state.myCode,
                    friends = state.friends,
                    online = state.online,
                    onAdd = viewModel::addFriend,
                    onForget = viewModel::forget,
                    onShareCode = { copy("ضيفني بطاولة الدومينا، رمزي: ${state.myCode}", said = "انسخ رمزك. دزّه لصديقك") },
                    onClose = viewModel::closeFriends,
                    blocked = state.blocked,
                    onUnblock = viewModel::unblock,
                    onBlock = viewModel::block,
                    onReport = (viewModel::report).takeIf { state.hasInternetServer },
                )

                Screen.Profile -> com.teera.app.ui.ProfileScreen(
                    name = state.playerName,
                    avatar = state.avatar,
                    photo = state.photos[state.myId],
                    onName = viewModel::setName,
                    onPreset = viewModel::choosePreset,
                    onPickPhoto = { PhotoPicker.pick(viewModel::choosePhoto) },
                    onClose = viewModel::closeProfile,
                    onAdPrivacy = { viewModel.ads.privacyOptions() }.takeIf { viewModel.ads.needsPrivacyOptions },
                    myCode = state.myCode,
                    record = state.record,
                    recordLoading = state.recordLoading,
                    recordKept = state.recordKept,
                    onOpenMatch = { id, seat -> viewModel.openMatch(id, seat) },
                    onFelt = viewModel::chooseFelt,
                    onBones = viewModel::chooseBones,
                    reminders = state.reminders,
                    onReminders = viewModel::setReminders,
                    notify = state.notify,
                    onNotify = viewModel::setNotify,
                    accountEmail = state.accountEmail,
                    accountBusy = state.accountBusy,
                    onSaveAccount = viewModel::saveAccount,
                    onSignIn = viewModel::signIn,
                    onGoogle = googleSignIn,
                    onFacebook = facebookSignIn,
                    onApple = appleSignIn,
                    onDeleteAccount = (viewModel::deleteAccount).takeIf { state.hasInternetServer },
                    deleting = state.deleting,
                    onRanking = viewModel::showRanking,
                )

                Screen.Lobby -> state.room?.let { room ->
                    LobbyScreen(
                        room = room,
                        myId = state.myId,
                        isHost = state.isHost,
                        offline = state.offline,
                        wifiAddress = state.wifiAddress,
                        onTakeSeat = viewModel::takeSeat,
                        onToggleBot = { seat, enabled -> viewModel.setBot(seat, enabled) },
                        onSetRules = viewModel::setDraftRules,
                        onStart = viewModel::startMatch,
                        onLeave = viewModel::leave,
                        onShare = { code ->
                            val seated = room.seats.map { it.playerId }.toSet()
                            if (state.friends.any { it.id !in seated }) inviting = true
                            else shareRoomCode(code, viewModel.linkFor(code))
                        },
                        talk = talk,
                        avatarFor = seatPicture,
                        onKick = if (state.offline) null else { id: String -> viewModel.kick(id) },
                        onSwap = if (state.offline) null else { seated: String, watcher: String -> viewModel.swap(seated, watcher) },
                        onRename = if (state.offline) null else { name: String -> viewModel.renameRoom(name) },
                        onLock = if (state.offline) null else { locked: Boolean -> viewModel.setLocked(locked) },
                    )
                    if (inviting) {
                        com.teera.app.ui.InviteDialog(
                            friends = state.friends,
                            online = state.online,
                            seated = room.seats.map { it.playerId }.toSet(),
                            onInvite = { friend -> viewModel.invite(friend) },
                            onShareLink = { shareRoomCode(room.code, viewModel.linkFor(room.code)) },
                            onClose = { inviting = false },
                        )
                    }
                }

                Screen.Table -> state.view?.let { view ->
                    TableScreen(
                        view = view,
                        ad = state.adShowing,
                        onAdDone = viewModel::adDone,
                        onAdStep = viewModel::adStep,
                        onMove = viewModel::play,
                        onNextGame = viewModel::nextGame,
                        onBackToLobby = viewModel::backToLobby,
                        onLeave = viewModel::leave,
                        emotes = state.emotes,
                        onEmote = viewModel::sendEmote,
                        sound = SoundSettings(
                            effectsOn = effectsOn,
                            musicOn = musicOn,
                            onEffects = { on -> sound?.effectsOn = on; effectsOn = on },
                            onMusic = { on -> sound?.musicOn = on; musicOn = on },
                            cafeOn = cafeOn,
                            onCafe = { on -> sound?.cafeOn = on; cafeOn = on },
                            onAd = { on -> sound?.adAudio(on) },
                            emojiOn = state.emojiSounds,
                            onEmoji = viewModel::setEmojiSounds,
                        ),
                        talk = talk,
                        avatarFor = { seat, size -> seatPicture(view.seatInfo(seat), size) },
                        onRaiseAlert = viewModel::raiseAlert.takeUnless { state.offline || view.spectating }?.let { raise -> { raise() } },
                        chat = state.chat,
                        onChat = viewModel::chat.takeUnless { state.offline }?.let { send -> { text: String -> send(text) } },
                        onShowHand = viewModel::showHand,
                        onWatch = viewModel::watch,
                        onStandIn = { seat -> viewModel.standIn(seat) },
                        onProposeTarget = { target -> viewModel.proposeTarget(target) },
                        onListed = { listed -> viewModel.setListed(listed) },
                        myId = state.myId,
                        isHost = state.isHost,
                        locked = state.room?.locked == true,
                        onKick = { id -> viewModel.kick(id) },
                        sentOut = state.room?.sentOut.orEmpty(),
                        onLetBack = { id -> viewModel.letBack(id) },
                        onSwap = { seated, watcher -> viewModel.swap(seated, watcher) },
                        onFeedback = if (state.offline) null else { kind: String, text: String, image: Picture? -> viewModel.sendFeedback(kind, text, image) },
                        onLock = { locked -> viewModel.setLocked(locked) },
                        blocked = state.blocked,
                        onBlock = { id, name, block -> if (block) viewModel.block(id, name) else viewModel.unblock(id) },
                        muted = state.muted,
                        onMute = viewModel::mute,
                        onReport = viewModel::report,
                        onVoteTarget = { yes -> viewModel.voteTarget(yes) },
                        onVoteAlert = { yes -> viewModel.voteAlert(yes) },
                        steps = state.steps,
                    )
                }
            }

            // The server offers the phone's APK to phones only; a newer iPhone build is a
            // page in the browser.
            state.update?.let { update ->
                com.teera.app.ui.UpdateDialog(
                    update,
                    onDownload = { NSURL.URLWithString(update.url)?.let { UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any?>(), completionHandler = null) } },
                    onLater = viewModel::updateLater,
                )
            }

            state.joinAsks.firstOrNull()?.let { ask ->
                com.teera.app.ui.JoinAskDialog(
                    ask,
                    onYes = { viewModel.answerJoin(ask.playerId, true) },
                    onNo = { viewModel.answerJoin(ask.playerId, false) },
                )
            }
            state.announcement?.let { words ->
                com.teera.app.ui.AnnouncementDialog(words, onClose = viewModel::dismissAnnouncement)
            }
            state.invite?.let { invite ->
                com.teera.app.ui.InvitedDialog(invite, onAccept = viewModel::acceptInvite, onLater = viewModel::dismissInvite)
            }

            com.teera.app.ui.TeeraSnackbarHost(snackbars, Modifier.align(Alignment.TopCenter).padding(top = 6.dp))

            if (state.link == Link.LOST && state.screen != Screen.Menu) {
                Text(
                    "انقطع الاتصال… يرجع لحاله، ومكانك محفوظ",
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color(0xE6812A1E))
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                )
            }
        }
    }
}

/**
 * Item 22: Teera's Live Activity, done by the Swift app (LiveActivities.swift), which hands
 * itself over at start. Kotlin says what the table looks like; Swift starts, updates and
 * ends the activity, and answers with its push address for the server.
 */
interface LiveActivityBridge {
    fun enabled(): Boolean

    fun show(kind: String, us: Int, them: Int, target: Int, name: String, endsAt: Double, seated: Int, won: Boolean, room: String, label: String, teamA: String, teamB: String)

    fun clear()

    fun openSettings()
}

@Suppress("unused")
fun useLiveActivity(bridge: LiveActivityBridge) {
    IosLive.bridge = bridge
}

/** The Live Activity's own push address, in hex, for the server ("apnsla:"). */
@Suppress("unused")
fun liveActivityTokenArrived(token: String) = onMain { IosPush.liveArrived(token) }

/** While the app is out of sight at a table: its state, for the Live Activity. */
internal object IosLive {
    var bridge: LiveActivityBridge? = null
    private var job: kotlinx.coroutines.Job? = null
    private var last = ""

    fun watch(model: GameViewModel) {
        val bridge = bridge ?: return
        job?.cancel()
        if (!model.state.value.config.features.liveActivity) return
        job = kotlinx.coroutines.MainScope().launch {
            model.state.collect { s ->
                val view = s.view
                val room = s.room
                val state = when {
                    s.screen == Screen.Table && view != null -> view.liveState(room)
                    s.screen == Screen.Lobby && room != null && !room.started -> com.teera.core.LiveState.lobby(room)
                    else -> null
                }
                if (state == null) {
                    if (last.isNotEmpty()) bridge.clear()
                    last = ""
                    return@collect
                }
                if (state.sameAs == last) return@collect
                last = state.sameAs
                val endsAt = if (state.left > 0) (nowMillis() + state.left) / 1000.0 else 0.0
                bridge.show(state.kind, state.us, state.them, state.target, state.name, endsAt, state.seated, state.won, state.room, state.label, state.teamA, state.teamB)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        last = ""
        // Back in the game: the table is on the screen, so the lock screen's copy goes.
        bridge?.clear()
    }
}
