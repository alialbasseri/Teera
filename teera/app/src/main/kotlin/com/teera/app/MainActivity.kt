package com.teera.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import com.teera.app.ui.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.teera.app.net.Link
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import com.teera.app.ui.theme.Felt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.teera.app.sound.SoundEngine
import com.teera.app.ui.LobbyScreen
import com.teera.app.ui.MenuScreen
import com.teera.app.ui.RulesScreen
import com.teera.app.ui.SoundSettings
import com.teera.app.ui.Talk
import com.teera.app.ui.TableScreen
import com.teera.app.ui.theme.TeeraTheme

class MainActivity : ComponentActivity() {

    private lateinit var sound: SoundEngine
    private val model: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The phone's own bars in the café's walnut, never a light strip over the game.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(0xFF1B120A.toInt()),
        )
        sound = SoundEngine(applicationContext)
        Push.start(applicationContext)
        // Full screen over the phone's bars, if the player chose it (item 17).
        FullScreen.start(applicationContext)
        // The table in the status bar: what the profile says about it (item 22).
        LiveCapsule.start(applicationContext)
        if (BuildConfig.DEBUG) intent?.getStringExtra("teeraLive")?.let { LiveTable.pendingCheck = it }
        setContent {
            androidx.compose.runtime.LaunchedEffect(FullScreen.on) { FullScreen.apply(window) }
            TeeraTheme(dark = true) {
                TeeraApp(sound = sound)
            }
        }
        // Opened from a room's link: but not again when the activity is merely recreated.
        if (savedInstanceState == null) followLink(intent)
    }

    /** Already open, and a room's link is tapped in the chat: this activity is reused. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (BuildConfig.DEBUG) intent.getStringExtra("teeraLive")?.let { LiveTable.pendingCheck = it }
        setIntent(intent)
        followLink(intent)
    }

    private fun followLink(intent: Intent?) {
        // A room's link, or a notification tapped (an invitation, or the table waiting).
        val code = codeFromLink(intent?.dataString)
            ?: intent?.getStringExtra(Push.EXTRA_CODE)?.uppercase()?.filter(Char::isLetterOrDigit)?.take(8)?.ifEmpty { null }
        code?.let(model::openLink)
        // A notification tapped: its kind, for the developer's numbers of notifications opened.
        intent?.getStringExtra(Push.EXTRA_KIND)?.let { model.appEvent("push_opened:$it") }
        intent?.removeExtra(Push.EXTRA_CODE)
        intent?.removeExtra(Push.EXTRA_KIND)
        // The widget, its friend's widget and the icon's long-press (item 28).
        val action = intent?.getStringExtra(TeeraWidget.EXTRA_ACTION)
        when {
            action == null -> Unit
            // «ويا ناس»: straight to a table with people.
            action == TeeraWidget.ACTION_PEOPLE -> { model.tap("widget", "click"); model.playPeople() }
            // The friend's widget's «تحداه», and the long-press «ويا جماعتك»: the friends' page.
            action.startsWith(TeeraWidget.ACTION_FRIEND) || action == "friends" -> { model.tap("widget:friend", "click"); model.showFriends() }
            // The widget itself or its main button: opening the game is the day's visit.
            action.startsWith(TeeraWidget.ACTION_MAIN) -> model.tap("widget:" + action.substringAfter(':').substringBefore(':').take(12), "open")
        }
        intent?.removeExtra(TeeraWidget.EXTRA_ACTION)
    }

    override fun onResume() {
        super.onResume()
        sound.onResume()
        // Back from another app, a call or the share sheet: the bars as the player chose them.
        FullScreen.apply(window)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) FullScreen.apply(window)
    }

    override fun onPause() {
        // The music stops with the app: a game left in a pocket should not keep playing.
        sound.onPause()
        super.onPause()
    }

    private val screenshots = ScreenshotWatch { model.screenCaptured() }

    override fun onStart() {
        super.onStart()
        // A widget placed from the app's own ask: the server gives its dinars (item 28).
        HomeWidgets.onAdded = { model.widgetAdded("android") }
        // Back in the app: the table needs no notification of its own (PhoneExtras.kt LiveTable).
        LiveTable.appVisible = true
        LiveTable.clear(this)
        liveWatch?.cancel()
        screenshots.start(this)
        // While the app is open, friends can see it and invitations can reach it.
        model.setForeground(true)
    }

    /** While the app is out of sight in a game, the score and the turn in the notifications. */
    private var liveWatch: kotlinx.coroutines.Job? = null

    override fun onStop() {
        val features = model.state.value.config.features
        // The season's icon changes only now, with the window out of sight (item 28: the admin page's
        // seasons, and the red felt while the run of days is at risk when that is turned on).
        SeasonIcon.apply(this, com.teera.core.widgetIconNow(WidgetStore.load(this), System.currentTimeMillis(), features.seasonIcon, true))
        HomeWidgets.refresh(this)
        Shortcuts.apply(this, features.widget && WidgetStore.load(this).rules.shortcuts)
        LiveTable.appVisible = false
        // Kept for the server's quiet pushes, which can wake the app with no screen (Push.kt).
        LiveTable.remember(applicationContext, features.liveActivity)
        val check = LiveTable.pendingCheck
        if (check != null) {
            // The emulator checks (debug builds): a set state, not the table's.
            LiveTable.pendingCheck = null
            LiveTable.showCheck(applicationContext, check)
        } else if (features.liveActivity) {
            liveWatch?.cancel()
            liveWatch = lifecycleScope.launch {
                model.state.collect { s ->
                    val view = s.view
                    val room = s.room
                    when {
                        // A watcher only at a cup's final (item 22); a player at any table.
                        s.screen == Screen.Table && view != null -> LiveTable.show(applicationContext, view, room)
                        // Waiting for the table to fill (item 22): the chairs taken and the time so far.
                        s.screen == Screen.Lobby && room != null && !room.started -> LiveTable.show(applicationContext, com.teera.core.LiveState.lobby(room))
                        else -> LiveTable.clear(applicationContext)
                    }
                }
            }
        }
        screenshots.stop(this)
        // Out of sight, the mic closes: nobody at the table should overhear the room.
        model.pauseVoice()
        model.setForeground(false)
        super.onStop()
    }

    override fun onDestroy() {
        LiveTable.clear(this)
        if (isFinishing) sound.release()
        super.onDestroy()
    }
}

