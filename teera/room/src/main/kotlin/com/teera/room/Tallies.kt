package com.teera.room

import com.teera.core.AdSpot
import com.teera.core.HouseAd
import com.teera.core.HouseKinds

/*
 * The developer's own numbers, kept by the game's server and nobody else's (store rules): what
 * is counted is the player id the game gave, never an advertising id or a fingerprint of the
 * phone; nothing is sold or shared, and deleting the account deletes its tallies.
 */
object Tallies {
    /** Opened the app (dim: platform). */
    const val OPEN = "open"
    /** The build opened (dim: platform:build). */
    const val BUILD = "build"
    /** The country the phone is set to (dim: two letters). */
    const val REGION = "region"
    /** Minutes of a sitting (dim: platform; times: minutes). */
    const val MINUTES = "minutes"
    /** Something seen or tapped in the app (dim: what:step). */
    const val TAP = "tap"
    /** A notification sent from the admin page (dim: kind). */
    const val PUSHED = "pushed"
    /** Dinars earned and spent (dim: where from or what for; times: dinars). */
    const val EARNED = "earned"
    const val SPENT = "spent"
    /** A match played with people, against bots, quick play (dim: kind). */
    const val PLAYED = "played"
    /** A sound or sticker sent at a table (dim: its name, "GULP"). */
    const val EMOTE = "emote"

    private val WHAT = Regex("[a-z]{2,12}(:[A-Za-z0-9_-]{1,24})?")
    private val STEPS = setOf("seen", "click", "close", "full", "done", "open", "share", "skip", "join")

    /** "what:step" for a tap the app sent, or null when it is not one the page counts. */
    fun tap(what: String, step: String): String? =
        if (what.matches(WHAT) && step in STEPS) "$what|$step".take(40) else null

    /** Two capital letters, or null. */
    fun region(code: String): String? = code.trim().uppercase().takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } }
}

/** The game's own ads: their pictures in the books, and cleaning what the page sends. */
object HouseAds {
    /** The biggest picture the page may upload, as base64 characters (about 450 KB). */
    const val MAX_PICTURE = 600_000

    fun pictureKey(id: String) = "hadimg:$id"

    /** The biggest video the page may upload: its frames packed ("TEAD") and its sound, as base64 characters (about 4 MB). */
    const val MAX_VIDEO = 5_600_000

    fun videoKey(id: String) = "hadvid:$id"

    /**
     * Item 26: once an hour, how much each design is picked from how often it is tapped
     * ([com.teera.core.AdPlanner.boosts]) over two weeks; kept in memory and sent with the
     * settings, never saved (the counts are in the books).
     */
    suspend fun boostLoop(records: Records, admin: AdminState) {
        kotlinx.coroutines.delay(30_000)
        while (true) {
            runCatching {
                val tallies = records.tallies(14).filter { it.name == "tap" && it.dim.startsWith("house:") }
                fun count(step: String) = tallies.filter { it.dim.endsWith("|$step") }
                    .groupBy { it.dim.removePrefix("house:").substringBefore('|') }.mapValues { (_, t) -> t.sumOf { it.times } }
                val app = admin.settings.app
                val boost = com.teera.core.AdPlanner.boosts(app.houseAds, count("seen"), count("click"))
                if (boost != app.houseBoost) admin.settings = admin.settings.copy(app = admin.settings.app.copy(houseBoost = boost))
            }
            kotlinx.coroutines.delay(60 * 60_000L)
        }
    }

    /** What an app gets when it asks for an ad's picture or video by id: its video's frames if it has one, else its picture. */
    suspend fun media(records: Records, askedId: String): com.teera.core.ServerMessage.HouseAdPicture {
        val id = cleanId(askedId)
        val saved = if (id.isEmpty()) null else records.loadBlob(videoKey(id)) ?: records.loadBlob(pictureKey(id))
        return com.teera.core.ServerMessage.HouseAdPicture(id, saved.orEmpty())
    }

