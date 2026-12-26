package com.teera.core

import kotlinx.serialization.Serializable

/**
 * Teera's own pages on social media (item 30, Ali 20 Dec 2026): shown inside the game on the
 * profile page (never on the home), every one set from the admin page: which show, in which
 * order, and their addresses. Nothing shows until a page has an address and is switched on,
 * so the game ships with the card hidden until Ali opens the accounts.
 */
@Serializable
data class SocialLink(
    /** One of [SocialPlatforms.ALL]. */
    val id: String,
    /** The page's https address, e.g. https://www.instagram.com/teera.game */
    val url: String = "",
    val on: Boolean = false,
)

@Serializable
data class Social(
    /** The whole card on the profile page. */
    val on: Boolean = true,
    /** The card's heading and its line; empty keeps the game's own words. */
    val title: String = "",
    val line: String = "",
    /** In the order the card shows them. */
    val links: List<SocialLink> = SocialPlatforms.ALL.map { SocialLink(it) },
    /**
     * Where «بطولة الأسبوع» is streamed live (YouTube, TikTok, Facebook, Twitch or Kick), from the
     * game's spectator view; empty: no stream. The cup's card and details offer it (item 30).
     */
    val live: String = "",
) {
    /** The cup's stream, when one is set on a streaming site. */
    fun liveUrl(): String? = live.trim().takeIf { SocialPlatforms.isLive(it) }

    /** What the card shows now: switched on, a known platform, and an address on its own site. */
    fun shown(): List<SocialLink> =
        if (!on) emptyList() else links.filter { it.on && SocialPlatforms.fits(it.id, it.url) }.distinctBy { it.id }

    companion object {
        const val TITLE = "تابع طيرة"
        const val LINE = "صفحاتنا الرسمية: الأخبار والتحديات ولقطات الطيرات"
    }
}

object SocialPlatforms {
    const val INSTAGRAM = "instagram"
    const val TIKTOK = "tiktok"
    const val FACEBOOK = "facebook"
    const val YOUTUBE = "youtube"
    const val SNAPCHAT = "snapchat"
    const val TELEGRAM = "telegram"
    const val WHATSAPP = "whatsapp"
    const val DISCORD = "discord"
    const val X = "x"
    const val THREADS = "threads"
    const val TWITCH = "twitch"

    /** The default order: what most players in Iraq use first. */
    val ALL = listOf(INSTAGRAM, TIKTOK, FACEBOOK, YOUTUBE, SNAPCHAT, TELEGRAM, WHATSAPP, DISCORD, X, THREADS, TWITCH)

    /**
     * The name under each mark, as the platform writes it: the brands' rules ask that their names
     * stay in their own letters (Instagram is never written «انستغرام»).
     */
    fun nameOf(id: String): String = when (id) {
        INSTAGRAM -> "Instagram"
        TIKTOK -> "TikTok"
        FACEBOOK -> "Facebook"
        YOUTUBE -> "YouTube"
        SNAPCHAT -> "Snapchat"
        TELEGRAM -> "Telegram"
        WHATSAPP -> "WhatsApp"
        DISCORD -> "Discord"
        X -> "X"
        THREADS -> "Threads"
        TWITCH -> "Twitch"
        else -> id
    }

    /** Each platform's own sites: an address anywhere else is never opened from the game. */
    private val HOSTS = mapOf(
        INSTAGRAM to setOf("instagram.com", "instagr.am"),
        TIKTOK to setOf("tiktok.com"),
        FACEBOOK to setOf("facebook.com", "fb.com", "fb.me"),
        YOUTUBE to setOf("youtube.com", "youtu.be"),
        SNAPCHAT to setOf("snapchat.com"),
        TELEGRAM to setOf("t.me", "telegram.me"),
        WHATSAPP to setOf("whatsapp.com", "wa.me"),
        DISCORD to setOf("discord.gg", "discord.com"),
        X to setOf("x.com", "twitter.com"),
        THREADS to setOf("threads.net", "threads.com"),
        TWITCH to setOf("twitch.tv"),
    )

    /** The sites a cup can be streamed on. */
    private val LIVE_HOSTS = setOf("youtube.com", "youtu.be", "tiktok.com", "facebook.com", "fb.watch", "twitch.tv", "kick.com")

    fun isLive(url: String): Boolean {
        val host = hostOf(url) ?: return false
        return LIVE_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /** The host of an https address, lower case, or null. */
    fun hostOf(url: String): String? {
        val u = url.trim()
        if (!u.startsWith("https://") || u.length > 300 || u.any { it.isWhitespace() || it == '\\' }) return null
        val host = u.removePrefix("https://").substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
        // "@" is fine in the path (tiktok.com/@name) but never before the host (user@site).
        return host.takeIf { it.isNotEmpty() && ':' !in it && '@' !in it }
    }

    /** True when [url] is an https address on the platform's own site (or one of its subdomains). */
    fun fits(id: String, url: String): Boolean {
        val host = hostOf(url) ?: return false
        val own = HOSTS[id] ?: return false
        return own.any { host == it || host.endsWith(".$it") }
    }

    /**
     * What the admin page sent, kept within sense: known platforms once each in the order
     * given, every platform there (new ones added at the end, switched off), addresses on the
     * platform's own site or dropped, short words.
     */
    fun clean(s: Social): Social {
        val given = s.links.filter { it.id in ALL }.distinctBy { it.id }.map { l ->
            val url = l.url.trim().takeIf { fits(l.id, it) }.orEmpty()
            SocialLink(l.id, url, l.on && url.isNotEmpty())
        }
        val missing = ALL.filter { id -> given.none { it.id == id } }.map { SocialLink(it) }
        return Social(
            on = s.on, title = s.title.trim().take(40), line = s.line.trim().take(90), links = given + missing,
            live = s.live.trim().takeIf { isLive(it) }.orEmpty(),
        )
    }
}
