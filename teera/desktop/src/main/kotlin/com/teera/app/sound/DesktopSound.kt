package com.teera.app.sound

import com.teera.app.DesktopPrefs
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlin.math.log10
import kotlin.random.Random

/** Something the table wants heard. */
enum class Cue {
    CLACK, SLIDE, KNOCK, YOUR_TURN, TEERA, X, BLOCKED, MATCH_WON, MATCH_LOST,
    EMOTE_GULP, EMOTE_DRUMROLL, EMOTE_SAD, EMOTE_SLAP, EMOTE_NO_WAY, EMOTE_CLINK, EMOTE_WHOOSH,
    STK_SNOWBALL, STK_TEA, STK_COLD, STK_FIREWORKS, STK_SNOWMAN, STK_GIFT,
    STK_SLAM, STK_CROWN, STK_ROCKET, STK_HEART, STK_SHH, STK_COINS,
}

/** Which of the two pieces of music suits the table right now. */
enum class Mood { CALM, TENSE }

/**
 * Plays the game on a computer: the phone's own sounds (as WAV, which Java plays without
 * help), through javax.sound, and the game's own recorded voice for the spoken lines.
 */
class SoundEngine(private val prefs: DesktopPrefs) {

    private class Sample(val format: AudioFormat, val bytes: ByteArray)

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "teera-sound").apply { isDaemon = true } }

    private fun load(name: String): Sample? = runCatching {
        val url = javaClass.getResource("/sounds/$name.wav") ?: return null
        AudioSystem.getAudioInputStream(url.openStream().buffered()).use { stream ->
            Sample(stream.format, stream.readAllBytes())
        }
    }.getOrNull()

    private val effects: Map<Cue, List<Sample>> by lazy {
        mapOf(
            Cue.CLACK to listOf("sfx_clack_0", "sfx_clack_1", "sfx_clack_2"),
            Cue.SLIDE to listOf("sfx_slide"),
            Cue.KNOCK to listOf("sfx_knock"),
            Cue.YOUR_TURN to listOf("sfx_turn"),
            Cue.TEERA to listOf("sfx_teera"),
            Cue.X to listOf("sfx_x"),
            Cue.BLOCKED to listOf("sfx_blocked"),
            Cue.MATCH_WON to listOf("sfx_match_won"),
            Cue.MATCH_LOST to listOf("sfx_match_lost"),
            Cue.EMOTE_GULP to listOf("emote_gulp"),
            Cue.EMOTE_DRUMROLL to listOf("emote_drumroll"),
            Cue.EMOTE_SAD to listOf("emote_sad"),
            Cue.EMOTE_SLAP to listOf("emote_slap"),
            Cue.EMOTE_NO_WAY to listOf("emote_no_way"),
            Cue.EMOTE_CLINK to listOf("emote_clink"),
            Cue.EMOTE_WHOOSH to listOf("emote_whoosh"),
            Cue.STK_SNOWBALL to listOf("stk_snowball"),
            Cue.STK_TEA to listOf("stk_tea"),
            Cue.STK_COLD to listOf("stk_cold"),
            Cue.STK_FIREWORKS to listOf("stk_fireworks"),
            Cue.STK_SNOWMAN to listOf("stk_snowman"),
            Cue.STK_GIFT to listOf("stk_gift"),
            Cue.STK_SLAM to listOf("stk_slam"),
            Cue.STK_CROWN to listOf("stk_crown"),
            Cue.STK_ROCKET to listOf("stk_rocket"),
            Cue.STK_HEART to listOf("stk_heart"),
            Cue.STK_SHH to listOf("stk_shh"),
            Cue.STK_COINS to listOf("stk_coins"),
        ).mapValues { (_, names) -> names.mapNotNull(::load) }
    }

    /** How loud each kind of sound sits in the mix, so a clack never drowns a teera. */
    private val levels = mapOf(
        Cue.CLACK to 0.75f, Cue.SLIDE to 0.6f, Cue.KNOCK to 0.85f, Cue.YOUR_TURN to 0.45f,
    )

    init {
        // Read the sounds now, off the window's thread, so the first clack is not late.
        worker.execute { effects.size }
    }

    var effectsOn: Boolean = prefs.getBoolean("sound.effects", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("sound.effects", value).apply()
        }

    var musicOn: Boolean = prefs.getBoolean("sound.music", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("sound.music", value).apply()
            if (value) startMusic() else stopMusic()
        }

    private fun open(sample: Sample, level: Float): Clip? = runCatching {
        val clip = AudioSystem.getClip()
        clip.open(AudioInputStream(ByteArrayInputStream(sample.bytes), sample.format, sample.bytes.size.toLong() / sample.format.frameSize))
        if (level < 1f && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            val gain = clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
            gain.value = (20f * log10(level.coerceAtLeast(0.01f))).coerceIn(gain.minimum, gain.maximum)
        }
        clip
    }.getOrNull()

    fun play(cue: Cue) {
        if (!effectsOn) return
        worker.execute {
            val samples = effects[cue].orEmpty()
            if (samples.isEmpty()) return@execute
            val clip = open(samples[Random.nextInt(samples.size)], levels[cue] ?: 1f) ?: return@execute
            clip.addLineListener { event -> if (event.type == LineEvent.Type.STOP) clip.close() }
            clip.start()
        }
    }

    /** Plays a recording by name at [level], if the game has one of that name. */
    private fun playNamed(name: String, level: Float) = worker.execute {
        val sample = named.getOrPut(name) { load(name) } ?: return@execute
        val clip = open(sample, level) ?: return@execute
        clip.addLineListener { event -> if (event.type == LineEvent.Type.STOP) clip.close() }
        clip.start()
    }

    private val named = HashMap<String, Sample?>()

    /** Says a line in the game's own recorded voice. */
    @Suppress("UNUSED_PARAMETER")
    fun say(key: String, text: String) {
        if (effectsOn) playNamed("voice_$key", 1f)
    }

    // -- the café around the table ------------------------------------------

    var cafeOn: Boolean = prefs.getBoolean("sound.cafe", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("sound.cafe", value).apply()
            if (value && atTable) cafe.open() else cafe.close()
        }

    @Volatile private var murmur: Clip? = null
    private var atTable = false

    private val cafe = Cafe(
        play = { name, level -> if (effectsOn) playNamed(name, level) },
        loop = { on ->
            worker.execute {
                murmur?.run { runCatching { stop() }; close() }
                murmur = if (on) load("amb_cafe")?.let { open(it, Cafe.MURMUR_LEVEL) }?.apply { loop(Clip.LOOP_CONTINUOUSLY) } else null
            }
        },
    )

    @Volatile private var adSound: Clip? = null

    /** The ad's sound between games (ui/AdOverlay.kt), on with it and off when it ends. */
    fun adAudio(on: Boolean) = worker.execute {
        adSound?.run { runCatching { stop() }; close() }
        adSound = if (on && effectsOn) load("ad_audio")?.let { open(it, 1f) }?.apply { start() } else null
    }

    @Volatile private var houseSound: Clip? = null

    /** The sound of a video uploaded from the admin page (item 26, a WAV); null stops it. */
    fun houseAudio(wav: ByteArray?, fromMs: Long = 0) = worker.execute {
        houseSound?.run { runCatching { stop() }; close() }
        houseSound = null
        if (wav == null || !effectsOn) return@execute
        houseSound = runCatching {
            AudioSystem.getAudioInputStream(ByteArrayInputStream(wav)).use { stream ->
                open(Sample(stream.format, stream.readAllBytes()), 1f)?.apply { if (fromMs > 0) microsecondPosition = fromMs * 1000; start() }
            }
        }.getOrNull()
    }

    /** A sound of the café the server sent to the whole table. */
    fun cafeSound(name: String) = cafe.heard(name)

    /** At the table the music plays and the café is open; anywhere else, neither. */
    fun table(on: Boolean) {
        atTable = on
        if (on) startMusic() else stopMusic()
        if (on && cafeOn) cafe.open() else cafe.close()
    }

    // -- music --------------------------------------------------------------

    @Volatile private var music: Clip? = null
    @Volatile private var playing = false
    private var mood = Mood.CALM

    fun setMood(next: Mood) {
        if (next == mood && playing) return
        mood = next
        if (musicOn && playing) {
            stopMusic()
            startMusic()
        }
    }

    fun startMusic() {
        if (!musicOn || playing) return
        playing = true
        val track = if (mood == Mood.TENSE) "music_tense" else if (com.teera.app.ui.theme.Looks.skin == com.teera.app.ui.theme.Skin.WINTER) "music_winter" else "music_calm"
        worker.execute {
            if (!playing || music != null) return@execute
            val sample = load(track) ?: return@execute
            music = open(sample, 0.32f)?.apply { loop(Clip.LOOP_CONTINUOUSLY) }
        }
    }

    fun stopMusic() {
        playing = false
        worker.execute {
            music?.run {
                runCatching { stop() }
                close()
            }
            music = null
        }
    }

    fun release() {
        stopMusic()
        cafe.close()
        worker.shutdown()
    }
}
