package com.teera.app.sound

import com.teera.core.Emote
import com.teera.core.GameEnd
import com.teera.core.GameEvent
import com.teera.core.PlayerView

/** A line said aloud: [key] names a recording that may replace the phone's voice. */
data class Line(val key: String, val text: String)

/** Everything the table should sound like after one change. */
data class Reaction(
    val cues: List<Cue> = emptyList(),
    val lines: List<Line> = emptyList(),
    val mood: Mood? = null,
    /** A sound of the café the server sent to the whole table (CafeScript). */
    val cafe: List<String> = emptyList(),
)

/**
 * Works out what a change at the table sounds like.
 *
 * Kept as a plain function of two views so it can be tested without a phone, and so the
 * same events always make the same sounds online and off.
 */
fun react(previous: PlayerView?, next: PlayerView): Reaction {
    val cues = mutableListOf<Cue>()
    val lines = mutableListOf<Line>()

    for (event in next.events) {
        when (event) {
            is GameEvent.Opened, is GameEvent.Played, is GameEvent.PlayedFor -> {
                cues += Cue.CLACK
                // The two tiles a teera is flown with: somebody just gave one up.
                val laid = when (event) {
                    is GameEvent.Opened -> event.domino
                    is GameEvent.Played -> event.domino
                    is GameEvent.PlayedFor -> event.domino
                    else -> null
                }
                if (laid in TEERA_TILES) lines += Line("barto", "برطو")
            }
            is GameEvent.Gave -> cues += Cue.SLIDE
            is GameEvent.Dealt, is GameEvent.Redealt -> cues += Cue.SLIDE
            // The stuck player knocks the table and asks the one before them which it is.
            is GameEvent.Stuck -> {
                cues += Cue.KNOCK
                lines += Line("tilab_tinti", "تلعب تنطي")
            }
            is GameEvent.TeeraCalled -> lines += Line("teera", "طيرة")
            is GameEvent.GameEnded -> when (event.result.end) {
                GameEnd.X -> cues += Cue.X
                GameEnd.TEERA -> cues += Cue.TEERA
                GameEnd.BLOCKED -> {
                    cues += Cue.BLOCKED
                    lines += Line("sadd", "قفلت")
                }
            }
            is GameEvent.MatchEnded ->
                cues += if (event.losingTeam == next.yourTeam) Cue.MATCH_LOST else Cue.MATCH_WON
            is GameEvent.AlertUpheld -> cues += Cue.KNOCK
        }
    }

    // Both of them on the table now: nobody can fly this game any more.
    val bothDown = next.board.tiles().containsAll(TEERA_TILES)
    val wereDown = previous?.takeIf { it.gameNumber == next.gameNumber }?.board?.tiles()?.containsAll(TEERA_TILES) == true
    if (bothDown && !wereDown) lines += Line("hay_alzilim", "هاااي الزلم")

    // A chime when the table comes round to you, not every time you are shown it.
    if (next.isYourMove && previous?.isYourMove != true) cues += Cue.YOUR_TURN

    return Reaction(cues = cues, lines = lines, mood = moodOf(next))
}

/**
 * The music tightens as the match does: when either side is closing on the target, or
 * somebody is down to their last couple of bones.
 */
fun moodOf(view: PlayerView): Mood {
    val nearTarget = view.scores.any { it >= view.rules.target - TENSE_MARGIN }
    val nearlyOut = view.handCounts.any { it in 1..2 }
    return if (nearTarget || nearlyOut) Mood.TENSE else Mood.CALM
}

private const val TENSE_MARGIN = 50

/** Zero-zero and zero-one: the only tiles a hand can be left holding to call a teera. */
private val TEERA_TILES = listOf(com.teera.core.Domino.of(0, 0), com.teera.core.Domino.of(0, 1))

