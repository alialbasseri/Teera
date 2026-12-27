package com.teera.room

import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.request.host
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.uri
import io.ktor.server.response.header
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** The game's own address from 3.0 on (Tech Vision's domain, a Render custom domain). */
const val SITE_HOST = "teera.techvisi0n.com"

/** Where the server lived before 3.0. Older apps still connect here, so it keeps answering. */
const val OLD_HOST = "teera-xfvr.onrender.com"

/**
 * The pages people (and search engines) open, as opposed to what apps call: on the old host
 * these move for good to [SITE_HOST]. The websocket, /health, /rooms, /signin, /a/ ad links,
 * downloads, /.well-known and /admin/api stay where old apps expect them.
 */
internal fun movesToSite(path: String): Boolean =
    path in setOf("/", "/download", "/ios", "/updates", "/privacy", "/terms", "/delete-data", "/admin", "/robots.txt", "/sitemap.xml") ||
        path.startsWith("/j/") || path == "/play" || path.startsWith("/play/")

/** Only the game's own address is for search engines; the old host and teera-test are not. */
internal fun indexable(host: String): Boolean = host.substringBefore(':').equals(SITE_HOST, ignoreCase = true)

/**
 * Who still reaches the old host from an app (the websocket), so the developer can see on the
 * settings page when nobody is left on a build that still uses it, and only then lock it.
 * Kept in memory by the caller's address: a restart starts the count again.
 */
object OldHostTraffic {
    private val lastSeen = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val MAX = 50_000

    fun saw(ip: String, now: Long = System.currentTimeMillis()) {
        if (lastSeen.size >= MAX) lastSeen.entries.removeIf { now - it.value > DAY_MS }
        if (lastSeen.size < MAX) lastSeen[ip] = now
    }

    /** Different addresses in the last day and the last week. */
    fun counts(now: Long = System.currentTimeMillis()): Pair<Int, Int> {
        lastSeen.entries.removeIf { now - it.value > WEEK_MS }
        return lastSeen.values.count { now - it <= DAY_MS } to lastSeen.size
    }

    fun clear() = lastSeen.clear()
}

/**
 * What the old host still answers once the developer has locked it: the developer's own page
 * (behind its login) and its pictures under /site/, the health check Render calls, and the
 * app-link proof under /.well-known.
 */
internal fun openWhenLocked(path: String): Boolean =
    path == "/admin" || path.startsWith("/admin/") || path == "/health" || path.startsWith("/.well-known/") ||
        path.startsWith("/site/")

/** The words the old host gives everyone else once it is locked. */
internal const val OLD_HOST_CLOSED = "هذا العنوان انسد. طيرة صارت على https://$SITE_HOST\n" +
    "This address is closed. Teera now lives at https://$SITE_HOST\n"

/**
 * Before any route: a web page asked for on the old host answers 301 to the same page on the
 * new one, and every host but the new one tells search engines not to index it.
 *
 * Once [oldHostLocked] says so (the switch on the admin's settings page, item 27), the old
 * host closes: its web pages still move to the new address, the developer's page stays there
 * behind its own login, and everything else (the old apps' websocket included) gets 410 Gone.
 */
fun Application.siteAddress(oldHostLocked: () -> Boolean = { false }) {
    intercept(ApplicationCallPipeline.Plugins) {
        val host = call.request.host()
        if (host.equals(OLD_HOST, ignoreCase = true)) {
            val path = call.request.path()
            val locked = oldHostLocked()
            if (path == "/ws") OldHostTraffic.saw(call.clientIp())
            val adminHere = locked && (path == "/admin" || path.startsWith("/admin/"))
            if (call.request.httpMethod == HttpMethod.Get && movesToSite(path) && !adminHere) {
                call.respondRedirect("https://$SITE_HOST${call.request.uri}", permanent = true)
                finish()
                return@intercept
            }
            if (locked && !openWhenLocked(path)) {
                call.response.header("X-Robots-Tag", "noindex, nofollow")
                call.respondText(OLD_HOST_CLOSED, ContentType.Text.Plain, io.ktor.http.HttpStatusCode.Gone)
                finish()
                return@intercept
            }
        }
        if (!indexable(host)) call.response.header("X-Robots-Tag", "noindex, nofollow")
    }
}

private val SITEMAP_PAGES = listOf("/", "/ios", "/updates", "/privacy", "/terms")

/** When the site's pages last changed, for the sitemap's lastmod: set it again with each release that changes them. */
const val SITE_UPDATED = "2026-12-26"

/** robots.txt and sitemap.xml: the new host is open to search, everywhere else is closed. */
fun Route.seo() {
    get("/robots.txt") {
        val text = if (indexable(call.request.host())) {
            "User-agent: *\nDisallow: /admin\nDisallow: /signin\nDisallow: /j/\nAllow: /\n\nSitemap: $SITE_URL/sitemap.xml\n"
        } else {
            "User-agent: *\nDisallow: /\n"
        }
        call.respondText(text, ContentType.Text.Plain)
    }
    // AdMob's list of who may sell the game's ad space (item 1). Google reads it from the root
    // of the developer website the stores show (techvisi0n.com), which must hold the same
    // line or send this address on; here it is for the game's own host.
    get("/app-ads.txt") {
        call.respondText(APP_ADS_TXT, ContentType.Text.Plain)
    }
    get("/sitemap.xml") {
        val urls = SITEMAP_PAGES.joinToString("") { "<url><loc>$SITE_URL$it</loc><lastmod>$SITE_UPDATED</lastmod></url>" }
        call.respondText(
            """<?xml version="1.0" encoding="UTF-8"?><urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">$urls</urlset>""",
            ContentType.Application.Xml,
        )
    }
}

/** The line Google gives every AdMob publisher (f08c47fec0942fa0 is Google's own seller id). */
val APP_ADS_TXT: String = "google.com, ${com.teera.core.RealAds.PUBLISHER}, DIRECT, f08c47fec0942fa0\n"
