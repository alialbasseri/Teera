package com.teera.core

import kotlin.random.Random

/**
 * What happens in the café around the table (الهوسة), one moment at a time: a man at
 * another table calling «طيرة», a hookah, a tea glass, now and then somebody losing his
 * temper. In a room on the server the server picks the moments and everybody at the
 * table hears each one together; on a phone's own table the phone picks them itself.
 * None of it follows the game, so it tells nobody anything about the tiles.
 */
object CafeScript {
    /** One sound, [afterMs] after the moment starts. */
    data class Sound(val name: String, val afterMs: Long = 0)

    const val MIN_GAP_MS = 12_000L
    const val MAX_GAP_MS = 32_000L

    /** How long the room is quiet before the first moment. */
    fun firstGap(random: Random = Random): Long = random.nextLong(6_000, 14_000)

    fun nextGap(random: Random = Random): Long = random.nextLong(MIN_GAP_MS, MAX_GAP_MS)

    /** The next moment: nothing (a quiet spell), or one or two sounds. */
    fun next(random: Random = Random): List<Sound> {
        val roll = random.nextInt(100)
        return when {
            roll < 40 -> listOf(Sound(FAR_LINES.random(random)))
            roll < 60 -> listOf(Sound("amb_hookah"))
            roll < 80 -> listOf(Sound("amb_tea"))
            // A fist on the table, then the words.
            roll < 88 -> listOf(Sound("far_slam"), Sound(ANGRY.random(random), afterMs = 450))
            else -> emptyList()
        }
    }

    /** How loud a sound sits under the game: voices from the far tables a little above the things. */
    fun level(name: String): Float = if (name.startsWith("far_")) 0.55f else 0.35f

    private val FAR_LINES = listOf(
        "far_teera", "far_barto", "far_sadd", "far_tilab_tinti",
        "far_ablaa", "far_afya", "far_sheel", "far_khatla",
    )
    private val ANGRY = listOf("far_angry_1", "far_angry_2", "far_angry_3")

    /** Every sound the café uses, so each platform can be sure it ships them. */
    val ALL: List<String> = FAR_LINES + ANGRY + listOf("amb_hookah", "amb_tea", "far_slam")
}
