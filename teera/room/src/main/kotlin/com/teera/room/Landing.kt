package com.teera.room

import java.util.concurrent.ConcurrentHashMap

/** How busy the game is right now, for the line under the download button. */
data class LiveCount(val online: Int, val playing: Int)

private fun esc(text: String) =
    text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** The address the page's share picture is read from: phones fetch it without the page. */
internal fun siteBase(host: String): String {
    val clean = host.filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == ':' }
    val local = clean.startsWith("localhost") || clean.startsWith("127.") || clean.startsWith("10.") || clean.startsWith("192.168.")
    return (if (local) "http://" else "https://") + clean
}

private val siteCache = ConcurrentHashMap<String, ByteArray>()
private val siteName = Regex("[a-z0-9-]+\\.(jpg|png|html)")

/** A file of the game's page, from the server's own resources; null if there is no such file. */
internal fun siteFile(name: String): ByteArray? {
    if (!siteName.matches(name) || name.endsWith(".html")) return null
    siteCache[name]?.let { return it }
    val bytes = LatestApp::class.java.getResourceAsStream("/site/$name")?.use { it.readBytes() } ?: return null
    siteCache[name] = bytes
    return bytes
}

private val template: String by lazy {
    LatestApp::class.java.getResourceAsStream("/site/index.html")!!.use { it.readBytes().decodeToString() }
}

/**
 * The game's page: what it is, pictures, how to install, and the newest build's number
 * and notes. Friends are sent here; its address never changes.
 */
fun landingPage(base: String, live: LiveCount): String {
    val liveLine = when {
        live.playing > 0 -> "<div class=\"live\"><i></i>هسه ${live.playing} ${if (live.playing == 1) "لعبة ماشية" else "لعبات ماشية"}</div>"
        live.online >= 2 -> "<div class=\"live\"><i></i>هسه ${live.online} فاتحين اللعبة</div>"
        else -> ""
    }
    val notes = siteNotes()
    val news = if (notes.isEmpty()) "" else buildString {
        append("<div class=\"news\"><span class=\"ver\">نسخة ").append(esc(LatestApp.name)).append("</span>")
        append("<h2 style=\"font-size:24px\">شنو الجديد</h2><ul>")
        notes.forEach { append("<li>").append(esc(it)).append("</li>") }
        append("</ul><a class=\"more\" href=\"/updates\">كل النسخ وشنو نزل بيها ←</a></div>")
    }
    return template
        .replace("{{BASE}}", esc(base))
        .replace("{{SITE}}", SITE_URL)
        .replace("{{VERSION}}", esc(LatestApp.name))
        .replace("{{LIVE}}", liveLine)
        .replace("{{NEWS}}", news)
}

/**
 * What the page says the newest version brought: the game's own list (com.teera.core.CHANGELOG)
 * for the version the server knows is newest, so every release updates the page by itself;
 * the version file's lines only for a build newer than this server's list.
 */
internal fun siteNotes(): List<String> =
    com.teera.core.releaseOf(LatestApp.name)?.notes ?: LatestApp.notes.ifEmpty { com.teera.core.CHANGELOG.first().notes }

private val updatesTemplate: String by lazy {
    LatestApp::class.java.getResourceAsStream("/site/updates.html")!!.use { it.readBytes().decodeToString() }
}

private val MONTHS = listOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")

/** "2026-12-20" as the site says it: "20 كانون الأول 2026"; anything else as it is. */
internal fun siteDate(date: String): String {
    val parts = date.split("-").mapNotNull { it.toIntOrNull() }
    return if (parts.size == 3 && parts[1] in 1..12) "${parts[2]} ${MONTHS[parts[1] - 1]} ${parts[0]}" else date
}

/** "ملاحظة وحدة", "ملاحظتين", "5 ملاحظات", "15 ملاحظة". */
internal fun notesCount(n: Int): String = when (n) {
    1 -> "ملاحظة وحدة"
    2 -> "ملاحظتين"
    in 3..10 -> "$n ملاحظات"
    else -> "$n ملاحظة"
}

/**
 * Every version and what it brought (item 7 idea 1, Ali 26 Dec), from the game's own list
 * (com.teera.core.CHANGELOG), so it grows by itself with each release: the newest three open,
 * the older ones folded.
 */
fun updatesPage(base: String): String {
    val releases = com.teera.core.CHANGELOG
    val html = buildString {
        releases.forEachIndexed { i, r ->
            val ver = "<span class=\"ver\">نسخة ${esc(r.version)}</span><span class=\"date\">${esc(siteDate(r.date))}</span>"
            val list = r.notes.joinToString("", "<ul>", "</ul>") { "<li>${esc(it)}</li>" }
            if (i < 3) {
                append("<article class=\"rel\" id=\"v").append(esc(r.version)).append("\"><div class=\"top\">").append(ver)
                if (i == 0) append("<span class=\"new\">الأحدث</span>")
                append("</div>").append(list).append("</article>\n")
            } else {
                if (i == 3) append("<p class=\"older\">النسخ الأقدم</p>\n")
                append("<details class=\"rel\" id=\"v").append(esc(r.version)).append("\"><summary>").append(ver)
                append("<span class=\"count\">").append(notesCount(r.notes.size)).append("</span></summary>")
                append(list).append("</details>\n")
            }
        }
    }
    return updatesTemplate.replace("{{BASE}}", esc(base)).replace("{{SITE}}", SITE_URL).replace("{{RELEASES}}", html)
}

private val iosTemplate: String by lazy {
    LatestApp::class.java.getResourceAsStream("/site/ios.html")!!.use { it.readBytes().decodeToString() }
}

/** How to put the game on an iPhone without the App Store: Sideloadly with one's own Apple ID. */
fun iosPage(base: String): String = iosTemplate.replace("{{BASE}}", esc(base)).replace("{{SITE}}", SITE_URL)

private val privacyTemplate: String by lazy {
    LatestApp::class.java.getResourceAsStream("/site/privacy.html")!!.use { it.readBytes().decodeToString() }
}

/** What the game keeps and how to have it deleted (also the page Google and Facebook link to). */
fun privacyPage(): String = privacyTemplate.replace("{{SITE}}", SITE_URL)

private val termsTemplate: String by lazy {
    LatestApp::class.java.getResourceAsStream("/site/terms.html")!!.use { it.readBytes().decodeToString() }
}

/** The rules of using the game, ads included (what the stores link to beside the privacy page). */
fun termsPage(): String = termsTemplate.replace("{{SITE}}", SITE_URL)
