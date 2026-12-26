package com.teera.app.sound

import com.teera.app.IosPrefs
import com.teera.app.toNSData
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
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
 * Plays the game on an iPhone: the phone's own sounds (as .m4a, in GameFiles/Sounds of the
 * Xcode project), and spoken lines in the iPhone's Arabic voice. The app's audio session
 * mixes with the player's own music (TeeraApp.swift).
 */
class SoundEngine(private val prefs: IosPrefs) {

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
        Cue.CLACK to 0.75f, Cue.SLIDE to 0.6f, Cue.KNOCK to 0.85f, Cue.YOUR_TURN to 0.45f,
    )

    // Players still sounding: AVAudioPlayer stops when nothing holds it.
    private val playing = ArrayDeque<AVAudioPlayer>()

    private fun player(name: String): AVAudioPlayer? {
        val path = NSBundle.mainBundle.pathForResource(name, ofType = "m4a", inDirectory = "GameFiles/Sounds") ?: return null
        return AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null)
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
        val sound = player(names[Random.nextInt(names.size)]) ?: return
        sound.volume = levels[cue] ?: 1f
        sound.play()
        playing.addLast(sound)
        while (playing.size > 12) playing.removeFirst()
    }

    private val voice = AVSpeechSynthesizer()

    /** Plays a recording by name at [level]; false if the app has none of that name. */
    private fun playNamed(name: String, level: Float): Boolean {
        val sound = player(name) ?: return false
        sound.volume = level
        sound.play()
        playing.addLast(sound)
        while (playing.size > 12) playing.removeFirst()
        return true
    }

    // -- the café around the table ------------------------------------------

    var cafeOn: Boolean = prefs.getBoolean("sound.cafe", true)
        set(value) {
            field = value
            prefs.edit().putBoolean("sound.cafe", value).apply()
            if (value && atTable) cafe.open() else cafe.close()
        }

    private var murmur: AVAudioPlayer? = null
    private var atTable = false

    private val cafe = Cafe(
        play = { name, level -> if (effectsOn) playNamed(name, level) },
        loop = { on ->
            murmur?.stop()
            murmur = if (on) player("amb_cafe")?.apply {
                numberOfLoops = -1
                volume = Cafe.MURMUR_LEVEL
                play()
            } else null
        },
    )

    private var adSound: AVAudioPlayer? = null

    /** The ad's sound between games (ui/AdOverlay.kt), on with it and off when it ends. */
    fun adAudio(on: Boolean) {
        adSound?.stop()
        adSound = if (on && effectsOn) player("ad_audio")?.apply { play() } else null
    }

    private var houseSound: AVAudioPlayer? = null

    /** The sound of a video uploaded from the admin page (item 26, a WAV); null stops it. */
    fun houseAudio(wav: ByteArray?, fromMs: Long = 0) {
        houseSound?.stop()
        houseSound = null
        if (wav == null || !effectsOn) return
        houseSound = runCatching { AVAudioPlayer(data = wav.toNSData(), error = null) }.getOrNull()?.apply { if (fromMs > 0) currentTime = fromMs / 1000.0; play() }
    }

    /** A sound of the café the server sent to the whole table. */
    fun cafeSound(name: String) = cafe.heard(name)

    /** At the table the music plays and the café is open; anywhere else, neither. */
    fun table(on: Boolean) {
        atTable = on
        if (on) startMusic() else stopMusic()
        if (on && cafeOn) cafe.open() else cafe.close()
    }

    /** Says a line: the game's own recording, or else the iPhone's Arabic voice. */
    fun say(key: String, text: String) {
        if (!effectsOn) return
        if (playNamed("voice_$key", 1f) || text.isEmpty()) return
        val line = AVSpeechUtterance.speechUtteranceWithString(text)
        line.voice = AVSpeechSynthesisVoice.voiceWithLanguage("ar-SA")
        voice.speakUtterance(line)
    }

    private var music: AVAudioPlayer? = null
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
        music = player(if (mood == Mood.TENSE) "music_tense" else if (com.teera.app.ui.theme.Looks.skin == com.teera.app.ui.theme.Skin.WINTER) "music_winter" else "music_calm")?.apply {
            numberOfLoops = -1
            volume = 0.32f
            play()
        }
    }

    fun stopMusic() {
        music?.stop()
        music = null
    }
}
