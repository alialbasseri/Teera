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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.CafeTable
import com.teera.app.ui.FriendWidgetFace
import com.teera.app.ui.TeeraWidgetFace
import com.teera.app.ui.UpdateTourScreen
import com.teera.app.ui.WidgetAskSheet
import com.teera.app.ui.WidgetFriend
import com.teera.app.ui.WidgetMood
import com.teera.app.ui.WidgetNews
import com.teera.app.ui.WidgetSetupScreen
import com.teera.app.ui.WidgetSize
import com.teera.app.ui.WidgetStyle
import com.teera.app.ui.drawTeeraWidget
import com.teera.app.ui.theme.Messiri
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.TourPage
import com.teera.core.TourPicture
import com.teera.core.UpdateTour
import com.teera.core.WidgetPal
import com.teera.core.WidgetState
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import org.xml.sax.InputSource

/**
 * Item 28: the widget, the friend's widget, the icons, the first-open ask, the look picker and
 * the tour's widget page, only when asked:
 * gradlew :desktop:test --tests '*WidgetRender*' -Pteera.screens=DIR
 * The widgets are drawn by WidgetCanvas.kt, the very drawing the phone puts on its home screen.
 */
class WidgetRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }
    private val res = File(System.getProperty("teera.res") ?: "")

    private val moodNames = mapOf(
        WidgetMood.READY to "١ الطاولة جاهزة",
        WidgetMood.GIFT to "٢ هدية اليوم (قبل المسا)",
        WidgetMood.PLAYED to "٣ دخل اليوم",
        WidgetMood.EVENING to "٤ المسا: السلسلة بخطر",
        WidgetMood.LAST_HOUR to "٥ آخر ساعة (العداد يمشي)",
        WidgetMood.FROZEN to "٦ التجميد حفظها",
        WidgetMood.LOST to "٧ انقطعت",
        WidgetMood.WON to "٨ بعد الفوز",
        WidgetMood.CUP to "٩ فاز بالكأس",
        WidgetMood.FRIENDS to "١٠ أصحابه يلعبون",
    )

    private fun news(m: WidgetMood) = when (m) {
        WidgetMood.PLAYED -> WidgetNews(m, streak = 13, week = List(7) { true })
        WidgetMood.LOST -> WidgetNews(m, streak = 0, week = listOf(true, true, true, false, false, false, null))
        WidgetMood.FROZEN -> WidgetNews(m, week = listOf(true, true, true, true, true, false, null))
        WidgetMood.LAST_HOUR -> WidgetNews(m, hoursLeft = 1)
        WidgetMood.GIFT -> WidgetNews(m, dinars = 60, day = 13)
        WidgetMood.WON -> WidgetNews(m, streak = 13, dinars = 150, week = List(7) { true })
        WidgetMood.CUP -> WidgetNews(m, streak = 13, dinars = 500, week = List(7) { true })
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
    private fun AppIcon(background: String, foreground: String, label: String?, size: Float = 60f) {
        val back = icon(background)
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

    /** The widget at any size a launcher gives it, drawn as the phone draws it. */
    @Composable
    private fun AnySize(style: WidgetStyle, news: WidgetNews, w: Float, h: Float, corner: Float = 22f) {
        val measurer = rememberTextMeasurer()
        Canvas(Modifier.size(w.dp, h.dp)) { drawTeeraWidget(style, news, measurer, corner.dp) }
    }

    @Test
    fun widgets() {
        out ?: return
        // 1. Every face, each look, wide and small.
        WidgetStyle.entries.forEach { style ->
            save("1-faces-${style.name.lowercase()}-wide", 4 * 338f + 5 * 20f, 3 * 190f + 60f + 20f, 2.75f) {
                Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                    Text("الشكل ${style.label} · العريض", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(40.dp))
                    com.teera.core.WidgetFace.entries.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(190.dp)) {
                            row.forEach { m -> Column { TeeraWidgetFace(style, WidgetSize.MEDIUM, news(m)); Caption(moodNames.getValue(m)) } }
                        }
                    }
                }
            }
            save("2-faces-${style.name.lowercase()}-small", 5 * 158f + 6 * 20f, 2 * 190f + 60f + 20f, 2.75f) {
                Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                    Text("الشكل ${style.label} · الصغير", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(40.dp))
                    com.teera.core.WidgetFace.entries.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(190.dp)) {
                            row.forEach { m -> Column { TeeraWidgetFace(style, WidgetSize.SMALL, news(m)); Caption(moodNames.getValue(m)) } }
                        }
                    }
                }
            }
        }

        // 2. The sizes launchers really give (dp, portrait): Ali's Realme 4×2, a Samsung 4×2, the Fold open 5×2,
        //    a small phone's 4×2, 3×2, 2×2, a tall 4×3, the iPhone's small, medium and large, iPad.
        val sizes = listOf(
            "realme-4x2" to (370f to 176f), "samsung-4x2" to (344f to 168f), "fold-open-5x2" to (560f to 190f), "small-4x2" to (312f to 150f),
            "3x2" to (260f to 160f), "2x2" to (150f to 150f), "tall-4x3" to (344f to 260f), "iphone-small" to (170f to 170f),
            "iphone-medium" to (364f to 170f), "iphone-se-medium" to (322f to 148f), "ipad-medium" to (348f to 159f),
        )
        WidgetStyle.entries.forEach { style ->
            save("3-sizes-${style.name.lowercase()}", 600f, sizes.sumOf { (it.second.second + 34f).toDouble() }.toFloat() + 60f, 2f) {
                Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                    Text("الشكل ${style.label} · كل الأحجام", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(30.dp))
                    sizes.forEachIndexed { i, (name, wh) ->
                        val m = listOf(WidgetMood.EVENING, WidgetMood.LAST_HOUR, WidgetMood.GIFT, WidgetMood.FRIENDS)[i % 4]
                        AnySize(style, news(m), wh.first, wh.second, corner = if (name.startsWith("iphone") || name.startsWith("ipad")) 22f else 16f)
                        Caption("$name · ${wh.first.toInt()}×${wh.second.toInt()}")
                    }
                }
            }
        }

        // 3. The friend's widget: online, played today, not yet.
        val friends = listOf(
            WidgetFriend("أحمد", 5, 21, online = true, playedToday = true),
            WidgetFriend("سارة", 2, 8, online = false, playedToday = true),
            WidgetFriend("علي العراقي", 6, 0, online = false, playedToday = false),
        )
        save("4-friend", 338f + 158f + 60f, 3 * 190f + 60f, 2.75f) {
            Column(Modifier.fillMaxSize().background(Color(0xFF15171C)).padding(20.dp)) {
                Text("ودجت الصديق", color = Color.White, fontSize = 18.sp, fontFamily = Messiri, modifier = Modifier.height(40.dp))
                friends.forEach { f ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(190.dp)) {
                        FriendWidgetFace(f, WidgetSize.MEDIUM)
                        FriendWidgetFace(f, WidgetSize.SMALL)
                    }
                }
            }
        }

        // 4. On home screens: Ali's Realme, an iPhone 15 and the Fold open.
        listOf(Triple("realme", 393f, 873f) to 2.75f, Triple("iphone-15", 393f, 852f) to 3f).forEach { (phone, density) ->
            WidgetStyle.entries.forEach { style ->
                save("5-home-${phone.first}-${style.name.lowercase()}", phone.second, phone.third, density) {
                    Wallpaper {
                        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AnySize(style, news(WidgetMood.EVENING), 349f, 166f)
                            Spacer(Modifier.height(24.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                AnySize(style, news(WidgetMood.GIFT), 164f, 164f)
                                Column(Modifier.height(164.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { AppIcon("ic_launcher_background", "ic_launcher_foreground", "طيرة"); BlankIcon() }
                                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { BlankIcon(); BlankIcon() }
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            FriendWidgetFace(friends[0], WidgetSize.MEDIUM)
                        }
                    }
                }
            }
        }
        save("5-home-fold-open", 690f, 838f, 2.6f) {
            Wallpaper {
                Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnySize(WidgetStyle.CAFE, news(WidgetMood.LAST_HOUR), 560f, 190f, 16f)
                    Spacer(Modifier.height(24.dp))
                    AnySize(WidgetStyle.FELT, news(WidgetMood.EVENING), 560f, 190f, 16f)
                    Spacer(Modifier.height(24.dp))
                    AnySize(WidgetStyle.MEDALLION, news(WidgetMood.CUP), 560f, 190f, 16f)
                }
            }
        }

        // 5. The icon through the year (Android), and the red felt while the run is at risk (off unless the admin page turns it on).
        save("6-icons-android", 520f, 180f, 2.75f) {
            Wallpaper {
                Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("ic_launcher_background", "ic_launcher_foreground", "طوال السنة", 72f)
                    AppIcon("ic_launcher_background", "ic_launcher_foreground_winter", "الشتا", 72f)
                    AppIcon("ic_launcher_background", "ic_launcher_foreground_ramadan", "رمضان والعيد", 72f)
                    AppIcon("ic_launcher_background_risk", "ic_launcher_foreground", "السلسلة بخطر", 72f)
                }
            }
        }

        // 6. The iPhone's lock screen: the run of days and the hours left, in the system's own white.
        save("7-lock-iphone", 393f, 420f, 3f) {
            Wallpaper {
                Column(Modifier.fillMaxSize().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("9:41", color = Color.White, fontSize = 84.sp, fontFamily = Messiri, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val w = 6.dp.toPx()
                                drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
                                drawArc(Color.White, -90f, -360f * 0.2f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                            }
                            Text("🔥12", color = Color.White, fontSize = 17.sp, fontFamily = Messiri)
                        }
                        Column(Modifier.width(172.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("طيرة · سلسلتك بخطر", color = Color.White, fontSize = 14.sp, fontFamily = Messiri, fontWeight = FontWeight.Bold)
                            Text("🔥 12 يوم · باقي 4 ساعات", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontFamily = Messiri)
                        }
                    }
                }
            }
        }

        // 7. In-app screens at Ali's phone sizes: the first-open ask (Android, Android with the steps, iPhone),
        //    the look picker, the friend picker, and the update tour's widget page.
        val phones = listOf(
            Triple("realme-1080x2400", 393f to 873f, 2.75f),
            Triple("fold-folded", 344f to 882f, 2.6f),
            Triple("fold-open", 690f to 838f, 2.6f),
            Triple("samsung-s24", 360f to 780f, 3f),
            Triple("small-360x640", 360f to 640f, 2f),
            Triple("very-small-320x568", 320f to 568f, 2f),
            Triple("big-text-360x740", 360f to 740f, 3f),
            Triple("iphone-se", 375f to 667f, 2f),
            Triple("iphone-15", 393f to 852f, 3f),
            Triple("iphone-pro-max", 430f to 932f, 3f),
        )
        val iphoneSteps = listOf("اضغط مطوّل على مكان فاضي بالشاشة", "اضغط + فوق، يم الزاوية", "دوّر على طيرة واختار الحجم")
        val androidSteps = listOf("اضغط مطوّل على مكان فاضي بالشاشة", "اختار «الودجت» (Widgets)", "دوّر على طيرة واسحبها للشاشة")
        val state = WidgetState(
            streak = 12, visitDay = com.teera.core.BaghdadTime.day(System.currentTimeMillis()) - 1, nextDinars = 60,
            pals = listOf(WidgetPal("a", "أحمد", "p:5", 21), WidgetPal("b", "سارة", "p:2", 8), WidgetPal("c", "علي", "p:6", 3), WidgetPal("d", "زينب", "p:1", 40)),
        )
        val tourPage = UpdateTour(pages = listOf(TourPage("طيرة على شاشتك", listOf("ودجت يعرفك: سلسلتك وأصحابك ودورك بلمحة، والچاي يبرد من تتأخر.", "ضيفه وخذ دنانير مرة وحدة، واختار شكله."), TourPicture.WIDGET)))
        phones.forEach { (name, wh, density) ->
            val font = if (name.startsWith("big-text")) 1.3f else 1f
            fun screen(file: String, content: @Composable () -> Unit) {
                val scene = ImageComposeScene((wh.first * density).toInt(), (wh.second * density).toInt(), Density(density, font)) { TeeraTheme(dark = true) { content() } }
                // Frames over two seconds, so a page whose picture and words come in has them in.
                (0..20).forEach { scene.render(it * 100_000_000L) }
                ImageIO.write(scene.render(2_100_000_000L).toComposeImageBitmap().toAwtImage(), "png", File(out, "$file-$name.png"))
                scene.close()
            }
            listOf(Triple("android", null, "ضيفها هسه"), Triple("android-steps", androidSteps, "تمام، راح أضيفها"), Triple("iphone", iphoneSteps, "تمام، راح أضيفها")).forEach { (kind, steps, button) ->
                screen("8-ask-$kind") {
                    CafeTable {
                        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { WidgetAskSheet(WidgetStyle.CAFE, 100, steps, button) }
                    }
                }
            }
            screen("9-setup-look") { WidgetSetupScreen(false, state, System.currentTimeMillis(), {}, {}) }
            screen("9-setup-friend") { WidgetSetupScreen(true, state, System.currentTimeMillis(), {}, {}) }
            screen("10-tour-widget") { UpdateTourScreen(tourPage) {} }
        }
    }
}