@Composable
fun TeeraApp(sound: SoundEngine?, viewModel: GameViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val context = LocalContext.current
    // Google and Facebook sign-in, run from this activity (SocialSignIn).
    val signIn = remember(context) { (context as? ComponentActivity)?.let(::SocialSignIn) }
    val social = androidx.compose.runtime.rememberCoroutineScope()
    val googleSignIn: (() -> Unit)? = signIn?.let { si ->
        state.signInKeys?.takeIf { it.googleClientId.isNotBlank() }?.let { keys ->
            { social.launch { si.google(keys, { viewModel.signInWith("google", it) }, viewModel::socialSignInStopped) } }
        }
    }
    val facebookSignIn: (() -> Unit)? = signIn?.let { si ->
        state.signInKeys?.takeIf { it.facebookAppId.isNotBlank() }?.let { keys ->
            { si.facebook(keys, { viewModel.signInWith("facebook", it) }, viewModel::socialSignInStopped) }
        }
    }

    // Table talk: the mic needs asking for the first time, and only then.
    val micOn by viewModel.voice.micOn.collectAsStateWithLifecycle()
    val talking by viewModel.voice.talking.collectAsStateWithLifecycle()
    val hearing by viewModel.voice.hearing.collectAsStateWithLifecycle()
    val speaking by viewModel.voice.speaking.collectAsStateWithLifecycle()
    // Notifications (Android 13+): asked once, so invitations reach a closed app.
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("dominoes", android.content.Context.MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            System.getProperty("teera.noPresence") != "true" &&
            !prefs.getBoolean("askedNotifications", false) &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            prefs.edit().putBoolean("askedNotifications", true).apply()
            askForNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val askForMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setMic(true) else viewModel.micRefused()
    }
    val talk = Talk(
        micOn = micOn,
        talking = talking,
        hearing = hearing,
        speaking = speaking,
        onMic = {
            when {
                micOn -> viewModel.setMic(false)
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED -> viewModel.setMic(true)
                else -> askForMic.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onHearing = { viewModel.setHearing(!hearing) },
    ).takeUnless { state.offline }

    // Toggles live in the engine; this mirrors them so the screen redraws when they change.
    var effectsOn by remember { mutableStateOf(sound?.effectsOn ?: false) }
    var musicOn by remember { mutableStateOf(sound?.musicOn ?: false) }
    var cafeOn by remember { mutableStateOf(sound?.cafeOn ?: false) }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbars.showSnackbar(it)
            viewModel.dismissNotice()
        }
    }

    // Everything the table should sound like, played as it arrives.
    LaunchedEffect(sound) {
        val engine = sound ?: return@LaunchedEffect
        viewModel.reactions.collect { reaction ->
            reaction.cues.forEach(engine::play)
            reaction.lines.forEach { engine.say(it.key, it.text) }
            reaction.mood?.let(engine::setMood)
            reaction.cafe.forEach(engine::cafeSound)
        }
    }

    // Music belongs to the table, not the menu.
    LaunchedEffect(state.screen, sound) {
        sound?.table(state.screen == Screen.Table)
    }

    // Tables on the Wi-Fi are only looked for while somebody could pick one.
    // Google's ads, store and rating window, on this phone (PlayServices.kt).
    val host = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    androidx.compose.runtime.LaunchedEffect(host) {
        if (host != null && !testMode()) {
            viewModel.ads = PlayAds(host)
            viewModel.store = PlayStore(host)
            viewModel.reviews = PlayReviews(host)
        }
    }
    LaunchedEffect(state.screen) { viewModel.lookForWifiTables(state.screen == Screen.Menu) }

    BackHandler(enabled = state.screen != Screen.Menu) { viewModel.back() }

    var inviting by remember { mutableStateOf(false) }
    LaunchedEffect(state.screen) { if (state.screen != Screen.Lobby) inviting = false }

    // The system photo picker: no permission needed, and the app only sees the one picked.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::choosePhoto)
    }

    /** Draws whoever sits in a seat: their chosen picture, their photo, or their initial. */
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
        // With the bars hidden (full screen, item 17) the game still keeps clear of the
        // camera's hole and the notch; with them shown, the same space as always.
        contentWindowInsets = if (FullScreen.on) {
            WindowInsets.systemBars.union(WindowInsets.displayCutout)
        } else {
            androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
        },
        modifier = Modifier.background(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Felt.RailTop, Felt.Rail, Felt.RailFoot)),
        ),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // A player's public profile, over whichever screen opened it (points 5, 10, 18).
            com.teera.app.ui.ProfileNow.share = { t -> shareText(context, t) }
            com.teera.app.ui.ProfileNow.sharePicture = { picture, t ->
                if (Pictures.png(picture)?.let { viewModel.sharePicture(it, t) } == null) shareText(context, t)
            }
            viewModel.linkFor("")?.substringBefore("/j/")?.let { com.teera.app.ui.ProfileNow.link = "$it/download" }
            com.teera.app.ui.ProfileLayer(Modifier.zIndex(5f))
            com.teera.app.ui.InsightLayer(Modifier.zIndex(5f))
            // The language picker (item 24): on the very first open, and from the profile page.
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
                        onShare = { t -> viewModel.appEvent("invite_shared"); shareText(context, t) },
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
                        shareText(context, "بطولة طيرة: ${t.name} 🏆\nافتح طيرة ← الكأس ← البطولات، واكتب الكود: ${t.id}\n\nما عندك اللعبة؟ ${viewModel.linkFor("")?.substringBefore("/j/") ?: "https://teera.techvisi0n.com"}/download")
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
                    onShareCode = { shareText(context, "ضيفني بطاولة الدومينا، رمزي: ${state.myCode}") },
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
                    onPickPhoto = {
                        pickPhoto.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    },
                    onClose = viewModel::closeProfile,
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
                    onTestPush = {
                        // Off in the phone's settings: say so and open Teera's notification settings there.
                        val allowed = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
                        viewModel.testPush(allowed)
                        if (!allowed) runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    accountEmail = state.accountEmail,
                    accountBusy = state.accountBusy,
                    onSaveAccount = viewModel::saveAccount,
                    onSignIn = viewModel::signIn,
                    onGoogle = googleSignIn,
                    onFacebook = facebookSignIn,
                    onDeleteAccount = (viewModel::deleteAccount).takeIf { state.hasInternetServer },
                    onAdPrivacy = { viewModel.ads.privacyOptions() }.takeIf { viewModel.ads.needsPrivacyOptions },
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
                        // One button. With friends who have the app open, it offers them first
                        // as well as WhatsApp; otherwise it goes straight to sharing.
                        onShare = { code ->
                            val seated = room.seats.map { it.playerId }.toSet()
                            if (state.friends.any { it.id !in seated }) inviting = true
                            else shareRoomCode(context, code, viewModel.linkFor(code))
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
                            onShareLink = { shareRoomCode(context, room.code, viewModel.linkFor(room.code)) },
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
                        onFeedback = if (state.offline) null else { kind: String, text: String, image: android.graphics.Bitmap? -> viewModel.sendFeedback(kind, text, image) },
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

            // Somebody else took a screenshot of the table: a camera's flash, briefly.
            val flash = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(state.screenshots) {
                if (state.screenshots > 0) {
                    flash.snapTo(0.75f)
                    flash.animateTo(0f, androidx.compose.animation.core.tween(700))
                }
            }
            if (flash.value > 0f) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
            }

            // A newer app is out: one press downloads it.
            state.update?.let { update ->
                val context = LocalContext.current
                com.teera.app.ui.UpdateDialog(
                    update,
                    onDownload = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(update.url)))
                    },
                    onLater = viewModel::updateLater,
                )
            }

            // An invitation can arrive on any screen.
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

            // Short notices drop in from the top, over the scores, never over the bones.
            com.teera.app.ui.TeeraSnackbarHost(snackbars, Modifier.align(Alignment.TopCenter).padding(top = 6.dp))

            // The server is holding the seat; say so, so nobody thinks the game froze.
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

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

/** Hands the room's link to WhatsApp, Telegram or whatever the phone offers. */
private fun shareRoomCode(context: Context, code: String, link: String?) {
    val text = if (link != null) {
        "تعال نلعب 🎲\nدوس هنا وتدخل الغرفة مباشرة:\n$link\n\n(أو افتح التطبيق واكتب الكود: $code)"
    } else {
        "تعال نلعب 🎲\nكود الغرفة: $code"
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "دزّ اللنك"))
}
