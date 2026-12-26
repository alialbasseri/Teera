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

/** How the player stands today: what the widget shows. */
enum class WidgetMood { READY, PLAYED, EVENING, LAST_HOUR, FROZEN, LOST, WON, FRIENDS, GIFT }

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
    /** This week, Saturday first: true played, false missed, null not yet (today included). */
    val week: List<Boolean?> = listOf(true, true, true, true, true, null, null),
    val friends: List<Pair<String, Int>> = listOf("أحمد" to 5, "سارة" to 2),
    val dinars: Int = 150,
    val cups: Int = 3,
    val day: Int = 5,
)

private fun hours(n: Int) = when (n) {
    1 -> "ساعة"
    2 -> "ساعتين"
    in 3..10 -> "$n ساعات"
    else -> "$n ساعة"
}

/** Heading, line and the main button's words for each mood. */
fun widgetWords(n: WidgetNews): Triple<String, String, String> = when (n.mood) {
    WidgetMood.READY -> Triple("الطاولة جاهزة", "🔥 ${n.streak} يوم ورا يوم", "العب")
    WidgetMood.PLAYED -> Triple("سلسلتك محفوظة اليوم", "🔥 ${n.streak} يوم · نشوفك باچر", "العب")
    WidgetMood.EVENING -> Triple("سلسلتك (${n.streak} يوم) بخطر 🔥", "باقي ${hours(n.hoursLeft)} · لعبة وحدة تكفي", "احفظها")
    WidgetMood.LAST_HOUR -> Triple("آخر ساعة!", "باقي ${n.minutesLeft} دقيقة على ${n.streak} يوم", "العب هسه")
    WidgetMood.FROZEN -> Triple("❄️ التجميد حفظ سلسلتك", "العب اليوم حتى تكمل ${n.streak} يوم", "العب")
    WidgetMood.LOST -> Triple("انقطعت السلسلة", "ابدأ سلسلة جديدة اليوم", "ابدأ هسه")
    WidgetMood.WON -> Triple("فزت! ملك الطاولة", "🪙 +${n.dinars} · 🏆 ${n.cups} هالأسبوع", "شارك")
    WidgetMood.FRIENDS -> Triple("${n.friends.joinToString(" و") { it.first }} يلعبون هسه", "انضم لطاولتهم", "انضم")
    WidgetMood.GIFT -> Triple("هديتك اليومية تنتظرك", "اليوم ${n.day} · 🪙 ${n.dinars}", "استلمها")
}

/** Shorter heading and line for the small widget, so nothing is cut. */
fun widgetWordsShort(n: WidgetNews): Pair<String, String> = when (n.mood) {
    WidgetMood.READY -> "الطاولة جاهزة" to "🔥 ${n.streak} يوم"
    WidgetMood.PLAYED -> "سلسلتك محفوظة" to "🔥 ${n.streak} يوم"
    WidgetMood.EVENING -> "سلسلتك بخطر 🔥" to "باقي ${hours(n.hoursLeft)}"
    WidgetMood.LAST_HOUR -> "آخر ساعة!" to "باقي ${n.minutesLeft} دقيقة"
    WidgetMood.FROZEN -> "❄️ التجميد حفظها" to "العب اليوم"
    WidgetMood.LOST -> "انقطعت السلسلة" to "ابدأ من جديد"
    WidgetMood.WON -> "فزت! ملك الطاولة" to "🪙 +${n.dinars}"
    WidgetMood.FRIENDS -> "${n.friends.joinToString(" و") { it.first }} يلعبون" to "انضم لهم"
    WidgetMood.GIFT -> "هديتك تنتظرك" to "اليوم ${n.day} · 🪙 ${n.dinars}"
}

/** The colour that carries the mood: gold when all is well, amber, then the game's red. */
fun widgetAccent(mood: WidgetMood): Color = when (mood) {
    WidgetMood.READY, WidgetMood.PLAYED, WidgetMood.GIFT -> Felt.GoldLit
    WidgetMood.EVENING -> Home3.GoldMid
    WidgetMood.LAST_HOUR -> Felt.Behind
    WidgetMood.FROZEN -> Winter.Ice
    WidgetMood.LOST -> Felt.Muted
    WidgetMood.WON -> Home3.GoldTop
    WidgetMood.FRIENDS -> Home3.Online
}

