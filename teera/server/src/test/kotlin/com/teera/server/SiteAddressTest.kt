package com.teera.server

import com.teera.room.AdminState
import com.teera.room.OLD_HOST
import com.teera.room.OldHostTraffic
import com.teera.room.SITE_HOST
import com.teera.room.SITE_UPDATED
import com.teera.room.gameServer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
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
        assertTrue("<lastmod>$SITE_UPDATED</lastmod>" in map)
        val landing = client.get("/") { header(HttpHeaders.Host, SITE_HOST) }.bodyAsText()
        assertTrue("<link rel=\"canonical\" href=\"https://$SITE_HOST/\">" in landing && "/terms" in landing)
        // What search engines read about the game (item 27): its card and the page's language.
        assertTrue("application/ld+json" in landing && "\"VideoGame\"" in landing && "{{" !in landing)
        assertTrue("hreflang=\"ar\"" in landing && "hreflang=\"x-default\"" in landing)
        for (page in listOf("/ios", "/privacy", "/terms")) {
            val text = client.get(page) { header(HttpHeaders.Host, SITE_HOST) }.bodyAsText()
            assertTrue("<link rel=\"alternate\" hreflang=\"ar\" href=\"https://$SITE_HOST$page\">" in text, page)
        }
    }

    @Test
    fun `a locked old host keeps only its pages' moves and the developer's door`() = testApplication {
        val admin = AdminState().apply { settings = settings.copy(oldHostLocked = true) }
        application { gameServer(admin = admin) }
        val client = createClient { followRedirects = false }
        for (path in listOf("/", "/download", "/privacy", "/j/KHAN", "/robots.txt")) {
            val moved = client.get(path) { header(HttpHeaders.Host, OLD_HOST) }
            assertEquals(301, moved.status.value, path)
            assertEquals("https://$SITE_HOST$path", moved.headers[HttpHeaders.Location], path)
        }
        for (path in listOf("/rooms", "/signin", "/downloads/version.json", "/ws")) {
            val shut = client.get(path) { header(HttpHeaders.Host, OLD_HOST) }
            assertEquals(410, shut.status.value, path)
            assertTrue(SITE_HOST in shut.bodyAsText() && "noindex" in shut.headers["X-Robots-Tag"].orEmpty(), path)
        }
        // The developer's page stays on the old host itself, behind its login, and so does /health.
        val door = client.get("/admin") { header(HttpHeaders.Host, OLD_HOST) }
        assertTrue(door.status.value != 301 && door.status.value != 410, "admin ${door.status.value}")
        assertEquals(200, client.get("/health") { header(HttpHeaders.Host, OLD_HOST) }.status.value)
        // The new address is untouched.
        assertEquals(200, client.get("/rooms") { header(HttpHeaders.Host, SITE_HOST) }.status.value)
    }

    @Test
    fun `the settings page locks the old host, and other saves leave the lock alone`() = testApplication {
        application { gameServer(adminKey = "key27-test") }
        val client = createClient { followRedirects = false }
        assertEquals(200, client.get("/rooms") { header(HttpHeaders.Host, OLD_HOST) }.status.value)
        client.post("/admin/api/settings") { header("X-Admin-Key", "key27-test"); setBody("""{"minAppVersion":0,"remindersOn":true,"oldHostLocked":true}""") }
        assertEquals(410, client.get("/rooms") { header(HttpHeaders.Host, OLD_HOST) }.status.value)
        // Another card's save sends no lock: it stays on.
        client.post("/admin/api/settings") { header("X-Admin-Key", "key27-test"); setBody("""{"minAppVersion":0,"remindersOn":false}""") }
        assertEquals(410, client.get("/rooms") { header(HttpHeaders.Host, OLD_HOST) }.status.value)
        val state = client.get("/admin/api/old-host") { header("X-Admin-Key", "key27-test") }.bodyAsText()
        assertTrue("\"locked\":true" in state && OLD_HOST in state, state)
        client.post("/admin/api/settings") { header("X-Admin-Key", "key27-test"); setBody("""{"minAppVersion":0,"remindersOn":true,"oldHostLocked":false}""") }
        assertEquals(200, client.get("/rooms") { header(HttpHeaders.Host, OLD_HOST) }.status.value)
    }

    @Test
    fun `the old host's app traffic is counted for the settings page`() = testApplication {
        OldHostTraffic.clear()
        application { gameServer() }
        client.get("/ws") { header(HttpHeaders.Host, OLD_HOST); header("CF-Connecting-IP", "10.0.0.7") }
        client.get("/ws") { header(HttpHeaders.Host, SITE_HOST); header("CF-Connecting-IP", "10.0.0.8") }
        assertEquals(1 to 1, OldHostTraffic.counts())
        OldHostTraffic.clear()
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
