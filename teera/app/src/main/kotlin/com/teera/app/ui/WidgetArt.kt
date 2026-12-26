package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Messiri
import com.teera.app.ui.theme.Winter
import com.teera.core.Domino
import com.teera.core.Emote

/*
 * Item 28 (Ali, 20 Dec): the home-screen widget that reacts to the player, the way
 * Duolingo's owl does, drawn only with the game's own pieces: the walnut, the felt and its
 * gold frame, the medallion, the bones, the istikan and the «چاي حار» glass, the stickers,
 * the drawn pictures and the dinar. Nothing here is new art: the tea left standing is the
 * same glass without its steam, and «بردا!» is the winter sticker.
 *
 * The same composables draw the designs for Ali, the pictures for the store and, once a
 * design is picked, the picture the phone puts in its widget.
 */

/** How the player stands today: what the widget shows (worked out in core WidgetState.kt). */
typealias WidgetMood = com.teera.core.WidgetFace

/** The three looks offered to Ali. */
enum class WidgetStyle(val label: String) {
    CAFE("أ · الكهوة"),
    FELT("ب · الطاولة"),
    MEDALLION("ج · الوسام"),
}

/** Widget sizes in dp: the iPhone's small and medium (Android's 2×2 and 4×2 are close). */
enum class WidgetSize(val w: Dp, val h: Dp) {
    SMALL(158.dp, 158.dp),
    MEDIUM(338.dp, 158.dp),
}

/** What the app last knew of the player, for the widget. */
data class WidgetNews(
    val mood: WidgetMood,
    val streak: Int = 12,
    val hoursLeft: Int = 4,
    val minutesLeft: Int = 40,
    /** The last seven days, oldest first and today last: true visited, false missed, null today not yet. */
    val week: List<Boolean?> = listOf(true, true, true, true, true, true, null),
    val friends: List<Pair<String, Int>> = listOf("أحمد" to 5, "سارة" to 2),
    val dinars: Int = 150,
    val cups: Int = 3,
    val day: Int = 5,
    val cupName: String = "بطولة الأسبوع",
)

private fun hours(n: Int) = when (n) {
    1 -> "ساعة"
    2 -> "ساعتين"
    in 3..10 -> "$n ساعات"
    else -> "$n ساعة"
}

/** The widget's news from the moment worked out on the phone (core widgetMoment). */
fun widgetNews(m: com.teera.core.WidgetMoment): WidgetNews = WidgetNews(
    mood = m.face,
    streak = m.streak,
    hoursLeft = m.hoursLeft,
    minutesLeft = m.minutesLeft,
    week = m.week,
    friends = m.friends.take(2).map { it.name.take(12) to pictureOf(it.avatar) },
    dinars = m.dinars,
    cups = m.cups,
    day = m.day,
    cupName = m.cupName.ifBlank { "بطولة الأسبوع" },
)

/** A player's drawn picture ("p:3") for the widget; a photo or none shows the first, the rosette. */
fun pictureOf(avatar: String): Int =
    avatar.removePrefix("p:").toIntOrNull()?.takeIf { avatar.startsWith("p:") && it in PRESET_AVATARS.indices } ?: 0

/** The look from the admin page's word for it. */
fun widgetStyleOf(look: String): WidgetStyle = when (look) {
    com.teera.core.WidgetLooks.FELT -> WidgetStyle.FELT
    com.teera.core.WidgetLooks.MEDALLION -> WidgetStyle.MEDALLION
    else -> WidgetStyle.CAFE
}