// -- the picture that carries the mood ----------------------------------------------

/** For look A: the tea, the bones, the stickers and the pictures, by mood. */
@Composable
fun WidgetMoodArt(news: WidgetNews, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        when (news.mood) {
            WidgetMood.READY -> Canvas(Modifier.fillMaxSize()) { drawTeaGlass(this.size.minDimension / 80f, steam = true) }
            WidgetMood.EVENING -> Canvas(Modifier.fillMaxSize()) { drawTeaGlass(this.size.minDimension / 80f, steam = false) }
            WidgetMood.LAST_HOUR -> StickerArt(Emote.STK_COLD, Modifier.fillMaxSize())
            WidgetMood.PLAYED -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DominoTile(Domino(6, 6), Modifier.size(size * 0.3f, size * 0.6f).offset(x = size * 0.12f).rotate(-10f))
                DominoTile(Domino(5, 6), Modifier.size(size * 0.3f, size * 0.6f).offset(x = -size * 0.14f).rotate(8f))
            }
            WidgetMood.FROZEN -> Text("❄️", fontSize = (size.value * 0.55f).sp)
            WidgetMood.LOST -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DominoTile(null, Modifier.size(size * 0.26f, size * 0.52f).offset(x = size * 0.22f, y = size * 0.08f).rotate(78f), faceUp = false)
                DominoTile(null, Modifier.size(size * 0.26f, size * 0.52f).offset(x = -size * 0.2f, y = size * 0.12f).rotate(-70f), faceUp = false)
                DominoTile(null, Modifier.size(size * 0.26f, size * 0.52f).offset(y = -size * 0.08f).rotate(-6f), faceUp = false)
            }
            WidgetMood.WON -> StickerArt(Emote.STK_CROWN, Modifier.fillMaxSize())
            WidgetMood.GIFT -> StickerArt(Emote.STK_GIFT, Modifier.fillMaxSize())
            WidgetMood.FRIENDS -> Box(Modifier.fillMaxSize()) {
                news.friends.take(2).forEachIndexed { i, (_, picture) ->
                    val d = size * 0.6f
                    Box(
                        Modifier.align(if (i == 0) Alignment.TopEnd else Alignment.BottomStart).size(d),
                    ) {
                        Box(Modifier.fillMaxSize().clip(CircleShape).border(2.dp, Home3.Edge, CircleShape)) {
                            PresetAvatar(picture, Modifier.fillMaxSize())
                        }
                        Box(
                            Modifier.align(if (i == 0) Alignment.BottomEnd else Alignment.BottomStart).size(d * 0.26f).clip(CircleShape)
                                .background(Home3.Online).border(2.dp, Color(0xFF150D06), CircleShape),
                        )
                    }
                }
            }
        }
    }
}

// -- the backgrounds ------------------------------------------------------------------

private val CardShape = RoundedCornerShape(22.dp)

/** Look A's ground: walnut with its grain and the café lamp warm on it. */
@Composable
private fun CafeGround(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().clip(CardShape).border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), CardShape)) {
        WalnutSurface()
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0x4DFFC46B), Color(0x14FFC46B), Color.Transparent), center = Offset(size.width * 0.75f, size.height * 0.2f), radius = size.maxDimension * 0.7f))
        }
        content()
    }
}

/** The felt colours the game has (Theme.kt FeltStyle and Winter), picked by mood for look B. */
private fun feltFor(mood: WidgetMood): Triple<Color, Color, Color> = when (mood) {
    WidgetMood.LAST_HOUR -> Triple(Color(0xFF2E0A0E), Color(0xFF5A1620), Color(0xFF7E2430))
    WidgetMood.FROZEN -> Triple(Winter.FeltDeep, Winter.Felt, Winter.FeltLight)
    WidgetMood.LOST -> Triple(Color(0xFF0B0B0C), Color(0xFF1C1C1F), Color(0xFF2E2E33))
    else -> Triple(Color(0xFF07301C), Color(0xFF0F4A2A), Color(0xFF1A6B3C))
}

