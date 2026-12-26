package com.teera.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.GoldDisc
import com.teera.app.ui.GoldSlab
import com.teera.app.ui.Home3
import com.teera.app.ui.RosetteMedallion
import com.teera.app.ui.Text
import com.teera.app.ui.WalnutSurface
import com.teera.app.ui.drawAssyrianRosette
import com.teera.app.ui.drawRosette
import com.teera.app.ui.goldCard
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.FeltStyle
import com.teera.app.ui.theme.TeeraTheme
import com.teera.app.ui.theme.Winter
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 31, samples only (not in the game): three ways a journey of Iraqi city themes could look,
 * put together from nothing but the game's own pieces (the walnut, the medallion, the two
 * rosettes, the gold slab and cards, the felts the store already sells, the theme card's lock),
 * for Ali to pick from before anything is built. No new art: a city's own picture is a later step.
 * gradlew :desktop:test --tests '*CitySamplesRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class CitySamplesRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** A city of the journey: its name, a few words, the felt it lays (one the store already has). */
    private class City(val name: String, val sub: String, val felt: FeltStyle)

    private val cities = listOf(
        City("بغداد", "الگهوة والدجلة", FeltStyle.GREEN),
        City("بابل", "باب عشتار", FeltStyle.LAPIS),
        City("نينوى", "الثيران المجنحة", FeltStyle.ROYAL),
        City("أربيل", "القلعة", FeltStyle.EMERALD),
        City("البصرة", "الشناشيل وشط العرب", FeltStyle.TURQUOISE),
        City("الأهوار", "المضيف والقصب", FeltStyle.OLIVE),
        City("سامراء", "الملوية", FeltStyle.RED),
        City("السليمانية", "الجبل", FeltStyle.BLACK),
    )

    private val sizes = listOf("iphone-15" to (393 to 852), "ali-realme" to (356 to 690))

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    @Test
    fun samples() {
        if (out == null) return
        com.teera.app.ui.Lang.set(com.teera.app.ui.Language.AR)
        val pages = listOf("A-road", "B-build", "C-passport", "D-picker")
        for ((name, size) in sizes) for (page in pages) {
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                WalnutSurface(Modifier.fillMaxSize())
                                when (page) {
                                    "A-road" -> RoadSample()
                                    "B-build" -> BuildSample()
                                    "C-passport" -> PassportSample()
                                    else -> PickerSample()
                                }
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(600)
                shot("sample-$page-$name")
            }
        }
    }

    // -- shared pieces --------------------------------------------------------------------

    @Composable
    private fun Title(title: String, line: String) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Felt.GoldLit, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(line, color = Home3.Cream, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }

    /** A swatch of a felt, as the store draws its felts. */
    @Composable
    private fun FeltSwatch(felt: FeltStyle, size: Dp, locked: Boolean = false) {
        Box(
            Modifier.size(size).background(Brush.radialGradient(listOf(felt.light, felt.table, felt.deep)), RoundedCornerShape(size * 0.2f))
                .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(size * 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) { drawRosette(Offset(this.size.width / 2, this.size.height / 2), this.size.minDimension * 0.3f, if (locked) 0.35f else 0.9f) }
            if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, tint = Winter.Corner, modifier = Modifier.size(size * 0.4f))
        }
    }

    /** The medallion as the home draws it; a city still ahead is the same under the theme card's veil and lock. */
    @Composable
    private fun Stop(size: Dp, locked: Boolean) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            RosetteMedallion(size)
            if (locked) {
                Box(Modifier.size(size).background(Color.Black.copy(alpha = 0.45f), CircleShape))
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Winter.Corner, modifier = Modifier.size(size * 0.32f))
            }
        }
    }

    @Composable
    private fun Dots(count: Int, lit: Int) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { i -> Box(Modifier.size(if (i == lit) 18.dp else 5.dp, 5.dp).background(if (i == lit) Winter.Corner else Color(0xFF6B5333), RoundedCornerShape(3.dp))) }
            Spacer(Modifier.width(6.dp))
            Text("اسحب للباقي", color = Color(0xFFBFA67A), fontSize = 11.sp)
        }
    }

    // -- A: the road of cities, like the winter's road of prizes ---------------------------

    @Composable
    private fun RoadSample() {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
            val roomy = maxHeight > 760.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (roomy) 18.dp else 10.dp)) {
                Title("رحلة طيرة بالعراق", "كل كم كاس تربحها توصل مدينة جديدة، وتفتحلك ثيمها")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("وصلت بابل", color = Felt.Parchment, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("🏆 42 كاس · نينوى بـ 60", color = Color(0xFFFFE9A8), fontSize = 13.sp)
                }
                // Three stops a page, joined by the road; the rest slide in sideways.
                val stop = if (roomy) 96.dp else 80.dp
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                  Box(Modifier.fillMaxWidth()) {
                    Canvas(Modifier.matchParentSize()) {
                        val y = stop.toPx() / 2
                        drawLine(Felt.Brass.copy(alpha = 0.7f), Offset(size.width * 0.12f, y), Offset(size.width * 0.88f, y), 3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f)))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        cities.take(3).forEachIndexed { i, city ->
                            Column(Modifier.width(104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Stop(stop, locked = i == 2)
                                Text(city.name, color = Felt.Parchment, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(city.sub, color = Color(0xFFBFA67A), fontSize = 11.sp, maxLines = 1)
                                FeltSwatch(city.felt, if (roomy) 56.dp else 46.dp, locked = i == 2)
                                when (i) {
                                    0 -> Text("✓ ثيمها عندك", color = Color(0xFF5FD07A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    1 -> Text("✓ وصلتها هسه", color = Felt.GoldLit, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    else -> Text("🔒 بعد 18 كاس", color = Home3.Cream, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                  }
                }
                Dots(4, 0)
                GoldSlab(Modifier.fillMaxWidth().height(58.dp), onClick = {}) {
                    Text("العب وكمّل الرحلة", color = Home3.GoldInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // -- B: build the city's sights with stars, like Royal Match's areas -------------------

    @Composable
    private fun BuildSample() {
        val sights = listOf("باب عشتار" to true, "شارع الموكب" to true, "أسد بابل" to true, "الجنائن" to false, "الزقورة" to false, "قصر نبوخذ نصر" to false)
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
            val roomy = maxHeight > 760.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (roomy) 16.dp else 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stop(if (roomy) 72.dp else 60.dp, locked = false)
                    Column(Modifier.weight(1f)) {
                        Text("ابني بابل", color = Felt.GoldLit, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("كل فوز نجمة، والنجوم تبني المدينة", color = Home3.Cream, fontSize = 13.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("3 من 6 معالم", color = Felt.Parchment, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("⭐ عندك 14", color = Color(0xFFFFE9A8), fontSize = 13.sp)
                }
                // Two rows of three: a built sight wears the gold disc's tick, the rest their price.
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sights.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (sight, built) ->
                                Column(
                                    Modifier.weight(1f).fillMaxSize().goldCard(RoundedCornerShape(16.dp)).padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    Box(Modifier.size(if (roomy) 64.dp else 48.dp), contentAlignment = Alignment.Center) {
                                        Canvas(Modifier.fillMaxSize()) {
                                            drawRosette(Offset(size.width / 2, size.height / 2), size.minDimension * 0.46f, if (built) 1f else 0.3f)
                                        }
                                        if (built) Box(Modifier.align(Alignment.BottomEnd)) { GoldDisc(Icons.Rounded.Check, 22.dp) }
                                    }
                                    Text(sight, color = Felt.Parchment, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 14.sp)
                                    if (built) Text("✓ انبنى", color = Color(0xFF5FD07A), fontSize = 11.sp)
                                    else Box(Modifier.background(Home3.gold, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                        Text("⭐ 10", color = Home3.GoldInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                Text("تكمّل الستة: ثيم بابل إلك، وصندوق، ونينوى تنفتح", color = Home3.Cream, fontSize = 13.sp, textAlign = TextAlign.Center)
                GoldSlab(Modifier.fillMaxWidth().height(58.dp), onClick = {}) {
                    Text("ابني «الجنائن» بـ 10 ⭐", color = Home3.GoldInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // -- C: a passport of stamps, in any order, like a stamp rally -------------------------

    @Composable
    private fun PassportSample() {
        val stamped = setOf(0, 1, 3)
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
            val roomy = maxHeight > 760.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (roomy) 16.dp else 10.dp)) {
                Title("جواز طيرة", "اختار أي مدينة، العب بيها 5 لعبات وتنختم، وثيمها يصير إلك")
                Text("ختمت 3 من 8 مدن", color = Felt.Parchment, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Column(
                    Modifier.fillMaxWidth().weight(1f).goldCard(RoundedCornerShape(20.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    cities.chunked(4).forEachIndexed { r, row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEachIndexed { c, city ->
                                val i = r * 4 + c
                                val on = i in stamped
                                Column(Modifier.width(74.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    val d = if (roomy) 66.dp else 54.dp
                                    Canvas(Modifier.size(d)) {
                                        val ctr = Offset(size.width / 2, size.height / 2)
                                        val rr = size.minDimension / 2
                                        if (on) {
                                            drawCircle(Brush.radialGradient(listOf(city.felt.light, city.felt.table, city.felt.deep), ctr, rr), rr * 0.96f, ctr)
                                            drawCircle(Home3.gold, rr * 0.96f, ctr, style = Stroke(rr * 0.07f))
                                            drawAssyrianRosette(ctr, rr * 0.66f)
                                        } else {
                                            drawCircle(Felt.Brass.copy(alpha = 0.55f), rr * 0.94f, ctr,
                                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f))))
                                            drawRosette(ctr, rr * 0.5f, 0.25f)
                                        }
                                    }
                                    Text(city.name, color = if (on) Felt.Parchment else Felt.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(if (on) "✓ مختومة" else if (i == 2) "2 من 5" else "5 لعبات", color = if (on) Color(0xFF5FD07A) else Home3.Cream, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                GoldSlab(Modifier.fillMaxWidth().height(58.dp), onClick = {}) {
                    Text("العب بنينوى (2 من 5)", color = Home3.GoldInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // -- D: the theme picker once the cities come, its cards as the game draws them --------

    @Composable
    private fun PickerSample() {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.BottomCenter) {
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF2E1E10), Color(0xFF140C06))), shape)
                    .border(1.5.dp, Home3.Edge, shape).padding(bottom = 22.dp),
            ) {
                Box(Modifier.padding(top = 10.dp).size(44.dp, 5.dp).background(Color(0xFF6B5333), RoundedCornerShape(3.dp)).align(Alignment.CenterHorizontally))
                Text("اختار الثيم", color = Felt.Parchment, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
                Text("ثيمات المدن: تنفتح بالرحلة، أو بالدنانير", color = Color(0xFFBFA67A), fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 20.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(top = 16.dp, start = 20.dp, end = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(cities[1] to 0, cities[2] to 1, cities[3] to 2).forEach { (city, state) -> CityCard(city, state) }
                }
                Spacer(Modifier.height(16.dp))
                Dots(10, 2)
            }
        }
    }

    /** A theme card as Winter.kt draws one: the look's small picture (wall, medallion, table), name, line, button. */
    @Composable
    private fun CityCard(city: City, state: Int) {
        val locked = state == 2
        Column(
            Modifier.width(150.dp).background(Brush.verticalGradient(listOf(Color(0xFF3A2614), Color(0xFF1E1309))), RoundedCornerShape(18.dp))
                .border(1.5.dp, if (state == 0) Color(0xFFFFD36B) else if (locked) Color(0xFF6B5333) else Home3.Edge, RoundedCornerShape(18.dp)).padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(156.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Brush.verticalGradient(listOf(city.felt.deep, Color.Black)))
                    val c = Offset(size.width / 2, size.height * 0.25f)
                    drawCircle(Home3.Lapis, size.width * 0.17f, c)
                    drawCircle(Winter.Corner, size.width * 0.17f, c, style = Stroke(1.5.dp.toPx()))
                    drawAssyrianRosette(c, size.width * 0.14f)
                    val tw = size.width * 0.66f
                    val th = size.height * 0.36f
                    val top = Offset((size.width - tw) / 2, size.height * 0.52f)
                    drawRoundRect(Home3.Edge, top - Offset(4f, 4f), Size(tw + 8f, th + 8f), CornerRadius(10f))
                    drawRoundRect(city.felt.table, top, Size(tw, th), CornerRadius(8f))
                    repeat(3) { i -> drawRoundRect(Color(0xFFF7F0E1), top + Offset(tw * (0.22f + i * 0.2f), th * 0.3f), Size(tw * 0.14f, th * 0.42f), CornerRadius(3f)) }
                    if (locked) drawRect(Color.Black.copy(alpha = 0.45f))
                }
                if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, tint = Winter.Corner, modifier = Modifier.align(Alignment.Center).size(28.dp))
            }
            Text(city.name, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(city.sub, color = Color(0xFFBFA67A), fontSize = 11.sp, maxLines = 1)
            when (state) {
                0 -> Box(Modifier.fillMaxWidth().height(34.dp).background(Color(0xFF1F7A3A), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text("✓ مستخدم", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                1 -> GoldSlab(Modifier.fillMaxWidth().height(34.dp), corner = 12.dp, onClick = {}) {
                    Text("استخدمه", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                else -> Box(Modifier.fillMaxWidth().height(34.dp).background(Color(0xFF1E1309), RoundedCornerShape(12.dp)).border(1.dp, Color(0xFF6B5333), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text("🏆 بعد 18 كاس", color = Winter.Corner, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
