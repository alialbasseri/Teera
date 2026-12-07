package com.teera.room

import io.ktor.http.ContentType
import io.ktor.server.application.call
import io.ktor.server.request.host
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * What search engines read: robots.txt, the sitemap, and the lines at the top of each page
 * that name its one true address. Only the game's own address ([SITE_URL]) is offered to
 * them; any other host (the test server, a phone hosting on the Wi-Fi) asks not to be
 * listed, so the test server never competes with the real one.
 */
private val siteHost = SITE_URL.substringAfter("://").substringBefore('/')

/** Whether [host] (as the request named it) is the game's own address. */
internal fun isPrimaryHost(host: String): Boolean =
    host.substringBefore(':').trim().equals(siteHost, ignoreCase = true)

/** The public pages, as the sitemap lists them, most important first. */
internal val SITE_PAGES = listOf(
    "/" to "1.0",
    "/play/" to "0.9",
    "/ios" to "0.7",
    "/privacy" to "0.3",
)

/** The head lines every public page carries: its address, its language, and whether to list it. */
internal fun seoHead(host: String, path: String): String {
    val url = SITE_URL + path
    val robots = if (isPrimaryHost(host)) "index,follow,max-image-preview:large,max-snippet:-1"
        else "noindex,nofollow"
    return """<link rel="canonical" href="$url">
<link rel="alternate" hreflang="ar" href="$url">
<link rel="alternate" hreflang="x-default" href="$url">
<meta name="robots" content="$robots">"""
}

internal fun robotsTxt(host: String): String =
    if (!isPrimaryHost(host)) "User-agent: *\nDisallow: /\n"
    else """User-agent: *
Allow: /
Disallow: /admin
Disallow: /a/
Disallow: /j/
Disallow: /signin
Disallow: /teera.apk
Disallow: /windows
Disallow: /ios.ipa
Disallow: /ws
Disallow: /rooms
Disallow: /health

Sitemap: $SITE_URL/sitemap.xml
"""

internal fun sitemapXml(): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
    append("""<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:image="http://www.google.com/schemas/sitemap-image/1.1">""").append('\n')
    SITE_PAGES.forEach { (path, priority) ->
        append("  <url><loc>").append(SITE_URL).append(path).append("</loc>")
        append("<changefreq>weekly</changefreq><priority>").append(priority).append("</priority>")
        if (path == "/") {
            listOf("share", "table", "celebration", "menu", "ranking", "tournament").forEach {
                append("<image:image><image:loc>").append(SITE_URL).append("/site/").append(it).append(".jpg</image:loc></image:image>")
            }
        }
        append("</url>\n")
    }
    append("</urlset>\n")
}

fun Route.seoRoutes() {
    get("/robots.txt") {
        call.response.header(io.ktor.http.HttpHeaders.CacheControl, "public, max-age=3600")
        call.respondText(robotsTxt(call.request.host()), ContentType.Text.Plain)
    }
    get("/sitemap.xml") {
        call.response.header(io.ktor.http.HttpHeaders.CacheControl, "public, max-age=3600")
        call.respondText(sitemapXml(), ContentType.Application.Xml)
    }
    // Browsers ask for this at the root; the game's icon answers.
    get("/favicon.ico") {
        val bytes = siteFile("icon.png") ?: return@get
        call.response.header(io.ktor.http.HttpHeaders.CacheControl, "public, max-age=604800")
        call.respondBytes(bytes, ContentType.Image.PNG)
    }
}