/** Look B's ground: the felt in its gold frame with the weave across it. */
@Composable
private fun FeltGround(mood: WidgetMood, content: @Composable BoxScope.() -> Unit) {
    val (deep, table, light) = feltFor(mood)
    Box(Modifier.fillMaxSize().clip(CardShape)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(light, table, deep), center = Offset(size.width * 0.5f, size.height * 0.4f), radius = size.maxDimension * 0.75f))
            drawWeave()
            drawFrame(6.dp.toPx())
        }
        content()
    }
}

/** Look C's ground: the dark card edged in gold that the profile strip uses. */
@Composable
private fun MedallionGround(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().clip(CardShape).background(Home3.card).border(1.dp, Home3.GoldDeep, CardShape), content = content)
}

// -- pieces -------------------------------------------------------------------------------

@Composable
private fun WText(text: String, size: TextUnit, color: Color, bold: Boolean = false, lines: Int = 1, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = color, fontSize = size, fontFamily = Messiri,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis, lineHeight = size * 1.3f,
    )
}

/** The widget's buttons: the gold slab for the main act and a quiet walnut one beside it. */
@Composable
private fun WidgetButtons(main: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GoldSlab(Modifier.weight(1f).height(38.dp), corner = 12.dp, onClick = {}) {
            WText(main, 14.sp, Home3.GoldInk, bold = true)
        }
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.weight(1f).height(33.dp).clip(shape).background(Color(0x991E1309)).border(1.dp, Felt.Brass.copy(alpha = 0.6f), shape),
            contentAlignment = Alignment.Center,
        ) { WText("ويا ناس", 14.sp, Felt.GoldLit, bold = true) }
    }
}

/** The name, small, as the widget's signature. */
@Composable
private fun SmallName(modifier: Modifier = Modifier) {
    Box(modifier) { GoldLogo(18.sp) }
}

/**
 * Look B's chain for the week: one bone a day, each matching the one before as on the
 * table (0-1, 1-2, 2-3 …). A day missed is a bone face down; today, not yet played, is
 * the place for the next bone, outlined in the mood's colour.
 */
@Composable
private fun WeekChain(news: WidgetNews, tileW: Dp, modifier: Modifier = Modifier) {
    val accent = widgetAccent(news.mood)
    val today = news.week.indexOfFirst { it == null }.takeIf { it >= 0 && news.mood != WidgetMood.PLAYED } ?: -1
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        news.week.forEachIndexed { i, day ->
            val mod = Modifier.size(tileW, tileW / 2)
            when {
                news.mood == WidgetMood.LOST && day != null -> DominoTile(null, mod, vertical = false, faceUp = false)
                day == true || (news.mood == WidgetMood.PLAYED && i == news.week.indexOfFirst { it == null }) ->
                    DominoTile(Domino(minOf(i, 6), minOf(i + 1, 6)), mod, vertical = false)
                day == false -> DominoTile(null, mod, vertical = false, faceUp = false)
                i == today -> Canvas(mod) {
                    drawRoundRect(
                        accent, cornerRadius = CornerRadius(size.height * 0.17f),
                        style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                    )
                }
                else -> Canvas(mod) {
                    drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = CornerRadius(size.height * 0.17f))
                }
            }
        }
    }
}

/**
 * Look C: the medallion with the day running round it in a ring, full gold when the day is
 * played, the hours left shrinking towards midnight in amber, then red.
 */
@Composable
private fun RingedMedallion(news: WidgetNews, size: Dp) {
    val left = when (news.mood) {
        WidgetMood.PLAYED, WidgetMood.WON, WidgetMood.GIFT, WidgetMood.FRIENDS, WidgetMood.READY -> 1f
        WidgetMood.EVENING -> news.hoursLeft / 24f + 0.05f
        WidgetMood.LAST_HOUR -> 0.05f
        WidgetMood.FROZEN -> 1f
        WidgetMood.LOST -> 0f
    }
    val ring = when (news.mood) {
        WidgetMood.LAST_HOUR -> Felt.Danger
        WidgetMood.EVENING -> Home3.GoldMid
        WidgetMood.FROZEN -> Winter.Ice
        else -> Home3.GoldTop
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.minDimension * 0.06f
            drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, topLeft = Offset(w / 2, w / 2), size = Size(this.size.width - w, this.size.height - w), style = Stroke(w))
            if (left > 0f) drawArc(ring, -90f, -360f * left, false, topLeft = Offset(w / 2, w / 2), size = Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        RosetteMedallion(size * 0.8f, Modifier.alpha(if (news.mood == WidgetMood.LOST) 0.45f else 1f))
    }
}

