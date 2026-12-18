package com.teera.app.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.rounded.EmojiEvents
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
) {
    var code by remember { mutableStateOf("") }
    var wifiOpen by remember { mutableStateOf(false) }
    var changelogOpen by remember { mutableStateOf(false) }
    var feedbackOpen by remember { mutableStateOf(false) }
    var pickingLevel by remember { mutableStateOf(false) }

    CafeTable {
        // The ranking sits in the corner, costing the menu no height.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0xCC120B05))
                .border(1.dp, Felt.Brass, CircleShape)
                .clickable(onClick = onRanking)
                .testTag("ranking"),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.EmojiEvents,
                contentDescription = "الترتيب",
                tint = Felt.GoldLit,
            )
        }
        // Under it, the run of days: the day's page again, any time.
        if (onDaily != null) Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 66.dp)
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0xCC120B05))
                .border(1.dp, Felt.Brass, CircleShape)
                .clickable(onClick = onDaily)
                .testTag("daily"),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.LocalFireDepartment,
                contentDescription = "أيامي",
                tint = Color(0xFFFF9F43),
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Smaller phones get a smaller emblem rather than a scrolling menu.
            val roomy = maxHeight > 720.dp
            // One screen, fixed: nothing scrolls. The emblem takes whatever height is left
            // over and shrinks to fit it, so a "back to your room" button or a small phone
            // makes the emblem smaller rather than the menu move.
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              BoxWithConstraints(
                  Modifier.weight(1f).fillMaxWidth(),
                  contentAlignment = Alignment.Center,
              ) {
                val room = maxHeight
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // The emblem is 140 high and the name about 80: shrink the emblem into
                    // what is left, and leave it out when that would make it a crumb.
                    val k = ((room - 84.dp) / 140.dp).coerceAtMost(1f)
                    if (k >= 0.45f) {
                        Box(Modifier.size(200.dp * k, 140.dp * k), contentAlignment = Alignment.Center) {
                            Emblem(Modifier.wrapContentSize(unbounded = true).scale(k))
                        }
                    }
                    // The name shrinks last, and only goes when there is truly no room for it.
                    if (room >= 44.dp) {
                        Text(
                            "طيرة",
                            color = Felt.Brass,
                            fontSize = when {
                                room >= 250.dp && roomy -> 62.sp
                                room >= 90.dp -> 52.sp
                                room >= 64.dp -> 38.sp
                                else -> 28.sp
                            },
                            style = MaterialTheme.typography.displayLarge,
                            maxLines = 1,
                        )
                    }
                    if (roomy && room >= 300.dp) {
                        Text("دومينا عراقية · أربعة · فريقين", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 12.dp)) {

                // Who you are: your picture opens your profile.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Felt.Brass, CircleShape)
                            .clickable(onClick = onProfile)
                            .testTag("profile"),
                        contentAlignment = Alignment.Center,
                    ) { avatar(56.dp) }
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { onNameChange(it.take(16)) },
                        label = { Text("اسمك") },
                        singleLine = true,
                        colors = brassField(),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(14.dp))
                GoldButton("العب ضد البوتات", { pickingLevel = true })
                Spacer(Modifier.height(14.dp))

                // Friends anywhere: the way the game is mostly played.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF120B05).copy(alpha = 0.6f))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("العب ويا جماعتك", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    // Back to your room and a new one share a row, so the way back costs
                    // the menu no height.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (lastRoom != null) {
                            GoldButton("ارجع لـ $lastRoom", { onRejoin(lastRoom) }, Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                        }
                        BrassButton(
                            when {
                                connecting && waking -> "السيرفر يحمى…"
                                connecting -> "يحاول يتصل…"
                                else -> "افتح غرفة"
                            },
                            onHost,
                            modifier = Modifier.weight(1f),
                            enabled = !connecting && hasInternetServer,
                        )
                    }
                    if (connecting && waking) {
                        Text(
                            "إذا محد لعب من فترة، السيرفر يگعد وياخذ تقريباً دقيقة حتى يحمى",
                            color = Felt.Muted,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it.uppercase().filter(Char::isLetterOrDigit).take(4) },
                            label = { Text("كود الغرفة") },
                            singleLine = true,
                            colors = brassField(),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Go,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        BrassButton("ادخل", { onJoin(code) }, enabled = code.length == 4 && !connecting)
                    }

                }

              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The quieter doors.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    SmallLink(if (friendsOnline > 0) "جماعتي ($friendsOnline)" else "جماعتي", onFriends, tag = "friends")
                    Text("·", color = Felt.Muted, modifier = Modifier.padding(horizontal = 2.dp))
                    // Games being played that anyone may watch.
                    SmallLink(if (liveCount > 0) "تفرّج ($liveCount)" else "تفرّج", onLive, tag = "live")
                    Text("·", color = Felt.Muted, modifier = Modifier.padding(horizontal = 2.dp))
                    SmallLink("القوانين", onRules)
                    // A browser can neither host a table nor reach one on the Wi-Fi.
                    if (com.teera.app.AppInfo.HAS_WIFI) {
                        Text("·", color = Felt.Muted, modifier = Modifier.padding(horizontal = 2.dp))
                        SmallLink(
                            if (wifiTables.isEmpty()) "وايفاي" else "وايفاي (${wifiTables.size})",
                            { wifiOpen = true },
                            tag = "wifi",
                        )
                    }
                }
                Credits()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "نسخة ${com.teera.app.AppInfo.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Felt.Muted,
                    )
                    Text("·", color = Felt.Muted, modifier = Modifier.padding(horizontal = 2.dp))
                    SmallLink("شنو الجديد", { changelogOpen = true }, tag = "changelogLink")
                    if (onFeedback != null) {
                        Text("·", color = Felt.Muted, modifier = Modifier.padding(horizontal = 2.dp))
                        SmallLink("بلّغ أو اقترح", { feedbackOpen = true }, tag = "feedbackLink")
                    }
                }
              }
            }
        }
        // The sign-in page, over everything, before the name, the day's page or the lesson.
        if (askToLink) LinkPage(onLinkGoogle, onLinkFacebook, onLinkEmail, onLinkAnswered, linkBusy, onLinkApple)
    }

    if (changelogOpen) ChangelogDialog(onClose = { changelogOpen = false })
    // Nobody plays as "Player": a new player, or one who never changed it, picks a name first.
    if (askToLink) Unit
    else if (needsName(playerName) && !com.teera.app.testMode()) NameDialog(onName = onNameChange)
    else if (daily != null) DailyPage(daily, myId, onDailySeen)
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
    var target by remember { mutableStateOf(com.teera.core.Rules.DEFAULT.target) }
    var teera by remember { mutableStateOf(1) }
    val rules = com.teera.core.Rules.DEFAULT.copy(target = target, teeraLimit = teera)
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("المباراة لـ", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
            ChoiceRow(listOf(151, 201, 251, 301), target, { it.toString() }, "target") { target = it }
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
private fun <T> ChoiceRow(options: List<T>, chosen: T, label: (T) -> String, tag: String, onChoose: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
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

/** Asks for a name before anything else; it cannot be put off. */
@Composable
private fun NameDialog(onName: (String) -> Unit) {
    var typed by remember { mutableStateOf("") }
    val ok = !needsName(typed)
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
            GoldButton(if (ok) "يلا" else "اكتب اسمك", { if (ok) onName(typed.trim()) }, Modifier.testTag("name-ok"))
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
