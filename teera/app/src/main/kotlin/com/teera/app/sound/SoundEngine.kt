package com.teera.app.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import com.teera.app.R
import java.util.Locale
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
 * Plays the game.
 *
 * Every sound it uses was synthesised for this app (see tools/sound/synth.py), so none of
 * it carries a licence. Two choices matter beyond that:
 *
 * It never asks for audio focus. A player who has their own music going in another app
 * keeps it: our effects mix in on top, and our own music stays off while theirs plays.
 *
 * Spoken lines look first for a recording named voice_<line> in res/raw, and only fall
 * back to the phone's Arabic voice when there is none. Dropping a friend saying "ابلع"
 * into the project as voice_ablaa.ogg replaces the robot without touching any code.
 */
class SoundEngine(private val context: Context) {

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val pool = SoundPool.Builder()
        .setAudioAttributes(attributes)
        .setMaxStreams(8)
        .build()

    private val effects: Map<Cue, List<Int>> = mapOf(
        Cue.CLACK to listOf(R.raw.sfx_clack_0, R.raw.sfx_clack_1, R.raw.sfx_clack_2),
        Cue.SLIDE to listOf(R.raw.sfx_slide),
        Cue.KNOCK to listOf(R.raw.sfx_knock),
        Cue.YOUR_TURN to listOf(R.raw.sfx_turn),
        Cue.TEERA to listOf(R.raw.sfx_teera),
        Cue.X to listOf(R.raw.sfx_x),
        Cue.BLOCKED to listOf(R.raw.sfx_blocked),
        Cue.MATCH_WON to listOf(R.raw.sfx_match_won),
        Cue.MATCH_LOST to listOf(R.raw.sfx_match_lost),
        Cue.EMOTE_GULP to listOf(R.raw.emote_gulp),
        Cue.EMOTE_DRUMROLL to listOf(R.raw.emote_drumroll),
        Cue.EMOTE_SAD to listOf(R.raw.emote_sad),
        Cue.EMOTE_SLAP to listOf(R.raw.emote_slap),
        Cue.EMOTE_NO_WAY to listOf(R.raw.emote_no_way),
        Cue.EMOTE_CLINK to listOf(R.raw.emote_clink),
        Cue.EMOTE_WHOOSH to listOf(R.raw.emote_whoosh),
        Cue.STK_SNOWBALL to listOf(R.raw.stk_snowball),
        Cue.STK_TEA to listOf(R.raw.stk_tea),
        Cue.STK_COLD to listOf(R.raw.stk_cold),
        Cue.STK_FIREWORKS to listOf(R.raw.stk_fireworks),
        Cue.STK_SNOWMAN to listOf(R.raw.stk_snowman),
        Cue.STK_GIFT to listOf(R.raw.stk_gift),
        Cue.STK_SLAM to listOf(R.raw.stk_slam),
        Cue.STK_CROWN to listOf(R.raw.stk_crown),
        Cue.STK_ROCKET to listOf(R.raw.stk_rocket),
        Cue.STK_HEART to listOf(R.raw.stk_heart),
        Cue.STK_SHH to listOf(R.raw.stk_shh),
        Cue.STK_COINS to listOf(R.raw.stk_coins),
    ).mapValues { (_, resources) -> resources.map { pool.load(context, it, 1) } }

    /** How loud each kind of sound sits in the mix, so a clack never drowns a teera. */
    private val levels = mapOf(
        Cue.CLACK to 0.75f, Cue.SLIDE to 0.6f, Cue.KNOCK to 0.85f, Cue.YOUR_TURN to 0.45f,
    )

    private val prefs = context.getSharedPreferences("teera-sound", Context.MODE_PRIVATE)

    var effectsOn: Boolean = prefs.getBoolean("effects", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("effects", value).apply()
        }

    var musicOn: Boolean = prefs.getBoolean("music", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("music", value).apply()
            if (value) startMusic() else stopMusic()
        }

    var cafeOn: Boolean = prefs.getBoolean("cafe", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("cafe", value).apply()
            if (value && atTable && !paused) cafe.open() else cafe.close()
        }

    // -- effects -----------------------------------------------------------

    fun play(cue: Cue) {
        if (!effectsOn) return
        val ids = effects[cue] ?: return
        val id = ids[Random.nextInt(ids.size)]
        val level = levels[cue] ?: 1f
        // A touch of pitch drift, so the hundredth clack of the night is not the same
        // clack as the first.
        val rate = if (cue == Cue.CLACK) 0.94f + Random.nextFloat() * 0.12f else 1f
        pool.play(id, level, level, 1, 0, rate)
    }