    /** A packed video as AdOverlay plays it: "TEAD", frames a second, the count, then each JPEG after its length. */
    fun isVideoPack(bytes: ByteArray): Boolean {
        if (bytes.size < 14 || String(bytes, 0, 4, Charsets.US_ASCII) != "TEAD") return false
        val fps = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
        val count = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
        if (fps !in 1..30 || count !in 1..900) return false
        var at = 10
        repeat(count) {
            if (at + 4 > bytes.size) return false
            val length = ((bytes[at].toInt() and 0xFF) shl 24) or ((bytes[at + 1].toInt() and 0xFF) shl 16) or
                ((bytes[at + 2].toInt() and 0xFF) shl 8) or (bytes[at + 3].toInt() and 0xFF)
            at += 4
            if (length <= 0 || at + length > bytes.size) return false
            if (bytes[at] != 0xFF.toByte() || bytes[at + 1] != 0xD8.toByte()) return false
            at += length
        }
        if (at == bytes.size) return true
        // Its sound after the frames (item 26): "AUD1", the length, then a WAV.
        if (at + 8 > bytes.size || String(bytes, at, 4, Charsets.US_ASCII) != "AUD1") return false
        val sound = ((bytes[at + 4].toInt() and 0xFF) shl 24) or ((bytes[at + 5].toInt() and 0xFF) shl 16) or
            ((bytes[at + 6].toInt() and 0xFF) shl 8) or (bytes[at + 7].toInt() and 0xFF)
        return sound in 45..2_000_000 && at + 8 + sound == bytes.size && String(bytes, at + 8, 4, Charsets.US_ASCII) == "RIFF"
    }

    fun cleanId(id: String): String = id.filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(24)

    fun clean(ads: List<HouseAd>): List<HouseAd> = ads.mapNotNull { ad ->
        val id = cleanId(ad.id).ifEmpty { return@mapNotNull null }
        ad.copy(
            id = id,
            name = ad.name.trim().take(60),
            kind = ad.kind.takeIf { it == HouseKinds.IMAGE || it == HouseKinds.VIDEO || it in HouseKinds.BUILTIN } ?: HouseKinds.IMAGE,
            link = ad.link.trim().takeIf { it.isEmpty() || it.startsWith("https://") || it.startsWith("http://") }?.take(300).orEmpty(),
            button = ad.button.trim().take(20).ifEmpty { "افتح" },
            weight = ad.weight.coerceIn(0, 100),
            spots = ad.spots.filter { it in AdSpot.ALL }.toSet().ifEmpty { setOf(AdSpot.BETWEEN) },
            platforms = ad.platforms.filter { it in setOf("android", "ios", "windows", "web") }.toSet(),
            perDay = ad.perDay.coerceIn(0, 50),
            ratio = ad.ratio.coerceIn(0.3f, 8f),
            campaign = cleanId(ad.campaign).take(20),
            media = ad.media.coerceAtLeast(-1),
        )
    }.distinctBy { it.id }.take(60)
}

/** Players' photos kept with them (point 9): by id, in the books; a hash in memory saves rewriting the same one. */
object Photos {
    fun key(playerId: String) = "photo:${playerId.take(64)}"
    private val last = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** True the first time this server sees [photo] for [playerId] (so it is saved once). */
    fun changed(playerId: String, photo: String): Boolean = last.put(playerId, photo.hashCode()) != photo.hashCode()

    fun forget(playerId: String) { last.remove(playerId) }
}

/**
 * The books with the economy counted: every dinar given and spent goes into the tallies
 * (Tallies.EARNED / SPENT), so the admin page sees how the economy moves, by day.
 */
class CountedRecords(private val inner: Records) : Records by inner {
    override suspend fun addDinars(playerId: String, dinars: Int): Int? = inner.addDinars(playerId, dinars).also {
        if (it != null && dinars > 0) inner.track(Tallies.EARNED, "all", playerId, dinars.toLong())
    }

    override suspend fun spendDinars(playerId: String, dinars: Int): Int? = inner.spendDinars(playerId, dinars).also {
        if (it != null && dinars > 0) inner.track(Tallies.SPENT, "all", playerId, dinars.toLong())
    }

    override suspend fun giftItem(from: String, to: String, item: String, price: Int): Pair<Int, List<String>>? = inner.giftItem(from, to, item, price).also {
        if (it != null && price > 0) inner.track(Tallies.SPENT, "all", from, price.toLong())
    }

    override suspend fun buyWithDinars(playerId: String, item: String, price: Int): Pair<Int, List<String>>? {
        val before = inner.wallet(playerId)
        val after = inner.buyWithDinars(playerId, item, price)
        if (after != null && price > 0 && before != null && item !in before.second) {
            inner.track(Tallies.SPENT, item.substringBefore(':').take(20), playerId, price.toLong())
        }
        return after
    }
}