/** What an emote sounds like, and what is said with it. */
fun react(emote: Emote): Reaction = when (emote) {
    Emote.GULP -> Reaction(listOf(Cue.EMOTE_GULP), listOf(Line("ablaa", "ابلع")))
    Emote.DRUMROLL -> Reaction(listOf(Cue.EMOTE_DRUMROLL))
    Emote.SAD -> Reaction(listOf(Cue.EMOTE_SAD), listOf(Line("raahat", "راحت عليك")))
    Emote.SLAP -> Reaction(listOf(Cue.EMOTE_SLAP), listOf(Line("khudh", "خذ")))
    Emote.NO_WAY -> Reaction(listOf(Cue.EMOTE_NO_WAY), listOf(Line("ma_teegh", "بالله ما طيغ!")))
    Emote.CHAT -> Reaction(listOf(Cue.EMOTE_CLINK), listOf(Line("nsoolif", "يلا شباب خلي نسولف")))
    Emote.SHEEL -> Reaction(listOf(Cue.EMOTE_WHOOSH), listOf(Line("sheel", "شيل")))
    Emote.SPLOOSH -> Reaction(listOf(Cue.EMOTE_SLAP), listOf(Line("sploosh", "سبلوش")))
    // Retired: silent even if an older phone sends it.
    Emote.WALLAH -> Reaction()
    Emote.GHASHANA -> Reaction(listOf(Cue.EMOTE_CLINK), listOf(Line("ghashana", "غشعنا على وجه الخير")))
    Emote.KHATLA -> Reaction(listOf(Cue.EMOTE_NO_WAY), listOf(Line("khatla", "خاتلة")))
    Emote.MALYAN -> Reaction(lines = listOf(Line("malyan", "مليان مليان")))
    Emote.BAS_QALEEL -> Reaction(lines = listOf(Line("bas_qaleel", "بس قليييل")))
    Emote.MUKHRIJ -> Reaction(lines = listOf(Line("mukhrij", "مخرج جيبلي النعال")))
    Emote.LAW_ATEEQ -> Reaction(lines = listOf(Line("law_ateeq", "لو اطيق اقوم دقوم")))
    Emote.AFYA -> Reaction(lines = listOf(Line("afya", "عفية")))
    Emote.MAQAMAT -> Reaction(lines = listOf(Line("maqamat", "وحّد المقامات")))
    Emote.FEEMA_BAAD -> Reaction(lines = listOf(Line("feema_baad", "فيما بعد")))
    // Faces are seen, not heard.
    Emote.FACE_JOY, Emote.FACE_ROFL, Emote.FACE_SMIRK, Emote.FACE_COOL, Emote.FACE_THINK, Emote.FACE_EYES,
    Emote.FACE_SCREAM, Emote.FACE_CRY, Emote.FACE_STEAM, Emote.FACE_CLAP, Emote.FACE_MUSCLE, Emote.FACE_FIRE,
    -> Reaction()
    // The winter stickers: each its own sound, made in tools/sound/synth.py (winter).
    Emote.STK_SNOWBALL -> Reaction(listOf(Cue.STK_SNOWBALL))
    Emote.STK_TEA -> Reaction(listOf(Cue.STK_TEA))
    Emote.STK_COLD -> Reaction(listOf(Cue.STK_COLD), listOf(Line("barda", "بردا!")))
    Emote.STK_FIREWORKS -> Reaction(listOf(Cue.STK_FIREWORKS))
    Emote.STK_SNOWMAN -> Reaction(listOf(Cue.STK_SNOWMAN))
    Emote.STK_GIFT -> Reaction(listOf(Cue.STK_GIFT))
    Emote.STK_SLAM -> Reaction(listOf(Cue.STK_SLAM))
    Emote.STK_CROWN -> Reaction(listOf(Cue.STK_CROWN))
    Emote.STK_ROCKET -> Reaction(listOf(Cue.STK_ROCKET))
    Emote.STK_HEART -> Reaction(listOf(Cue.STK_HEART))
    Emote.STK_SHH -> Reaction(listOf(Cue.STK_SHH))
    Emote.STK_COINS -> Reaction(listOf(Cue.STK_COINS))
    // The store's new voices, in the table's voice (ElevenLabs, Ali's yes of 23 Dec).
    Emote.YA_SALAM -> Reaction(lines = listOf(Line("ya_salam", "يا سلام!")))
    Emote.SAKKIRHA -> Reaction(lines = listOf(Line("sakkirha", "سكّرها")))
    Emote.KHALLI_NSHOOF -> Reaction(lines = listOf(Line("khalli_nshoof", "خلّي نشوف")))
    Emote.MINU_LIABHA -> Reaction(lines = listOf(Line("minu_liabha", "هاي منو لعبها؟")))
    Emote.WALAK_SHNU -> Reaction(lines = listOf(Line("walak_shnu", "ولك شنو هذا!")))
    Emote.ALA_KEIFAK -> Reaction(lines = listOf(Line("ala_keifak", "على كيفك")))
    Emote.YALLA_KHALLISNI -> Reaction(lines = listOf(Line("yalla_khallisni", "يلا خلّصني")))
    Emote.DAGGEIT -> Reaction(lines = listOf(Line("daggeit", "دگّيت")))
    // The store's new café stickers, each with one of the game's own sounds.
    Emote.STK_KAAK -> Reaction(listOf(Cue.EMOTE_CLINK))
    Emote.STK_NOOMI -> Reaction(listOf(Cue.EMOTE_WHOOSH))
    Emote.STK_GAHWA -> Reaction(listOf(Cue.STK_TEA))
    Emote.STK_MIHBAS -> Reaction(listOf(Cue.STK_CROWN))
    Emote.STK_KNOCK -> Reaction(listOf(Cue.KNOCK))
    Emote.STK_ZAALAN -> Reaction(listOf(Cue.EMOTE_SAD))
}

/** The pop a face makes when it lands, for those who keep the faces' sounds on. */
val FACE_POP = Reaction(listOf(Cue.EMOTE_CLINK))
