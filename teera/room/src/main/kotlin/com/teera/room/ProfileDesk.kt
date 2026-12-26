package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.FrameFacts
import com.teera.core.Frames
import com.teera.core.Pins
import com.teera.core.PublicProfile
import com.teera.core.ServerMessage
import com.teera.core.Store
import com.teera.core.StoreRules
import com.teera.core.Training

/**
 * The public profile, likes, gifts and frames (points 5, 10, 18). Everything is decided here,
 * on the server: what a player owns, how much may be given, and who already liked whom today.
 */
class ProfileDesk(
    private val records: Records,
    private val clock: () -> Long = System::currentTimeMillis,
    /** The store's rules from the admin page, for the free frames under the locks (review item 12). */
    private val rules: () -> StoreRules = { StoreRules() },
    /** Where a player stands on the road and in the league (ProgressBook), for the profile's numbers. */
    private val progressOf: suspend (String) -> PlayerProgress? = { null },
) {
    private fun today() = GameClock.day(clock())

    suspend fun profile(asker: String, target: String, name: String = "", avatar: String = "", code: String = ""): PublicProfile? {
        val record = records.recordOf(target)
        val daily = records.dailyNow(target)
        val (likes, likedToday) = records.likesOf(target, asker, today())
        val mine = asker == target
        val owned = if (mine) owned(target) else emptySet()
        val progress = runCatching { progressOf(target) }.getOrNull()
        val shown = PublicProfile(
            playerId = target,
            name = name,
            avatar = avatar,
            code = code,
            frame = frameOf(target),
            record = record?.copy(recent = record.recent.take(5)),
            cups = daily?.cups ?: 0,
            streak = daily?.streak ?: 0,
            training = Training.of(records.trainingWins(target)),
            likes = likes,
            likedToday = likedToday,
            gifts = records.giftsTo(target),
            frames = Frames.ALL.map { it.id }.filter { it in owned },
            mine = mine,
            leagueTier = progress?.tier ?: 0,
            stars = progress?.stars ?: 0,
            bestStreak = maxOf(daily?.best ?: 0, daily?.streak ?: 0),
            vsYou = if (mine) null else records.headToHead(asker, target)?.takeIf { it.won + it.lost + it.together > 0 },
            partner = records.favouritePartner(target)?.takeIf { it.matches >= 2 },
        )
        return shown.copy(pins = Pins.clean(pinsOf(target), shown))
    }

    /** What [playerId] pinned, as kept. */
    suspend fun pinsOf(playerId: String): List<String> =
        records.loadBlob(pinsKey(playerId)).orEmpty().split("\n").filter { it.isNotBlank() }

    /** Pins [pins] (up to Pins.MAX of what the player holds) to the top of their profile. */
    suspend fun pin(playerId: String, pins: List<String>): ServerMessage.ProfileAnswer {
        val held = profile(playerId, playerId) ?: return ServerMessage.ProfileAnswer("pins", false, "", playerId)
        val kept = Pins.clean(pins.map { it.take(40) }, held.copy(pins = emptyList()))
        records.saveBlob(pinsKey(playerId), kept.joinToString("\n"))
        return ServerMessage.ProfileAnswer("pins", true, kept.joinToString("\n"), playerId)
    }

    suspend fun owned(playerId: String): Set<String> {
        val opened = records.wallet(playerId)?.second.orEmpty().toSet()
        val record = records.recordOf(playerId)
        val best = records.dailyNow(playerId)?.best ?: 0
        return Frames.owned(
            FrameFacts(
                opened = opened,
                titles = record?.titles.orEmpty().toSet(),
                bestStreak = best,
                wins = record?.wins ?: 0,
                teeras = record?.teeras ?: 0,
                rank = record?.rank ?: 0,
                rules = rules(),
            ),
        )
    }

    suspend fun frameOf(playerId: String): String = records.loadBlob(frameKey(playerId)).orEmpty()

    suspend fun like(liker: String, target: String): ServerMessage.ProfileAnswer =
        when {
            liker == target -> ServerMessage.ProfileAnswer("like", false, "self", target)
            records.like(liker, target, today()) -> {
                records.track(Tallies.TAP, "like|sent", liker)
                ServerMessage.ProfileAnswer("like", true, playerId = target)
            }
            else -> ServerMessage.ProfileAnswer("like", false, "today", target)
        }

    suspend fun gift(giver: String, target: String, dinars: Int, config: AppConfig): ServerMessage.ProfileAnswer {
        if (!config.features.gifts) return ServerMessage.ProfileAnswer("gift", false, "off", target)
        if (giver == target || dinars !in config.gifts.choices) return ServerMessage.ProfileAnswer("gift", false, "amount", target)
        val why = records.giveDinars(giver, target, dinars, today(), config.gifts.perDay)
        if (why == null) {
            records.track(Tallies.SPENT, "gift", giver, dinars.toLong())
            records.track(Tallies.EARNED, "gift", target, dinars.toLong())
        }
        return ServerMessage.ProfileAnswer("gift", why == null, why.orEmpty(), target)
    }

    /** Wears [frame] if the player owns it; "" takes it off. */
    suspend fun wear(playerId: String, frame: String): ServerMessage.ProfileAnswer {
        if (frame.isNotEmpty() && frame !in owned(playerId)) return ServerMessage.ProfileAnswer("frame", false, "locked", playerId)
        records.saveBlob(frameKey(playerId), frame)
        return ServerMessage.ProfileAnswer("frame", true, frame, playerId)
    }

    /**
     * Buys a frame the store sells (a dinar one, or a free one locked for a newcomer) at the price
     * the store page shows, the day's deal taken off, and wears it.
     */
    suspend fun buy(playerId: String, frame: String): ServerMessage.ProfileAnswer {
        val def = Frames.byId(frame)?.takeIf { it.how == "dinar" || it.how == "free" } ?: return ServerMessage.ProfileAnswer("frame", false, "locked", playerId)
        if (def.id in owned(playerId)) return wear(playerId, def.id)
        val now = clock()
        val rules = rules()
        val item = Store.item(Frames.item(def.id))?.takeIf { Store.forSale(it, rules, now) } ?: return ServerMessage.ProfileAnswer("frame", false, "locked", playerId)
        records.buyWithDinars(playerId, item.id, Store.priceToday(item, rules, Store.dayOf(now))) ?: return ServerMessage.ProfileAnswer("frame", false, "dinars", playerId)
        return wear(playerId, def.id)
    }

    companion object {
        fun frameKey(playerId: String) = "frame:$playerId"
        fun pinsKey(playerId: String) = "pins:$playerId"
    }
}
