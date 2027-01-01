package com.teera.room

import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * One ad the developer runs (on Facebook, Instagram, TikTok...), with its own link: /a/CODE.
 * The ad platform alone knows how many saw it and watched it to the end, so those two are
 * typed in on the page; clicks, downloads and installs the server counts itself.
 */
@Serializable
data class AdCampaign(
    val code: String,
    val name: String,
    /** Where it runs: facebook, instagram, tiktok, google, other. */
    val platform: String = "",
    /** Saw the ad, from the ad platform's numbers. */
    val views: Long = 0,
    /** Watched it to the end, from the ad platform's numbers. */
    val fullViews: Long = 0,
    /** What it cost, as typed (any currency). */
    val spend: String = "",
    val created: Long = 0,
)

/** One step of the way from an ad to a player: people who [kind] (click, download, install, played) from [campaign]. */
@Serializable
data class AdCount(val campaign: String, val kind: String, val people: Int, val times: Int = 0)

/** An ad and what came of it, for the page. */
@Serializable
data class AdRow(
    val ad: AdCampaign,
    val clicks: Int = 0,
    val downloads: Int = 0,
    val installs: Int = 0,
    /** Of those installs, how many sat at a table at least once. */
    val played: Int = 0,
)

@Serializable
data class AdsAnswer(val ads: List<AdRow>, val inGame: InGameAd = InGameAd())

/** The ad shown inside the game between games (AdOverlay), as the ads page names it. */
const val IN_GAME_AD = "ingame"
val IN_GAME_AD_STEPS = setOf("seen", "full", "click")

/** The in-game ad: people and times it was seen, watched to the end, and clicked. */
@Serializable
data class InGameAd(
    val seenPeople: Int = 0, val seenTimes: Int = 0,
    val fullPeople: Int = 0, val fullTimes: Int = 0,
    val clickPeople: Int = 0, val clickTimes: Int = 0,
)

object Ads {
    /** The settings key the ads are kept under. */
    const val KEY = "ads"

    /** A click counts for a download or install from the same address within this long. */
    const val WINDOW_MS = 24 * 60 * 60_000L

    /** An install is a player id first seen no longer ago than this (the app's first opening). */
    const val NEW_PLAYER_MS = 30 * 60_000L

    private val list = ListSerializer(AdCampaign.serializer())

    fun parse(saved: String?): List<AdCampaign> =
        runCatching { com.teera.core.Protocol.json.decodeFromString(list, saved.orEmpty()) }.getOrDefault(emptyList())

    fun encode(ads: List<AdCampaign>): String = com.teera.core.Protocol.json.encodeToString(list, ads)

    /** A link's code: letters and digits only, short. */
    fun cleanCode(code: String): String = code.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.take(12).lowercase()

    fun newCode(taken: Set<String>): String {
        val letters = "abcdefghjkmnpqrstuvwxyz23456789"
        while (true) {
            val code = (1..5).map { letters.random() }.joinToString("")
            if (code !in taken) return code
        }
    }

    /**
     * Who is asking, without keeping their address: a hash of it. Render puts the caller's
     * address first in X-Forwarded-For.
     */
    fun visitorOf(call: ApplicationCall): String {
        val ip = call.request.header("X-Forwarded-For")?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
            ?: call.request.origin.remoteHost
        return visitor(ip)
    }

    fun visitor(ip: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest("teera-ads|$ip".toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    /** The kind of device a browser is on, from its User-Agent. */
    fun deviceOf(agent: String?): String {
        val a = agent.orEmpty()
        return when {
            a.contains("Android", ignoreCase = true) -> "android"
            a.contains("iPhone") || a.contains("iPad") || a.contains("iPod") -> "ios"
            a.contains("Windows") -> "windows"
            else -> "other"
        }
    }

    fun inGame(counts: List<AdCount>): InGameAd {
        fun c(kind: String) = counts.firstOrNull { it.campaign == IN_GAME_AD && it.kind == kind }
        return InGameAd(
            c("seen")?.people ?: 0, c("seen")?.times ?: 0,
            c("full")?.people ?: 0, c("full")?.times ?: 0,
            c("click")?.people ?: 0, c("click")?.times ?: 0,
        )
    }

    /** Each ad with its counts, newest ad first. */
    fun rows(ads: List<AdCampaign>, counts: List<AdCount>): List<AdRow> {
        fun count(code: String, kind: String) = counts.firstOrNull { it.campaign == code && it.kind == kind }?.people ?: 0
        return ads.sortedByDescending { it.created }.map { ad ->
            AdRow(ad, count(ad.code, "click"), count(ad.code, "download"), count(ad.code, "install"), count(ad.code, "played"))
        }
    }
}

/**
 * /a/CODE: what an ad links to. The click is counted, then the visitor lands on the game's
 * page. An unknown code still lands there, uncounted.
 */
fun Route.adLinks(records: Records) {
    get("/a/{code}") {
        val code = Ads.cleanCode(call.parameters["code"].orEmpty())
        val known = code.isNotEmpty() && Ads.parse(records.loadSettings()[Ads.KEY]).any { it.code == code }
        if (known) records.adEvent("click", code, Ads.visitorOf(call), Ads.deviceOf(call.request.header("User-Agent")))
        call.respondRedirect("/download")
    }
}

/** A download from the game's page: counted for the ad clicked from the same address, if any. */
internal fun ApplicationCall.adDownload(records: Records, platform: String) {
    if (records === Records.NONE) return
    records.adFollow("download", Ads.visitorOf(this), platform)
}