/** Heading, line and the main button's words for each mood. */
fun widgetWords(n: WidgetNews): Triple<String, String, String> = when (n.mood) {
    WidgetMood.READY -> Triple("الطاولة جاهزة", if (n.streak > 0) "🔥 ${n.streak} يوم ورا يوم" else "ابدأ سلسلتك اليوم 🔥", "العب")
    WidgetMood.PLAYED -> Triple("سلسلتك محفوظة اليوم", "🔥 ${n.streak} يوم · نشوفك باچر", "العب")
    WidgetMood.EVENING -> Triple("سلسلتك (${n.streak} يوم) بخطر 🔥", "باقي ${hours(n.hoursLeft)} · افتحها وتنحفظ", "احفظها")
    WidgetMood.LAST_HOUR -> Triple("آخر ساعة!", "باقي ${n.minutesLeft} دقيقة على ${n.streak} يوم", "العب هسه")
    WidgetMood.FROZEN -> Triple("❄️ التجميد حفظ سلسلتك", "العب اليوم حتى تكمل ${n.streak} يوم", "العب")
    WidgetMood.LOST -> Triple("انقطعت السلسلة", "ابدأ سلسلة جديدة اليوم", "ابدأ هسه")
    WidgetMood.WON -> Triple("فزت! ملك الطاولة", "🪙 +${n.dinars} · 🏆 ${n.cups} هالأسبوع", "شارك")
    WidgetMood.CUP -> Triple("فزت بالكأس! 🏆", "${n.cupName} · 🪙 +${n.dinars}", "شارك")
    WidgetMood.FRIENDS -> Triple("${n.friends.joinToString(" و") { it.first }} يلعبون هسه", "انضم لطاولتهم", "انضم")
    WidgetMood.GIFT -> Triple("هديتك اليومية تنتظرك", "اليوم ${n.day} · 🪙 ${n.dinars}", "استلمها")
}

/** Shorter heading and line for the small widget, so nothing is cut. */
fun widgetWordsShort(n: WidgetNews): Pair<String, String> = when (n.mood) {
    WidgetMood.READY -> "الطاولة جاهزة" to if (n.streak > 0) "🔥 ${n.streak} يوم" else "ابدأ سلسلتك 🔥"
    WidgetMood.PLAYED -> "سلسلتك محفوظة" to "🔥 ${n.streak} يوم"
    WidgetMood.EVENING -> "سلسلتك بخطر 🔥" to "باقي ${hours(n.hoursLeft)}"
    WidgetMood.LAST_HOUR -> "آخر ساعة!" to "باقي ${n.minutesLeft} دقيقة"
    WidgetMood.FROZEN -> "❄️ التجميد حفظها" to "العب اليوم"
    WidgetMood.LOST -> "انقطعت السلسلة" to "ابدأ من جديد"
    WidgetMood.WON -> "فزت! ملك الطاولة" to "🪙 +${n.dinars}"
    WidgetMood.CUP -> "فزت بالكأس! 🏆" to "🪙 +${n.dinars}"
    WidgetMood.FRIENDS -> "أصحابك يلعبون" to n.friends.joinToString(" و") { it.first }
    WidgetMood.GIFT -> "هديتك تنتظرك" to "اليوم ${n.day} · 🪙 ${n.dinars}"
}

/** The colour that carries the mood: gold when all is well, amber, then the game's red. */
fun widgetAccent(mood: WidgetMood): Color = when (mood) {
    WidgetMood.READY, WidgetMood.PLAYED, WidgetMood.GIFT -> Felt.GoldLit
    WidgetMood.EVENING -> Home3.GoldMid
    WidgetMood.LAST_HOUR -> Felt.Behind
    WidgetMood.FROZEN -> Winter.Ice
    WidgetMood.LOST -> Felt.Muted
    WidgetMood.WON, WidgetMood.CUP -> Home3.GoldTop
    WidgetMood.FRIENDS -> Home3.Online
}

// -- the widget -----------------------------------------------------------------------

/** One widget, in [style] and [size], for [news]: the same drawing the phone puts on its home screen. */
@Composable
fun TeeraWidgetFace(style: WidgetStyle, size: WidgetSize, news: WidgetNews, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size.w, size.h)) { drawTeeraWidget(style, news, measurer) }
}

/** The friend's widget (extra 4), as the phone draws it. */
@Composable
fun FriendWidgetFace(friend: WidgetFriend, size: WidgetSize, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size.w, size.h)) { drawFriendWidget(friend, measurer) }
}

@Composable
private fun WText(text: String, size: TextUnit, color: Color, bold: Boolean = false, lines: Int = 1, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = color, fontSize = size, fontFamily = Messiri,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis, lineHeight = size * 1.3f,
    )
}

// -- the first-open ask -------------------------------------------------------------------

