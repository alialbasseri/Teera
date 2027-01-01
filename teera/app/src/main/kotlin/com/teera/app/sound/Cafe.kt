package com.teera.app.sound

import com.teera.core.CafeScript
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The café around the table (الهوسة): a murmur that never stops, and the moments of
 * [CafeScript] over it. In a room on the server the server picks the moments and every
 * phone at the table plays each one as it arrives ([heard]), so everybody hears the man at
 * the next table lose his temper together. With no server picking (a table against the
 * bots, or on the Wi-Fi) this phone picks them itself.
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
    private var open = false

    /** When the server last sent a moment; while it keeps sending, this phone picks none. */
    private var serverAt = 0L

    fun open() {
        if (running?.isActive == true) return
        open = true
        loop(true)
        running = scope.launch {
            delay(CafeScript.firstGap())
            while (isActive) {
                if (com.teera.app.uptimeMillis() - serverAt > SERVER_QUIET_MS) happen(CafeScript.next())
                delay(CafeScript.nextGap())
            }
        }
    }

    fun close() {
        open = false
        running?.cancel()
        running = null
        loop(false)
    }

    /** A moment the server sent to the whole table. */
    fun heard(name: String) {
        serverAt = com.teera.app.uptimeMillis()
        if (open) hear(name)
    }

    /** Plays one moment's sound; the hookah's bubbling also sends a breath of smoke over the table. */
    private fun hear(name: String) {
        play(name, CafeScript.level(name))
        if (name == HOOKAH) com.teera.app.ui.CafeSmoke.bubbled()
    }

    private suspend fun happen(moment: List<CafeScript.Sound>) {
        var at = 0L
        for (sound in moment) {
            delay(sound.afterMs - at)
            at = sound.afterMs
            hear(sound.name)
        }
    }

    companion object {
        /** The murmur's level under everything else. */
        const val MURMUR_LEVEL = 0.22f

        private const val HOOKAH = "amb_hookah"

        /** Longer than the server's longest gap: past this, the server has stopped picking. */
        private const val SERVER_QUIET_MS = CafeScript.MAX_GAP_MS + 20_000L
    }
}
