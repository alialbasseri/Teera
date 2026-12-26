package com.teera.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.CafeTable
import com.teera.app.ui.TeeraWidgetFace
import com.teera.app.ui.WidgetAskSheet
import com.teera.app.ui.WidgetMood
import com.teera.app.ui.WidgetNews
import com.teera.app.ui.WidgetSize
import com.teera.app.ui.WidgetStyle
import com.teera.app.ui.theme.Messiri
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import org.xml.sax.InputSource

/**
 * Item 28: the widget designs for Ali, only when asked:
 * gradlew :desktop:test --tests '*WidgetRender*' -Pteera.screens=DIR
 * Every piece is the game's own (WidgetArt.kt); the phone round them is a plain stand-in.
 */
class WidgetRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }
    private val res = File(System.getProperty("teera.res") ?: "")

    private val moodNames = mapOf(
        WidgetMood.READY to "١ الطاولة جاهزة (الصبح)",
        WidgetMood.PLAYED to "٢ لعب اليوم",
        WidgetMood.EVENING to "٣ المسا: السلسلة بخطر",
        WidgetMood.LAST_HOUR to "٤ آخر ساعة",
        WidgetMood.FROZEN to "٥ التجميد حفظها",
        WidgetMood.LOST to "٦ انقطعت",
        WidgetMood.WON to "٧ بعد الفوز",
        WidgetMood.FRIENDS to "٨ أصحابه يلعبون",
        WidgetMood.GIFT to "٩ هدية اليوم",
    )

    private fun news(m: WidgetMood) = when (m) {
        WidgetMood.PLAYED -> WidgetNews(m, streak = 13, week = listOf(true, true, true, true, true, true, null))
        WidgetMood.LOST -> WidgetNews(m, streak = 0, week = listOf(true, true, true, true, false, null, null))
        WidgetMood.FROZEN -> WidgetNews(m, week = listOf(true, true, true, true, false, null, null))
        WidgetMood.LAST_HOUR -> WidgetNews(m, hoursLeft = 0)
        WidgetMood.GIFT -> WidgetNews(m, dinars = 60)
        else -> WidgetNews(m)
    }

    private fun save(name: String, wDp: Float, hDp: Float, density: Float, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((wDp * density).toInt(), (hDp * density).toInt(), Density(density)) {
            TeeraTheme(dark = true) { content() }
        }
        val img = scene.render()
        ImageIO.write(img.toComposeImageBitmap().toAwtImage(), "png", File(out, "$name.png"))
        scene.close()
    }

    @Composable
    private fun Caption(text: String) {
        Text(text, color = Color(0xFFB8B2A8), fontSize = 12.sp, fontFamily = Messiri, modifier = Modifier.padding(top = 6.dp))
    }

    /** A plain stand-in for a phone's wallpaper, so the widget is seen as on a real home screen. */
    @Composable
    private fun Wallpaper(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3B4A66), Color(0xFF1C2333), Color(0xFF0E1119))))) { content() }
    }

    private fun icon(name: String): ImageVector? = File(res, "drawable/$name.xml").takeIf { it.exists() }
        ?.inputStream()?.use { loadXmlImageVector(InputSource(it), Density(1f)) }

    @Composable
    private fun AppIcon(foreground: String, label: String?, size: Float = 60f) {
        val back = icon("ic_launcher_background")
        val fore = icon(foreground)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.23f).dp))) {
                // The launcher shows the middle 72 of the 108 dp canvas.
                Box(Modifier.requiredSize((size * 1.5f).dp).align(Alignment.Center)) {
                    back?.let { Image(rememberVectorPainter(it), null, Modifier.fillMaxSize()) }
                    fore?.let { Image(rememberVectorPainter(it), null, Modifier.fillMaxSize()) }
                }
            }
            if (label != null) Text(label, color = Color.White, fontSize = 12.sp, fontFamily = Messiri, modifier = Modifier.padding(top = 4.dp))
        }
    }

    @Composable
    private fun BlankIcon(size: Float = 60f) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.23f).dp)).background(Color(0x33FFFFFF)))
            Box(Modifier.padding(top = 6.dp).size(34.dp, 8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x22FFFFFF)))
        }
    }

    @Test
    fun designs() {
        out ?: return
        // 1. Every mood, each look, medium and small, on a plain ground with its caption.
        WidgetStyle.entries.forEach { style ->
            save("1-moods-${style.name.lowercase()}-medium", 3 * 338f + 4 * 20f, 3 * 190f + 60f + 20f, 2.75f) {
                Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                    Text("الشكل ${style.label} · الحجم الوسط", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(40.dp))
                    WidgetMood.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(190.dp)) {
                            row.forEach { m ->
                                Column {
                                    TeeraWidgetFace(style, WidgetSize.MEDIUM, news(m))
                                    Caption(moodNames.getValue(m))
                                }
                            }
                        }
                    }
                }
            }
            save("2-moods-${style.name.lowercase()}-small", 5 * 158f + 6 * 20f, 2 * 190f + 60f + 20f, 2.75f) {
                Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                    Text("الشكل ${style.label} · الحجم الصغير", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(40.dp))
                    WidgetMood.entries.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(190.dp)) {
                            row.forEach { m ->
                                Column {
                                    TeeraWidgetFace(style, WidgetSize.SMALL, news(m))
                                    Caption(moodNames.getValue(m))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. On a home screen: Ali's Realme and an iPhone 15, each look in the evening (streak at risk).
        listOf(Triple("realme", 393f, 873f) to 2.75f, Triple("iphone-15", 393f, 852f) to 3f).forEach { (phone, density) ->
            WidgetStyle.entries.forEach { style ->
                save("3-home-${phone.first}-${style.name.lowercase()}", phone.second, phone.third, density) {
                    Wallpaper {
                        Column(Modifier.fillMaxSize().padding(horizontal = 27.dp, vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(338.dp, 158.dp)) { TeeraWidgetFace(style, WidgetSize.MEDIUM, news(WidgetMood.EVENING)) }
                            Spacer(Modifier.height(24.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Box(Modifier.size(158.dp)) { TeeraWidgetFace(style, WidgetSize.SMALL, news(WidgetMood.READY)) }
                                Column(Modifier.height(158.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { AppIcon("ic_launcher_foreground", "طيرة"); BlankIcon() }
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { BlankIcon(); BlankIcon() }
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { repeat(4) { BlankIcon() } }
                        }
                    }
                }
            }
        }

        // 3. The icon through the year (Android): the usual one and the winter one the game already has.
        save("4-icons-android", 360f, 160f, 2.75f) {
            Wallpaper {
                Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("ic_launcher_foreground", "طوال السنة", 72f)
                    AppIcon("ic_launcher_foreground_winter", "الشتا", 72f)
                }
            }
        }

        // 4. The iPhone's lock screen: the run of days and the hours left, in the system's own white.
        save("5-lock-iphone", 393f, 420f, 3f) {
            Wallpaper {
                Column(Modifier.fillMaxSize().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("9:41", color = Color.White, fontSize = 84.sp, fontFamily = Messiri, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Circular: the ring of the day left, the run in the middle.
                        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val w = 6.dp.toPx()
                                drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
                                drawArc(Color.White, -90f, -360f * 0.2f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                            }
                            Text("🔥12", color = Color.White, fontSize = 17.sp, fontFamily = Messiri)
                        }
                        // Rectangular: the words.
                        Column(Modifier.width(172.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("طيرة · سلسلتك بخطر", color = Color.White, fontSize = 14.sp, fontFamily = Messiri, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            Text("🔥 12 يوم · باقي 4 ساعات", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontFamily = Messiri)
                        }
                    }
                }
            }
        }

        // 5. The first-open ask, Android and iPhone, over the game's café, at Ali's phone sizes.
        val phones = listOf(
            Triple("realme-1080x2400", 393f to 873f, 2.75f),
            Triple("fold-folded", 344f to 882f, 2.6f),
            Triple("small-360x640", 360f to 640f, 2f),
            Triple("very-small-320x568", 320f to 568f, 2f),
            Triple("iphone-se", 375f to 667f, 2f),
            Triple("iphone-15", 393f to 852f, 3f),
            Triple("iphone-pro-max", 430f to 932f, 3f),
        )
        phones.forEach { (name, wh, density) ->
            listOf(false, true).forEach { iphone ->
                save("6-ask-${if (iphone) "iphone" else "android"}-$name", wh.first, wh.second, density) {
                    CafeTable {
                        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            WidgetAskSheet(WidgetStyle.CAFE, reward = 100, iphone = iphone)
                        }
                    }
                }
            }
        }
    }
}