/** The ask on show: the dinars it gives, the look shown, and whether the steps by hand are up. */
data class WidgetAsk(val reward: Int, val look: String, val iphone: Boolean, val showSteps: Boolean = iphone)

/** Set by the view model when the ask is due (GameViewModel.considerWidgetAsk); the menu shows it. */
object WidgetAskNow {
    var ask: WidgetAsk? by mutableStateOf(null)
    var onAdd: () -> Unit = {}
    var onLater: () -> Unit = { ask = null }
}

private val IPHONE_STEPS = listOf("اضغط مطوّل على مكان فاضي بالشاشة", "اضغط + فوق، يم الزاوية", "دوّر على طيرة واختار الحجم")
private val ANDROID_STEPS = listOf("اضغط مطوّل على مكان فاضي بالشاشة", "اختار «الودجت» (Widgets)", "دوّر على طيرة واسحبها للشاشة")

/** The ask as a sheet from the bottom over the menu, as the theme picker opens. */
@Composable
fun WidgetAskDialog(ask: WidgetAsk) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { WidgetAskNow.onLater() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            WidgetAskSheet(
                widgetStyleOf(ask.look), ask.reward,
                steps = if (ask.showSteps) (if (ask.iphone) IPHONE_STEPS else ANDROID_STEPS) else null,
                button = if (ask.showSteps) "تمام، راح أضيفها" else "ضيفها هسه",
                onAdd = { WidgetAskNow.onAdd() }, onLater = { WidgetAskNow.onLater() },
            )
        }
    }
}

/**
 * On first open (Ali, 20 Dec): ask the player to put the widget on the home screen, with
 * the dinars it gives once. On Android the button asks the launcher to place it; the
 * iPhone has no such call, so it shows the three steps and pays when the widget appears.
 */
@Composable
fun WidgetAskSheet(
    style: WidgetStyle,
    reward: Int,
    steps: List<String>?,
    button: String,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit = {},
    onLater: () -> Unit = {},
) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2E1E10), Color(0xFF140C06))))
            .border(1.5.dp, Home3.Edge, shape)
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF6B5333)))
        Spacer(Modifier.height(14.dp))
        WText("حط طيرة على شاشتك", 22.sp, Felt.Parchment, bold = true)
        WText("سلسلتك وأصحابك ودورك، بلمحة", 14.sp, Home3.Cream, lines = 2)
        Spacer(Modifier.height(14.dp))
        // The real widget, made to fit the sheet's width on the smallest phones.
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val k = minOf(1f, maxWidth / WidgetSize.MEDIUM.w)
            Box(Modifier.size(WidgetSize.MEDIUM.w * k, WidgetSize.MEDIUM.h * k), contentAlignment = Alignment.Center) {
                TeeraWidgetFace(style, WidgetSize.MEDIUM, WidgetNews(WidgetMood.READY), Modifier.requiredSize(WidgetSize.MEDIUM.w, WidgetSize.MEDIUM.h).graphicsScale(k))
            }
        }
        if (reward > 0) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DinarCoin(Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                WText("+$reward دينار، مرة وحدة، أول ما تنضاف", 15.sp, Home3.GoldTop, bold = true)
            }
        }
        if (steps != null) {
            Spacer(Modifier.height(10.dp))
            steps.forEachIndexed { i, step ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Home3.disc), contentAlignment = Alignment.Center) {
                        WText("${i + 1}", 13.sp, Home3.GoldInk, bold = true)
                    }
                    Spacer(Modifier.width(10.dp))
                    WText(step, 14.sp, Felt.Parchment)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GoldSlab(Modifier.fillMaxWidth().height(52.dp).testTag("widgetAskAdd"), onClick = onAdd) {
            WText(button, 17.sp, Home3.GoldInk, bold = true)
        }
        Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onLater).padding(horizontal = 16.dp, vertical = 6.dp).testTag("widgetAskLater")) {
            WText("بعدين", 15.sp, Felt.Muted)
        }
    }
}

/** Draws at a smaller scale without changing the layout's own size. */
private fun Modifier.graphicsScale(s: Float): Modifier = this.graphicsLayer(scaleX = s, scaleY = s)
