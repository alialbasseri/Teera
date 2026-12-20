package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.FrameFacts
import com.teera.core.Frames
import com.teera.core.PublicProfile
import com.teera.core.ServerMessage
import com.teera.core.Training

/**
 * The public profile, likes, gifts and frames (points 5, 10, 18). Everything is decided here,
 * on the server: what a player owns, how much may be given, and who already liked whom today.
 */
class ProfileDesk(
    private val records: Records,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private fun today() = GameClock.day(clock())

    suspend fun profile(asker: String, target: String, name: String = "", avatar: String = "", code: String = ""): PublicProfile? {
        val record = records.recordOf(target)
        val daily = records.dailyNow(target)
        val (likes, likedToday) = records.likesOf(target, asker, today())
        val mine = asker == target
        val owned = if (mine) owned(target) else emptySet()
        return PublicProfile(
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
        )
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

    /** Buys a dinar frame (at the catalog's price) and wears it. */
    suspend fun buy(playerId: String, frame: String): ServerMessage.ProfileAnswer {
        val def = Frames.byId(frame)?.takeIf { it.how == "dinar" } ?: return ServerMessage.ProfileAnswer("frame", false, "locked", playerId)
        records.buyWithDinars(playerId, Frames.item(def.id), def.price) ?: return ServerMessage.ProfileAnswer("frame", false, "dinars", playerId)
        return wear(playerId, def.id)
    }

    companion object {
        fun frameKey(playerId: String) = "frame:$playerId"
    }
}
