package com.teera.app.ui

import com.teera.core.pagesFor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.teera.app.net.WifiTable
import com.teera.app.ui.theme.Felt
import com.teera.core.Domino
import kotlinx.coroutines.delay

/**
 * The front door. It fits on one screen with nothing to scroll: who you are, play the
 * bots, play your friends over the internet. Playing on the same Wi-Fi, which few need
 * now that the server is up, sits behind a small link at the bottom.
 */
@Composable
fun MenuScreen(
    playerName: String,
    onNameChange: (String) -> Unit,
    onHost: () -> Unit,
    onJoin: (String) -> Unit,
    /** A game against bots, at the level picked. */
    onSolo: (com.teera.core.Difficulty, com.teera.core.Rules) -> Unit,
    connecting: Boolean,
    onHostWifi: () -> Unit = {},
    wifiTables: List<WifiTable> = emptyList(),
    onJoinWifi: (WifiTable) -> Unit = {},
    onJoinAddress: (String) -> Unit = {},
    hasInternetServer: Boolean = true,
    /** Knocking on a sleeping server, which takes a while the first time. */
    waking: Boolean = false,
    /** The internet room this phone was last in, if any, to go straight back to. */
    lastRoom: String? = null,
    onRules: () -> Unit = {},
    onProfile: () -> Unit = {},
    onRejoin: (String) -> Unit = onJoin,
    onFriends: () -> Unit = {},
    /** A problem or suggestion for the developer. */
    onFeedback: ((kind: String, text: String, image: com.teera.app.Picture?) -> Unit)? = null,
    /** How many of this player's people have the app open, for the link's count. */
    friendsOnline: Int = 0,
    /** The list of games being played that anyone may watch, and how many there are. */
    onLive: () -> Unit = {},
    liveCount: Int = 0,
    /** The ranking, from the trophy in the corner. */
    onRanking: () -> Unit = {},
    avatar: @Composable (size: Dp) -> Unit = { size -> Initial(playerName, size) },
    /** Today's first visit: the run of days and the cups, shown once. */
    daily: com.teera.core.ServerMessage.Daily? = null,
    onDailySeen: () -> Unit = {},
    /** Opens the day's page (the run of days) again; null where there is no internet server. */
    onDaily: (() -> Unit)? = null,
    /** This player, to find them among the longest runs of days. */
    myId: String = "",
    /** Asked once after the update: keep this player under an account. */
    askToLink: Boolean = false,
    onLinkGoogle: (() -> Unit)? = null,
    onLinkFacebook: (() -> Unit)? = null,
    /** Sign in with Apple: on the iPhone only. */
    onLinkApple: (() -> Unit)? = null,
    onLinkAnswered: () -> Unit = {},
    onLinkEmail: () -> Unit = { onLinkAnswered(); onProfile() },
    /** Waiting on Google, Facebook or the server while signing in. */
    linkBusy: Boolean = false,
    /** This player's people for the friends page's cards. */
    friends: List<FriendCard> = emptyList(),
    /** The strip's numbers; each left out while the game does not know it. */
    streak: Int? = null,
    dinars: Int? = null,
    title: String? = null,
    level: Int? = null,
    /** «العب ويا ناس»: a table with people; the open tables until matchmaking is built. */
    onPlayPeople: (() -> Unit)? = null,
    /** The winter season so far, and choosing the look (opening one with an ad first). */
    season: com.teera.app.SeasonProgress = com.teera.app.SeasonProgress(),
    onSkin: (com.teera.app.ui.theme.Skin) -> Unit = {},
    /** Dinars, the store and inviting friends (Money.kt). */
    money: Money = Money(),
    /** Missions, chest, freezes, league, road and pass (Quests.kt). */
    quests: Quests = Quests(),
) {
    var invitePage by remember { mutableStateOf(false) }
    var shopPage by remember { mutableStateOf(false) }
    var wifiOpen by remember { mutableStateOf(false) }
    var changelogOpen by remember { mutableStateOf(false) }
    var feedbackOpen by remember { mutableStateOf(false) }
    var pickingLevel by remember { mutableStateOf(false) }
    var themeOpen by remember { mutableStateOf(false) }
    // The page over the home: the friends page, or the tab chosen in the floating menu.
    var friendsPage by remember { mutableStateOf(false) }
    var tabPage by remember { mutableStateOf<HomeTab?>(null) }
    var eventPage by remember { mutableStateOf(false) }
    val winter = com.teera.app.ui.theme.Looks.winter
    // Which of the home's cards has the banner's place this sitting: the ad's or the season's.
    val adTurn = remember { kotlin.random.Random.nextBoolean() }
    val frame = frameFor(season)
    val framed: @Composable (Dp) -> Unit = { size ->
        // The frame the player chose (point 10) over the season's own, when they wear one.
        if (ProfileNow.myFrame.isNotEmpty() && HouseAdsNow.features.frames) FramedPicture(ProfileNow.myFrame, size, avatar)
        else FramedAvatar(frame, size, avatar)
    }

    CafeTable {
        // A page over the home stands on the bare table, as in the mockups.
        val onHome = !friendsPage && tabPage == null && !eventPage && !shopPage
        // Winter: lights along the top, and snow falling behind everything that can be pressed.
        if (winter && onHome) {
            FallingSnow()
            Garland(Modifier.align(Alignment.TopCenter))
        }
        if (onHome) BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            Home3Body(
                maxHeight = h,
                profile = { m ->
                    ProfileStrip(
                        playerName, title ?: "بطل الشتاء".takeIf { season.won >= 15 }, level, streak, dinars ?: money.dinars,
                        framed, onProfile, m, onStreak = onDaily,
                    )
                },
                playPeople = { m ->
                    GoldSlab((if (winter) m.snowCap() else m).testTag("playPeople"), onClick = { (onPlayPeople ?: onLive)() }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("العب ويا ناس", color = Home3.GoldInk, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            if (liveCount > 0) {
                                Row(
                                    Modifier.clip(RoundedCornerShape(10.dp)).background(Home3.GoldInk).padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(Home3.Online))
                                    Text("$liveCount طاولة", color = Color(0xFFF6DE9C), fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                }
                            }
                        }
                    }
                },
                tiles = { m, tileHeight ->
                    HomeTiles(m, tileHeight, friendsOnline, liveCount, onFriends = { friendsPage = true }, onBots = { pickingLevel = true }, onWatch = onLive)
                },
                banner = { m ->
                    val event = com.teera.app.nowMillis() < com.teera.app.WinterSeason.ENDS
                    val call = HouseAdsNow.call?.takeIf { it.mode == com.teera.core.CallMode.BANNER }
                    // The tester call or the store move first, then the week's cup; then the game's
                    // own card and the season's banner take turns, one each sitting.
                    val cup = quests.cup?.takeIf { it.shows && HouseAdsNow.features.weeklyCup }
                    if (call != null) CallBanner(m)
                    // The week's cup takes the card's place while it is open or being played.
                    else if (cup != null) WeeklyCupBanner(cup, m)
                    else if (HouseAdsNow.home != null && (!event || adTurn)) HomeAdCard(m)
                    else if (event) {
                        EventBanner(
                            "موسم الشتاء", seasonBanner(com.teera.app.nowMillis()), "${season.won.coerceAtMost(10)}/10",
                            onClick = { eventPage = true }, modifier = m,
                        )
                    }
                },
                footer = { compact ->
                    HomeFooter(
                        buildList {
                            add("القوانين" to onRules)
                            add("شنو الجديد" to { changelogOpen = true })
                            if (onFeedback != null) add("بلّغ أو اقترح" to { feedbackOpen = true })
                        },
                        compact,
                        dotOn = if (NewsDot.on) "شنو الجديد" else null,
                    )
                },
            )
        }
        // The trophy and the theme, in the corner (the right, in Arabic); beside the trophy the run
        // of days again (item 8): a tap opens the missions page, where the day's login sits first
        // with the rest; with that page off, the day's page itself.
        if (onHome) Column(Modifier.align(Alignment.TopStart).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CornerButton(androidx.compose.material.icons.Icons.Rounded.EmojiEvents, "الترتيب والبطولات", "ranking", onRanking)
                if (onDaily != null) {
                    DayBadge(quests.day?.streak ?: streak, onClick = {
                        val on = HouseAdsNow.features
                        if (on.missions || on.road || on.pass) { friendsPage = false; eventPage = false; tabPage = HomeTab.QUESTS } else onDaily()
                    })
                }
            }
            CornerButton(androidx.compose.material.icons.Icons.Rounded.Palette, "غيّر الثيم", "theme", { themeOpen = true })
        }

        if (friendsPage) {
            FriendsPlayPage(
                lastRoom = lastRoom,
                connecting = connecting,
                waking = waking,
                hasInternetServer = hasInternetServer,
                friends = friends,
                onBack = { friendsPage = false },
                onRejoin = onRejoin,
                onHost = onHost,
                // A browser can neither host a table nor reach one on the Wi-Fi.
                onWifi = if (com.teera.app.AppInfo.HAS_WIFI) ({ wifiOpen = true }) else null,
                onJoin = onJoin,
                onManageFriends = onFriends,
                onInvite = { invitePage = true },
            )
        }
        if (invitePage) InvitePage(money, onBack = { invitePage = false; money.onAnswerSeen() })
        if (shopPage || tabPage == HomeTab.SHOP) StorePage(money, quests, onLooks = { themeOpen = true }, onBack = { shopPage = false; tabPage = null })
        // The admin page's switches (Features): the league's tab, and the missions' tab once
        // nothing on it is left on. A page switched off while open closes.
        val on = HouseAdsNow.features
        val hiddenTabs = buildSet {
            if (!on.league) add(HomeTab.LEAGUE)
            if (!on.missions && !on.road && !on.pass) add(HomeTab.QUESTS)
        }
        LaunchedEffect(hiddenTabs) { if (tabPage in hiddenTabs) tabPage = null }
        if (tabPage == HomeTab.QUESTS && HomeTab.QUESTS !in hiddenTabs) QuestsPage(quests, dinars ?: money.dinars, onBack = { tabPage = null }, onLeague = { tabPage = HomeTab.LEAGUE }.takeIf { HomeTab.LEAGUE !in hiddenTabs })
        if (tabPage == HomeTab.LEAGUE && HomeTab.LEAGUE !in hiddenTabs) LeaguePage(quests, myId, onRanking = onRanking, onBack = { tabPage = null })
        if (eventPage) WinterEventPage(
            season, onBack = { eventPage = false }, onPlay = { eventPage = false; (onPlayPeople ?: onLive)() },
            // The server's ticket when it sends one (item 6); asked for as the page opens.
            ticket = quests.view?.takeIf { HouseAdsNow.features.pass }, onTake = { quests.onTicket(it.at, it.goal) },
        )
        if (eventPage) LaunchedEffect(Unit) { quests.onOpen() }

        PillNav(
            active = tabPage ?: if (shopPage) HomeTab.SHOP else HomeTab.HOME,
            onTab = { tab ->
                friendsPage = false; eventPage = false; shopPage = false; invitePage = false
                when (tab) {
                    HomeTab.HOME -> tabPage = null
                    HomeTab.PROFILE -> { tabPage = null; onProfile() }
                    else -> tabPage = tab
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            badges = if (quests.ready > 0) mapOf(HomeTab.QUESTS to quests.ready) else emptyMap(),
            hidden = hiddenTabs,
        )

        money.walletNote?.let { WalletNote(it, money.onNoteSeen, Modifier.align(Alignment.BottomCenter).padding(bottom = NAV_HEIGHT + 8.dp)) }

        // The store tester call or the store move, when the admin page makes it wait for a tap.
        CallLayer()

        // «العب ويا ناس» after the day's free game: an ad or dinars (point 12).
        QuickPlayChoice()

        // The sign-in page, over everything, before the name, the day's page or the lesson.
        if (askToLink) LinkPage(onLinkGoogle, onLinkFacebook, onLinkEmail, onLinkAnswered, linkBusy, onLinkApple)

        // The game's own ad (a look opened, dinars earned), drawn over the home in the screen's
        // own window, not a dialog: in a dialog a Realme drawn edge to edge never showed its
        // buttons and the player was stuck (Ali, 19 Dec).
        if (money.houseUnlock != null) {
            AdOverlay(
                onDone = { money.onHouseUnlockDone(true); themeOpen = false },
                audio = money.onAdAudio,
                onSkip = { money.onHouseUnlockDone(false) },
            )
        } else if (quests.earning) {
            AdOverlay(
                onDone = { quests.onEarnDone(true) },
                audio = money.onAdAudio,
                onSkip = { quests.onEarnDone(false) },
            )
        }

        // What this version brought, once after an update (item 7): over the whole home, after
        // the sign-in page and the name, before the day's page.
        val tour = UpdateTourNow.tour
        if (tour != null && !askToLink && !needsName(playerName)) UpdateTourScreen(tour, UpdateTourNow.onDone)
    }

    if (themeOpen && money.houseUnlock == null && !quests.earning) ThemePicker(onPick = { skin -> onSkin(skin) }, onClose = { themeOpen = false }, config = money.config, dinars = dinars ?: money.dinars, onEarn = quests.onEarn)
    if (changelogOpen) {
        val tour = money.config.updateTour.let { it.copy(pages = it.pagesFor(UpdateTourNow.HAS_WIDGETS)) }.takeIf { it.on && it.pages.isNotEmpty() }
        ChangelogDialog(
            onClose = { changelogOpen = false },
            onTour = tour?.let { t -> { changelogOpen = false; UpdateTourNow.tour = t } },
        )
    }
    // Nobody plays as "Player": a new player, or one who never changed it, picks a name first.
    if (askToLink) Unit
    else if (needsName(playerName) && !com.teera.app.testMode()) NameDialog(onName = { NameDesk.choose(it) })
    // Another player held this player's name first: keep the new one or pick (NameBox.kt).
    else if (NameDesk.taken != null) NameTakenDialog(NameDesk.taken!!)
    else if (daily != null && UpdateTourNow.tour == null) DailyPage(daily, myId, onDailySeen)
    else if (UpdateTourNow.tour == null) WidgetAskNow.ask?.let { WidgetAskDialog(it) }
    if (feedbackOpen && onFeedback != null) FeedbackDialog(onSend = onFeedback, onClose = { feedbackOpen = false })
    if (pickingLevel) {
        LevelDialog(
            onPick = { level, rules -> pickingLevel = false; onSolo(level, rules) },
            onClose = { pickingLevel = false },
        )
    }

    if (wifiOpen) {
        WifiDialog(
            connecting = connecting,
            tables = wifiTables,
            onHost = { wifiOpen = false; onHostWifi() },
            onJoin = { wifiOpen = false; onJoinWifi(it) },
            onJoinAddress = { wifiOpen = false; onJoinAddress(it) },
            onClose = { wifiOpen = false },
        )
    }
}

