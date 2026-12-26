package com.teera.app.sound

import com.teera.app.WebPrefs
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

private fun jsPreload(src: String): Unit = js("{ try { const a = new Audio(src); a.preload = 'auto'; a.load(); } catch (e) {} }")
private fun jsPlay(src: String, volume: Double): Unit =
    js("{ try { const a = new Audio(src); a.volume = volume; a.play().catch(() => {}); } catch (e) {} }")
private fun jsMusic(src: String, volume: Double): JsAny =
    js("(() => { const a = new Audio(src); a.loop = true; a.volume = volume; a.play().catch(() => {}); return a; })()")
private fun jsStop(audio: JsAny): Unit = js("{ try { audio.pause(); } catch (e) {} }")
private fun jsNoLoop(audio: JsAny): Unit = js("{ try { audio.loop = false; } catch (e) {} }")
private fun jsSeek(audio: JsAny, seconds: Double): Unit = js("{ try { audio.currentTime = seconds; } catch (e) {} }")
/**
 * Plays the game in a browser: the same sounds as the phone (AAC, which every browser
 * plays) and the game's own recorded voice for the spoken lines.
 */
class SoundEngine(private val prefs: WebPrefs) {

    private val effects: Map<Cue, List<String>> = mapOf(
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
    )

    private val levels = mapOf(
        Cue.CLACK to 0.75, Cue.SLIDE to 0.6, Cue.KNOCK to 0.85, Cue.YOUR_TURN to 0.45,
    )

    private fun src(name: String) = "sounds/$name.m4a"

    init {
        effects.values.flatten().forEach { jsPreload(src(it)) }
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

    fun play(cue: Cue) {
        if (!effectsOn) return
        val names = effects[cue] ?: return
        jsPlay(src(names[Random.nextInt(names.size)]), levels[cue] ?: 1.0)
    }

    /** Says a line in the game's own recorded voice (every line has one). */
    @Suppress("UNUSED_PARAMETER")
    fun say(key: String, text: String) {
        if (effectsOn) jsPlay(src("voice_$key"), 1.0)
    }

    // -- the café around the table ------------------------------------------

    var cafeOn: Boolean = prefs.getBoolean("sound.cafe", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("sound.cafe", value).apply()
            if (value && atTable) cafe.open() else cafe.close()
        }

    private var murmur: JsAny? = null
    private var atTable = false

    private val cafe = Cafe(
        play = { name, level -> if (effectsOn) jsPlay(src(name), level.toDouble()) },
        loop = { on ->
            murmur?.let(::jsStop)
            murmur = if (on) jsMusic(src("amb_cafe"), Cafe.MURMUR_LEVEL.toDouble()) else null
        },
    )

    private var adSound: JsAny? = null

    /** The ad's sound between games (ui/AdOverlay.kt), on with it and off when it ends. */
    fun adAudio(on: Boolean) {
        adSound?.let(::jsStop)
        adSound = if (on && effectsOn) jsMusic(src("ad_audio"), 1.0).also { jsNoLoop(it) } else null
    }

    private var houseSound: JsAny? = null

    /** The sound of a video uploaded from the admin page (item 26, a WAV), as a data address; null stops it. */
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    fun houseAudio(wav: ByteArray?, fromMs: Long = 0) {
        houseSound?.let(::jsStop)
        houseSound = null
        if (wav == null || !effectsOn) return
        val src = "data:audio/wav;base64," + kotlin.io.encoding.Base64.encode(wav)
        houseSound = jsMusic(src, 1.0).also { jsNoLoop(it); if (fromMs > 0) jsSeek(it, fromMs / 1000.0) }
    }

    /** A sound of the café the server sent to the whole table. */
    fun cafeSound(name: String) = cafe.heard(name)

    /** At the table the music plays and the café is open; anywhere else, neither. */
    fun table(on: Boolean) {
        atTable = on
        if (on) startMusic() else stopMusic()
        if (on && cafeOn) cafe.open() else cafe.close()
    }

    private var music: JsAny? = null
    private var mood = Mood.CALM

    fun setMood(next: Mood) {
        if (next == mood && music != null) return
        mood = next
        if (musicOn && music != null) {
            stopMusic()
            startMusic()
        }
    }

    fun startMusic() {
        if (!musicOn || music != null) return
        music = jsMusic(src(if (mood == Mood.TENSE) "music_tense" else if (com.teera.app.ui.theme.Looks.skin == com.teera.app.ui.theme.Skin.WINTER) "music_winter" else "music_calm"), 0.32)
    }

    fun stopMusic() {
        music?.let(::jsStop)
        music = null
    }
}
