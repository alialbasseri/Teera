package com.teera.server

import com.teera.room.OLD_HOST
import com.teera.room.SITE_HOST
import com.teera.room.gameServer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** teera.techvisi0n.com is the game's address; the old onrender host keeps working for apps. */
class SiteAddressTest {
    @Test
    fun `old web pages move to the new address for good, apps' calls do not`() = testApplication {
        application { gameServer() }
        val client = createClient { followRedirects = false }
        for (path in listOf("/", "/download", "/updates", "/privacy", "/terms", "/j/KHAN", "/play/?room=KHAN", "/admin")) {
            val moved = client.get(path) { header(HttpHeaders.Host, OLD_HOST) }
            assertEquals(301, moved.status.value, path)
            assertEquals("https://$SITE_HOST$path", moved.headers[HttpHeaders.Location], path)
        }
        for (path in listOf("/health", "/.well-known/assetlinks.json", "/rooms")) {
            assertEquals(200, client.get(path) { header(HttpHeaders.Host, OLD_HOST) }.status.value, path)
        }
    }

    @Test
    fun `only the new address is open to search engines`() = testApplication {
        application { gameServer() }
        val site = client.get("/robots.txt") { header(HttpHeaders.Host, SITE_HOST) }
        assertTrue("Sitemap: https://$SITE_HOST/sitemap.xml" in site.bodyAsText())
        assertEquals(null, site.headers["X-Robots-Tag"])
        val test = client.get("/robots.txt") { header(HttpHeaders.Host, "teera-test.onrender.com") }
        assertTrue("Disallow: /\n" in test.bodyAsText())
        assertTrue("noindex" in test.headers["X-Robots-Tag"].orEmpty())
        val map = client.get("/sitemap.xml") { header(HttpHeaders.Host, SITE_HOST) }.bodyAsText()
        assertTrue("<loc>https://$SITE_HOST/privacy</loc>" in map && "<loc>https://$SITE_HOST/terms</loc>" in map && "<loc>https://$SITE_HOST/updates</loc>" in map)
        val landing = client.get("/") { header(HttpHeaders.Host, SITE_HOST) }.bodyAsText()
        assertTrue("<link rel=\"canonical\" href=\"https://$SITE_HOST/\">" in landing && "/terms" in landing)
    }

    @Test
    fun `the terms and privacy pages cover ads in both languages`() = testApplication {
        application { gameServer() }
        val privacy = client.get("/privacy").bodyAsText()
        assertTrue("AdMob" in privacy && "App Tracking Transparency" in privacy && "id=\"ads\"" in privacy && "{{" !in privacy)
        val terms = client.get("/terms").bodyAsText()
        assertTrue("شروط الاستخدام" in terms && "Terms of Use" in terms && "{{" !in terms)
    }
}