@Composable
private fun SmallLink(text: String, onClick: () -> Unit, tag: String = text) {
    Text(
        text,
        color = Felt.Brass,
        style = MaterialTheme.typography.labelLarge,
        // A link never breaks over two lines ("واي / فاي"): it stays one word on the row.
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag(tag),
    )
}

/** Playing in one room with no internet: one phone hosts, the rest find it on the Wi-Fi. */
@Composable
private fun WifiDialog(
    connecting: Boolean,
    tables: List<WifiTable>,
    onHost: () -> Unit,
    onJoin: (WifiTable) -> Unit,
    onJoinAddress: (String) -> Unit,
    onClose: () -> Unit,
) {
    var address by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("على نفس الواي فاي", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
            Text(
                "للعب بنفس البيت بدون إنترنت: واحد يفتح طاولة، والباقين يدخلون عليها.",
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            BrassButton(if (connecting) "يحاول يتصل…" else "افتح طاولة", onHost, Modifier.fillMaxWidth(), enabled = !connecting)
            tables.forEach { table -> GoldButton("ادخل طاولة ${table.name}", { onJoin(table) }) }
            if (tables.isEmpty()) {
                Text("الطاولات اللي يفتحها جماعتك تطلع هنا", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.filter { c -> c.isDigit() || c == '.' || c == ':' }.take(21) },
                    label = { Text("أو بالعنوان، مثل 192.168.1.5") },
                    singleLine = true,
                    colors = brassField(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                BrassButton("ادخل", { onJoinAddress(address) }, enabled = address.count { it == '.' } == 3)
            }
            SmallLink("سد", onClose)
        }
    }
}

@Composable
private fun brassField() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Felt.Brass,
    unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
    focusedLabelColor = Felt.Brass,
    unfocusedLabelColor = Felt.Muted,
    focusedTextColor = Felt.Parchment,
    unfocusedTextColor = Felt.Parchment,
    cursorColor = Felt.Brass,
    focusedContainerColor = Color(0x99120B05),
    unfocusedContainerColor = Color(0x99120B05),
)