    // -- spoken lines -------------------------------------------------------

    private var voice: TextToSpeech? = null
    private var voiceReady = false

    private fun ensureVoice() {
        if (voice != null) return
        voice = TextToSpeech(context) { status ->
            val engine = voice ?: return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val result = engine.setLanguage(Locale("ar"))
                voiceReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                engine.setSpeechRate(1.05f)
            }
        }
    }

    /**
     * Says a line. A recording called voice_[key] wins if one has been added to the
     * project; otherwise the phone reads [text] aloud, if it has an Arabic voice.
     */
    fun say(key: String, text: String) {
        if (!effectsOn) return
        if (playNamed("voice_$key", 1f)) return
        if (text.isEmpty()) return
        ensureVoice()
        if (voiceReady) voice?.speak(text, TextToSpeech.QUEUE_ADD, null, key)
    }

    /** Plays a recording in res/raw by its name; false if there is none. */
    private fun playNamed(name: String, level: Float): Boolean {
        val id = context.resources.getIdentifier(name, "raw", context.packageName)
        if (id == 0) return false
        MediaPlayer.create(context, id)?.apply {
            setVolume(level, level)
            setOnCompletionListener { it.release() }
            start()
        }
        return true
    }

    // -- the café around the table ------------------------------------------

    private var murmur: MediaPlayer? = null
    private var atTable = false

    private val cafe = Cafe(
        play = { name, level -> if (effectsOn) playNamed(name, level) },
        loop = { on ->
            murmur?.run { runCatching { stop() }; release() }
            murmur = if (on) MediaPlayer.create(context, R.raw.amb_cafe)?.apply {
                isLooping = true
                setVolume(Cafe.MURMUR_LEVEL, Cafe.MURMUR_LEVEL)
                start()
            } else null
        },
    )

    private var adSound: MediaPlayer? = null

    /** The ad's sound between games (ui/AdOverlay.kt), on with it and off when it ends. */
    fun adAudio(on: Boolean) {
        adSound?.run { runCatching { stop() }; release() }
        adSound = if (on && effectsOn) MediaPlayer.create(context, R.raw.ad_audio)?.apply { start() } else null
    }

    private var houseSound: MediaPlayer? = null

    /**
     * The sound of a video uploaded from the admin page (item 26, a WAV the page took from the
     * video): played from a file in the cache, as MediaPlayer reads; null stops it.
     */
    fun houseAudio(wav: ByteArray?, fromMs: Long = 0) {
        houseSound?.run { runCatching { stop() }; release() }
        houseSound = null
        if (wav == null || !effectsOn) return
        houseSound = runCatching {
            val file = java.io.File(context.cacheDir, "house_ad.wav").apply { writeBytes(wav) }
            MediaPlayer().apply { setDataSource(file.absolutePath); prepare(); if (fromMs > 0) seekTo(fromMs.toInt()); start() }
        }.getOrNull()
    }

    /** A sound of the café the server sent to the whole table. */
    fun cafeSound(name: String) = cafe.heard(name)

    /** At the table the music plays and the café is open; anywhere else, neither. */
    fun table(on: Boolean) {
        atTable = on
        if (on) startMusic() else stopMusic()
        if (on && cafeOn && !paused) cafe.open() else cafe.close()
    }

    // -- music --------------------------------------------------------------

    private var music: MediaPlayer? = null
    private var mood = Mood.CALM
    private var paused = false

    fun setMood(next: Mood) {
        if (next == mood && music != null) return
        mood = next
        if (musicOn && music != null) {
            stopMusic()
            startMusic()
        }
    }

    fun startMusic() {
        if (!musicOn || paused || music != null) return
        // Somebody already has their own music on; ours would only fight it.
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.isMusicActive) return

        val track = if (mood == Mood.TENSE) R.raw.music_tense else if (com.teera.app.ui.theme.Looks.skin == com.teera.app.ui.theme.Skin.WINTER) R.raw.music_winter else R.raw.music_calm
        music = MediaPlayer.create(context, track)?.apply {
            isLooping = true
            setVolume(0.32f, 0.32f)
            start()
        }
    }

    fun stopMusic() {
        music?.run {
            runCatching { stop() }
            release()
        }
        music = null
    }

    fun onPause() {
        paused = true
        stopMusic()
        cafe.close()
    }

    fun onResume() {
        paused = false
        startMusic()
        if (atTable && cafeOn) cafe.open()
    }

    fun release() {
        stopMusic()
        cafe.close()
        pool.release()
        voice?.shutdown()
        voice = null
    }
}
