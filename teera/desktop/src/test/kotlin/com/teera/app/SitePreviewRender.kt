package com.teera.app

import java.io.File
import kotlin.test.Test

/**
 * Pictures of the website's «شنو الجديد» and the admin page's «التحديثات» (item 7), taken with a
 * headless Chrome from the previews that :server:test writes. Skipped where there is no Chrome
 * or no preview (only the GitHub runner has both), so it never fails a build.
 *
 * gradlew :server:test then :desktop:test --tests '*SitePreviewRender*' -Pteera.screens=DIR
 */
class SitePreviewRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun chrome(): String? = listOf("google-chrome", "google-chrome-stable", "chromium", "chromium-browser")
        .firstOrNull { name -> System.getenv("PATH").orEmpty().split(File.pathSeparator).any { File(it, name).canExecute() } }

    private fun shoot(browser: String, page: File, png: File, width: Int, height: Int) {
        val p = ProcessBuilder(
            browser, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
            "--virtual-time-budget=4000", "--window-size=$width,$height", "--screenshot=${png.absolutePath}", page.toURI().toString(),
        ).redirectErrorStream(true).start()
        p.inputStream.readBytes()
        p.waitFor()
        println("SitePreviewRender ${png.name}: ${png.exists()}")
    }

    @Test
    fun pictures() {
        val dir = out ?: return
        val browser = chrome() ?: return println("SitePreviewRender: no Chrome")
        val build = File("../server/build")
        val landing = File(build, "landing-preview.html")
        val admin = File(build, "admin-preview.html")
        if (landing.exists()) {
            // Only the «شنو الجديد» box and what is around it: the rest of the page did not change.
            val html = landing.readText().replace("</body>",
                "<script>addEventListener('load',function(){var n=document.querySelector('.news');if(n)n.scrollIntoView({block:'start'});});</script></body>")
            val page = File(dir, "landing-news.html").apply { writeText(html) }
            for ((w, h) in listOf(1920 to 1400, 1366 to 1300, 820 to 1600, 412 to 2200, 360 to 2400, 320 to 2600)) shoot(browser, page, File(dir, "site-news-$w.png"), w, h)
            page.delete()
        }
        if (admin.exists()) {
            val html = admin.readText().replace("</body>",
                "<script>addEventListener('load',function(){var b=document.querySelector('[data-page=updates]');if(b)b.click();});</script></body>")
            val page = File(dir, "admin-updates.html").apply { writeText(html) }
            for ((w, h) in listOf(1920 to 2600, 1366 to 2800, 820 to 3800, 412 to 5600, 360 to 6000, 320 to 6400)) shoot(browser, page, File(dir, "admin-updates-$w.png"), w, h)
            page.delete()
        }
    }
}