/**
 * The game's mark: the six-six that opens a match and the zero-one that flies it, fanned
 * under an Ishtar rosette. It settles into place when the app opens.
 */
@Composable
private fun Emblem(modifier: Modifier = Modifier) {
    val settle = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(120)
        settle.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
    }
    val fan = settle.value

    Box(modifier.size(200.dp, 140.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.size(60.dp).align(Alignment.TopCenter)) {
            drawRosette(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.46f, alpha = fan)
        }
        DominoTile(
            null,
            Modifier.size(44.dp, 88.dp).offset(x = (-42 * fan).dp, y = (6 * fan).dp).rotate(-16f * fan),
            faceUp = false,
        )
        DominoTile(
            Domino(6, 6),
            Modifier.size(44.dp, 88.dp).offset(x = (42 * fan).dp, y = (6 * fan).dp).rotate(16f * fan),
        )
        DominoTile(Domino(0, 1), Modifier.size(46.dp, 92.dp).scale(0.9f + 0.1f * fan))
    }
}

/** Who made the game, each name a link. */
const val DESIGNER_URL = "https://www.linkedin.com/in/ali-albasseri"
const val TECH_VISION_URL = "https://store.techvisi0n.com"

@Composable
private fun Credits() {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    // English lines read left to right, even inside the Arabic menu.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        // One line each, never wrapped: a narrow phone or large text broke "Tech Vision" in two.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CreditLine("Designed by", "Ali Albasseri") { runCatching { links.openUri(DESIGNER_URL) } }
            CreditLine("Powered by", "Tech Vision") { runCatching { links.openUri(TECH_VISION_URL) } }
        }
    }
}

