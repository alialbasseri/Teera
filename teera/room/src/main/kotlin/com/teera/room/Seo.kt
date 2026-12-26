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
 * Before any route: a web page asked for on the old host answers 301 to the same page on the
 * new one, and every host but the new one tells search engines not to index it.
 */
fun Application.siteAddress() {
    intercept(ApplicationCallPipeline.Plugins) {
        val host = call.request.host()
        if (call.request.httpMethod == HttpMethod.Get && host.equals(OLD_HOST, ignoreCase = true) && movesToSite(call.request.path())) {
            call.respondRedirect("https://$SITE_HOST${call.request.uri}", permanent = true)
            finish()
            return@intercept
        }
        if (!indexable(host)) call.response.header("X-Robots-Tag", "noindex, nofollow")
    }
}

private val SITEMAP_PAGES = listOf("/", "/ios", "/updates", "/privacy", "/terms")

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
        val urls = SITEMAP_PAGES.joinToString("") { "<url><loc>$SITE_URL$it</loc></url>" }
        call.respondText(
            """<?xml version="1.0" encoding="UTF-8"?><urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">$urls</urlset>""",
            ContentType.Application.Xml,
        )
    }
}

/** The line Google gives every AdMob publisher (f08c47fec0942fa0 is Google's own seller id). */
val APP_ADS_TXT: String = "google.com, ${com.teera.core.RealAds.PUBLISHER}, DIRECT, f08c47fec0942fa0\n"
