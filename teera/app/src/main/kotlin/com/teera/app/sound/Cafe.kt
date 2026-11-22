package com.teera.app.sound

import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The café around the table (الهوسة): a murmur that never stops, and now and then a
 * hookah, a tea glass, somebody at another table calling «طيرة», or a man losing his
 * temper. None of it follows this table's game, so it gives nothing away about anybody's
 * tiles; it only makes the room feel full.
 *
 * Each platform's sound engine hands over how to [play] one recording at a level and how
 * to [loop] the murmur, and says when the café opens and closes.
 */
class Cafe(
    private val play: (name: String, level: Float) -> Unit,
    private val loop: (on: Boolean) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var running: Job? = null

    fun open() {
        if (running?.isActive == true) return
        loop(true)
        running = scope.launch {
            delay(Random.nextLong(6_000, 14_000))
            while (isActive) {
                happen()
                delay(Random.nextLong(MIN_GAP_MS, MAX_GAP_MS))
            }
        }
    }

    fun close() {
        running?.cancel()
        running = null
        loop(false)
    }

    private suspend fun happen() {
        val roll = Random.nextInt(100)
        when {
            roll < 40 -> play(FAR_LINES.random(), FAR_LEVEL)
            roll < 60 -> play("amb_hookah", THING_LEVEL)
            roll < 80 -> play("amb_tea", THING_LEVEL)
            roll < 88 -> {
                // A man at another table loses his temper: a fist on the table, then words.
                play("far_slam", FAR_LEVEL)
                delay(450)
                play(ANGRY.random(), FAR_LEVEL)
            }
            else -> Unit // a quiet spell
        }
    }

    companion object {
        /** The murmur's level under everything else. */
        const val MURMUR_LEVEL = 0.22f
        private const val FAR_LEVEL = 0.55f
        private const val THING_LEVEL = 0.35f
        private const val MIN_GAP_MS = 12_000L
        private const val MAX_GAP_MS = 32_000L

        private val FAR_LINES = listOf(
            "far_teera", "far_barto", "far_sadd", "far_tilab_tinti",
            "far_ablaa", "far_afya", "far_sheel", "far_khatla",
        )
        private val ANGRY = listOf("far_angry_1", "far_angry_2", "far_angry_3")
    }
}