// -- the widget -----------------------------------------------------------------------

/** One widget, in [style] and [size], for [news]. Fills the box it is given. */
@Composable
fun TeeraWidgetFace(style: WidgetStyle, size: WidgetSize, news: WidgetNews, modifier: Modifier = Modifier) {
    val (title, line, main) = widgetWords(news)
    val (short, shortLine) = widgetWordsShort(news)
    val accent = widgetAccent(news.mood)
    Box(modifier.size(size.w, size.h)) {
        when (style) {
            WidgetStyle.CAFE -> CafeGround {
                if (size == WidgetSize.MEDIUM) {
                    Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        WidgetMoodArt(news, 96.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            SmallName()
                            WText(title, 16.sp, accent, bold = true)
                            WText(line, 13.sp, Home3.Cream)
                            Spacer(Modifier.height(8.dp))
                            WidgetButtons(main)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            WidgetMoodArt(news, 64.dp)
                            Spacer(Modifier.weight(1f))
                            SmallName()
                        }
                        Spacer(Modifier.weight(1f))
                        WText(short, 15.sp, accent, bold = true)
                        WText(shortLine, 13.sp, Home3.Cream)
                    }
                }
            }
            WidgetStyle.FELT -> FeltGround(news.mood) {
                if (size == WidgetSize.MEDIUM) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                WText(title, 16.sp, accent, bold = true)
                                WText(line, 13.sp, Felt.Parchment.copy(alpha = 0.9f))
                            }
                            SmallName()
                        }
                        Spacer(Modifier.weight(1f))
                        WeekChain(news, 38.dp)
                        Spacer(Modifier.height(10.dp))
                        WidgetButtons(main)
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
                        SmallName()
                        Spacer(Modifier.weight(1f))
                        WText(short, 15.sp, accent, bold = true)
                        WText(shortLine, 13.sp, Felt.Parchment.copy(alpha = 0.9f))
                        Spacer(Modifier.height(8.dp))
                        WeekChain(news.copy(week = news.week.drop(3)), 26.dp)
                    }
                }
            }
            WidgetStyle.MEDALLION -> MedallionGround {
                if (size == WidgetSize.MEDIUM) {
                    Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RingedMedallion(news, 100.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            SmallName()
                            WText(title, 16.sp, accent, bold = true)
                            WText(line, 13.sp, Home3.Cream)
                            Spacer(Modifier.height(8.dp))
                            WidgetButtons(main)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        RingedMedallion(news, 78.dp)
                        Spacer(Modifier.weight(1f))
                        WText(short, 15.sp, accent, bold = true)
                        WText(shortLine, 13.sp, Home3.Cream)
                    }
                }
            }
        }
    }
}

// -- the first-open ask -------------------------------------------------------------------

/**
 * On first open (Ali, 20 Dec): ask the player to put the widget on the home screen, with
 * the dinars it gives once. On Android the button asks the launcher to place it; the
 * iPhone has no such call, so it shows the three steps and pays when the widget appears.
 */
@Composable
fun WidgetAskSheet(style: WidgetStyle, reward: Int, iphone: Boolean, modifier: Modifier = Modifier) {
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
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DinarCoin(Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            WText("+$reward دينار، مرة وحدة، أول ما تنضاف", 15.sp, Home3.GoldTop, bold = true)
        }
        if (iphone) {
            Spacer(Modifier.height(10.dp))
            listOf("اضغط مطوّل على مكان فاضي بالشاشة", "اضغط + فوق، يم الزاوية", "دوّر على طيرة واختار الحجم").forEachIndexed { i, step ->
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
        GoldSlab(Modifier.fillMaxWidth().height(52.dp), onClick = {}) {
            WText(if (iphone) "تمام، راح أضيفها" else "ضيفها هسه", 17.sp, Home3.GoldInk, bold = true)
        }
        WText("بعدين", 15.sp, Felt.Muted, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Draws at a smaller scale without changing the layout's own size. */
private fun Modifier.graphicsScale(s: Float): Modifier = this.graphicsLayer(scaleX = s, scaleY = s)