@Composable
private fun CreditLine(lead: String, name: String, open: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$lead ", color = Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        Text(
            name,
            maxLines = 1,
            softWrap = false,
            color = Felt.Brass,
            style = MaterialTheme.typography.labelLarge.copy(
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            ),
            modifier = Modifier.clickable(onClick = open).padding(vertical = 2.dp, horizontal = 2.dp),
        )
    }
}

/** How hard the bots play: picked before each game against them. */
@Composable
private fun LevelDialog(onPick: (com.teera.core.Difficulty, com.teera.core.Rules) -> Unit, onClose: () -> Unit) {
    // 0 stands for the 10-games match (Rules.GAMES), as in the friends' room.
    var target by remember { mutableStateOf(com.teera.core.Rules.DEFAULT.target) }
    var teera by remember { mutableStateOf(1) }
    val rules = if (target == 0) com.teera.core.Rules.DEFAULT.copy(games = com.teera.core.Rules.GAMES, teeraLimit = teera)
    else com.teera.core.Rules.DEFAULT.copy(target = target, games = 0, teeraLimit = teera)
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("المباراة لـ", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
            ChoiceRow(listOf(151, 201, 251, 301, 0), target, { if (it == 0) "${com.teera.core.Rules.GAMES} گيمات" else it.toString() }, "target") { target = it }
            Text("الطيرة", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
            ChoiceRow(com.teera.core.Rules.TEERA_LIMITS, teera, ::teeraWord, "teera") { teera = it }
            Spacer(Modifier.height(6.dp))
            Text("شگد تريدها صعبة؟", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            listOf(
                Triple(com.teera.core.Difficulty.EASY, "سهل", "البوت يلعب على البركة، زين للتعلّم"),
                Triple(com.teera.core.Difficulty.NORMAL, "متوسط", "يفكر قبل لا يلعب"),
                Triple(com.teera.core.Difficulty.HARD, "صعب", "يگرا الطاولة ويسدّ عليك"),
            ).forEach { (level, name, line) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (level == com.teera.core.Difficulty.NORMAL) {
                        GoldButton(name, { onPick(level, rules) }, Modifier.testTag("level-${level.name}"))
                    } else {
                        BrassButton(name, { onPick(level, rules) }, modifier = Modifier.fillMaxWidth().testTag("level-${level.name}"))
                    }
                    Text(line, color = Felt.Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

/** A row of small choices, the chosen one lit. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun <T> ChoiceRow(options: List<T>, chosen: T, label: (T) -> String, tag: String, onChoose: (T) -> Unit) {
    // Wraps to a second line only where the row does not fit (a narrow phone, large text).
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        options.forEach { option ->
            val lit = option == chosen
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (lit) Felt.Brass else Color(0x99120B05))
                    .border(1.dp, Felt.Brass.copy(alpha = if (lit) 0.9f else 0.5f), RoundedCornerShape(10.dp))
                    .clickable { onChoose(option) }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("$tag-$option"),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), color = if (lit) Felt.Ink else Felt.Parchment, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** A name the table cannot call anybody by: empty, or the one the app starts with. */
internal fun needsName(name: String): Boolean = name.trim().let { it.length < 2 || it.equals("Player", ignoreCase = true) || it == "لاعب" }

/**
 * Asks for a name before anything else; it cannot be put off. With a server, the name is
 * checked as it is typed: one name, one player (NameBox.kt).
 */
@Composable
private fun NameDialog(onName: (String) -> Unit) {
    var typed by remember { mutableStateOf(NameDesk.draft.also { NameDesk.draft = "" }) }
    AskAboutName(typed, skip = needsName(typed))
    val ok = !needsName(typed) && NameDesk.mayChoose(typed)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Plaque {
            Text("شنو اسمك؟", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            Text(
                "حتى جماعتك يعرفونك بالطاولة وبالترتيب",
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(16) },
                label = { Text("اسمك") },
                singleLine = true,
                colors = brassField(),
                modifier = Modifier.fillMaxWidth().testTag("name-first"),
            )
            if (!needsName(typed)) NameAnswer(typed, onPick = { typed = it })
            GoldButton(
                when {
                    NameDesk.busy -> "لحظة…"
                    needsName(typed) -> "اكتب اسمك"
                    else -> "يلا"
                },
                { if (ok && !NameDesk.busy) onName(typed.trim()) },
                Modifier.testTag("name-ok"),
                // Bright as before while the box is empty; dim while a name cannot be had.
                enabled = !NameDesk.busy && (needsName(typed) || ok),
            )
        }
    }
}

/**
 * The first page after opening the app, once: sign in with Google, Facebook or an email,
 * so a player on a new phone gets their name, record and cups back, and anybody else keeps
 * theirs from now on. "أنا جديد / بعدين" goes on without.
 */
@Composable
private fun BoxScope.LinkPage(onGoogle: (() -> Unit)?, onFacebook: (() -> Unit)?, onEmail: () -> Unit, onLater: () -> Unit, busy: Boolean, onApple: (() -> Unit)? = null) {
    Column(
        Modifier
            .matchParentSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xF21E130A), Color(0xF20F2A1C))))
            .clickable(enabled = true, onClick = {})
            .padding(horizontal = 28.dp)
            .testTag("link-page"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text("طيرة", color = Felt.Brass, style = MaterialTheme.typography.displaySmall)
        Text("ادخل حسابك", color = Felt.Parchment, style = MaterialTheme.typography.headlineSmall)
        Text(
            "إذا لعبت قبل، يرجعلك اسمك وسجلّك وترتيبك وكؤوسك. وإذا جديد، ينحفظ لاعبك حتى ما يضيع إذا بدلت التليفون.",
            color = Felt.Muted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        if (busy) {
            androidx.compose.material3.CircularProgressIndicator(color = Felt.Brass, modifier = Modifier.size(36.dp))
        } else {
            // Apple's own wording and colours, first and as large as the others (Apple 4.8).
            onApple?.let { LinkChoice("ادخل بـ Apple", Color.Black, Color.White, "link-apple", it) }
            onGoogle?.let { LinkChoice("ادخل بـ Google", Color.White, Color(0xFF1F1F1F), "link-google", it) }
            onFacebook?.let { LinkChoice("ادخل بـ Facebook", Color(0xFF1877F2), Color.White, "link-facebook", it) }
            LinkChoice("بإيميل ورمز", Felt.Brass, Felt.Ink, "link-email", onEmail)
            Text(
                "أنا جديد، بعدين",
                color = Felt.Parchment,
                style = MaterialTheme.typography.labelLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onLater).padding(10.dp).testTag("link-later"),
            )
        }
    }
}

@Composable
private fun LinkChoice(text: String, fill: Color, ink: Color, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(fill)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge)
    }
}
