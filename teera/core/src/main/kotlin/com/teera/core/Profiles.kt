package com.teera.core

import kotlinx.serialization.Serializable

/*
 * The public profile (point 5), the frames round the picture (point 10) and the training cups
 * against the bots (point 18). The server keeps all of it and decides who owns which frame;
 * the app only draws.
 */

/** What a frame looks like, for the app's drawing: its ring, its ornament, and whether it moves. */
@Serializable
data class FrameLook(
    /** Ring colours from the outside in, as 0xAARRGGBB. */
    val ring: List<Long>,
    /** "plain", "beads", "laurel", "gems", "crown", "flames", "snow", "stars", "rays", "lantern", "waves", "wings". */
    val ornament: String = "plain",
    val gem: Long = 0,
    val animated: Boolean = false,
)

/**
 * A frame: [how] says how it is opened — "free", "dinar" (for [price]), "title:NAME" (holding a
 * title), "streak:N" (N days running), "wins:N" (matches won with people), "teeras:N", "rank:N"
 * (in the top N), "item" (a prize of the road or the pass, by its item id "frame:ID"), "season:NAME".
 */
@Serializable
data class FrameDef(
    val id: String,
    val name: String,
    val how: String,
    val price: Int = 0,
    val look: FrameLook,
    /** How it is opened, in words, for the frames page. */
    val hint: String = "",
)

object Frames {
    private const val GOLD = 0xFFE8C06AL
    private const val GOLD_DEEP = 0xFFA67C2EL
    private const val WALNUT = 0xFF4A2E17L
    private const val IVORY = 0xFFF8F1E2L

    /** The 25 frames, in the order the page shows them. */
    val ALL: List<FrameDef> = listOf(
        // Free for everybody (5).
        FrameDef("wood", "خشب القهوة", "free", look = FrameLook(listOf(0xFF6B4423, WALNUT)), hint = "مجاني"),
        FrameDef("brass", "نحاس", "free", look = FrameLook(listOf(GOLD, GOLD_DEEP)), hint = "مجاني"),
        FrameDef("ivory", "عاج", "free", look = FrameLook(listOf(IVORY, 0xFFD8CDB6), "beads"), hint = "مجاني"),
        FrameDef("lapis", "لازورد", "free", look = FrameLook(listOf(0xFF2B5DA8, 0xFF16355F), "beads", gem = GOLD), hint = "مجاني"),
        FrameDef("olive", "زيتون", "free", look = FrameLook(listOf(0xFF7A8B3A, 0xFF4E5A22), "laurel"), hint = "مجاني"),
        // Won by playing (6).
        FrameDef("champ", "بطل الشهر", "title:بطل الشهر", look = FrameLook(listOf(GOLD, 0xFFFFF0B8, GOLD_DEEP), "crown", gem = 0xFFD8433B, animated = true), hint = "لبطل الشهر"),
        FrameDef("top1", "أقوى لاعب", "rank:1", look = FrameLook(listOf(0xFFFFE08A, GOLD_DEEP), "rays", gem = 0xFF4FD1C5, animated = true), hint = "للأول بالترتيب"),
        FrameDef("teeraking", "ملك الطيرة", "title:ملك الطيرة", look = FrameLook(listOf(0xFFB04BE0, 0xFF5B1E80), "crown", gem = GOLD), hint = "لحامل لقب ملك الطيرة"),
        FrameDef("streak30", "شهر ورا شهر", "streak:30", look = FrameLook(listOf(0xFFFF9A3C, 0xFFC0302A), "flames"), hint = "30 يوم ورا بعض"),
        FrameDef("streak100", "نار المية", "streak:100", look = FrameLook(listOf(0xFFFFD36B, 0xFFFF6A2A, 0xFFB31B1B), "flames", animated = true), hint = "100 يوم ورا بعض"),
        FrameDef("wins50", "خمسين فوز", "wins:50", look = FrameLook(listOf(0xFFC9D6E3, 0xFF7B8794), "laurel", gem = GOLD), hint = "50 مباراة فوز ويا ناس"),
        // The road of stars (4).
        FrameDef("copper", "نحاسي", "item", look = FrameLook(listOf(0xFFD98B5F, 0xFF8A4B2A)), hint = "طريق النجوم 50"),
        FrameDef("silver", "فضي", "item", look = FrameLook(listOf(0xFFE8EDF2, 0xFF9AA4AE), "beads"), hint = "طريق النجوم 250"),
        FrameDef("gold", "ذهبي", "item", look = FrameLook(listOf(0xFFFFE08A, GOLD, GOLD_DEEP), "gems", gem = 0xFFD8433B), hint = "طريق النجوم 500"),
        FrameDef("diamond", "ألماس متحرك", "item", look = FrameLook(listOf(0xFFBFF4FF, 0xFF6FD3FF, 0xFF2B5DA8), "stars", gem = 0xFFFFFFFF, animated = true), hint = "طريق النجوم 1000"),
        // The seasons (4).
        FrameDef("snow", "إطار الثلج", "item", look = FrameLook(listOf(0xFFE8F3FF, 0xFF8FC6F0), "snow"), hint = "تذكرة الشتاء"),
        FrameDef("fireworks", "ألعاب نارية", "item", look = FrameLook(listOf(0xFFFF7FB0, 0xFF6FD3FF, 0xFFFFD36B), "stars", animated = true), hint = "تذكرة الشتاء"),
        FrameDef("winterchamp", "بطل الشتاء", "item", look = FrameLook(listOf(0xFFFBFDFF, 0xFF9CC4FF, 0xFF2B5DA8), "crown", gem = 0xFFE2B865, animated = true), hint = "تذكرة الشتاء"),
        FrameDef("lantern", "فانوس رمضان", "season:RAMADAN", look = FrameLook(listOf(0xFFE8C06A, 0xFF1E5A4C), "lantern", gem = 0xFFFFD36B), hint = "مع ثيم رمضان"),
        // Bought with dinars (6).
        FrameDef("emerald", "زمرد", "dinar", price = 500, look = FrameLook(listOf(0xFF3FD08A, 0xFF0F6B45), "gems", gem = 0xFF3FD08A), hint = "500 دينار"),
        FrameDef("ruby", "ياقوت", "dinar", price = 750, look = FrameLook(listOf(0xFFFF6B6B, 0xFF8E1E1A), "gems", gem = 0xFFFF6B6B), hint = "750 دينار"),
        FrameDef("sapphire", "ياقوت أزرق", "dinar", price = 750, look = FrameLook(listOf(0xFF6FA8FF, 0xFF1E3F8A), "gems", gem = 0xFF6FA8FF), hint = "750 دينار"),
        FrameDef("rosegold", "ذهب وردي", "dinar", price = 1000, look = FrameLook(listOf(0xFFF7C6B3, 0xFFC98B7A), "laurel", gem = 0xFFFFFFFF), hint = "1000 دينار"),
        FrameDef("aurora", "شفق", "dinar", price = 2000, look = FrameLook(listOf(0xFF7CF0C0, 0xFF8A7CFF, 0xFFFF7FD1), "waves", animated = true), hint = "2000 دينار"),
        FrameDef("phoenix", "عنقاء", "dinar", price = 3000, look = FrameLook(listOf(0xFFFFD36B, 0xFFFF6A2A, 0xFF8E1E1A), "wings", gem = 0xFFFFD36B, animated = true), hint = "3000 دينار"),
    )

    fun byId(id: String): FrameDef? = ALL.firstOrNull { it.id == id }

    /**
     * Under the store's locks (review item 12) a newcomer starts with these two of the five free
     * frames; the other three are bought in the store at [FREE_PRICES]. The players from before
     * the locks keep all five. The admin page's store table can change both, frame by frame.
     */
    val STARTER: Set<String> = setOf("wood", "brass")
    val FREE_PRICES: Map<String, Int> = mapOf("wood" to 150, "brass" to 150, "ivory" to 250, "lapis" to 300, "olive" to 300)

    /** The item name a frame is kept under among the things opened ("frame:gold"). */
    fun item(id: String) = "frame:$id"

    /** Which frames [facts] open. */
    fun owned(facts: FrameFacts): Set<String> = ALL.filter { opens(it, facts) }.map { it.id }.toSet()

    fun opens(frame: FrameDef, facts: FrameFacts): Boolean {
        val how = frame.how
        return when {
            // Free for all with the locks off; under them as the store decides (Store.owns).
            how == "free" -> Store.owns(item(frame.id), facts.opened, facts.rules)
            how == "dinar" || how == "item" -> item(frame.id) in facts.opened
            how.startsWith("title:") -> how.removePrefix("title:") in facts.titles || item(frame.id) in facts.opened
            how.startsWith("streak:") -> facts.bestStreak >= (how.removePrefix("streak:").toIntOrNull() ?: Int.MAX_VALUE)
            how.startsWith("wins:") -> facts.wins >= (how.removePrefix("wins:").toIntOrNull() ?: Int.MAX_VALUE)
            how.startsWith("teeras:") -> facts.teeras >= (how.removePrefix("teeras:").toIntOrNull() ?: Int.MAX_VALUE)
            how.startsWith("rank:") -> facts.rank in 1..(how.removePrefix("rank:").toIntOrNull() ?: 0)
            how.startsWith("season:") -> how.removePrefix("season:") in facts.opened || item(frame.id) in facts.opened
            else -> false
        }
    }
}

/** What the server knows about a player that opens frames. */
data class FrameFacts(
    val opened: Set<String> = emptySet(),
    val titles: Set<String> = emptySet(),
    val bestStreak: Int = 0,
    val wins: Int = 0,
    val teeras: Int = 0,
    val rank: Int = 0,
    /** The store's rules, for the free frames under the locks. */
    val rules: StoreRules = StoreRules(),
)

/** Training against the bots (point 18): points by how hard the bots were, and the cups they make. */
@Serializable
data class TrainingCups(
    /** Matches won against the bots, by level (EASY, NORMAL, HARD). */
    val wins: Map<String, Int> = emptyMap(),
    val points: Int = 0,
    /** Cups by level: one for every [Training.PER_CUP] wins at that level. */
    val cups: Map<String, Int> = emptyMap(),
)

object Training {
    const val PER_CUP = 10
    val POINTS = mapOf("EASY" to 1, "NORMAL" to 2, "HARD" to 4)
    val NAMES = mapOf("EASY" to "برونز", "NORMAL" to "فضة", "HARD" to "ذهب")

    /** Wins still needed at [level] for the next cup. */
    fun toNextCup(training: TrainingCups, level: String): Int = PER_CUP - (training.wins[level] ?: 0) % PER_CUP

    fun of(wins: Map<String, Int>): TrainingCups = TrainingCups(
        wins = wins.filterKeys { it in POINTS },
        points = wins.entries.sumOf { (level, n) -> (POINTS[level] ?: 0) * n },
        cups = wins.filterKeys { it in POINTS }.mapValues { it.value / PER_CUP }.filterValues { it > 0 },
    )
}

/** A player's public profile (point 5), for anyone who opens it. */
@Serializable
data class PublicProfile(
    val playerId: String,
    val name: String,
    val avatar: String = "",
    val code: String = "",
    val frame: String = "",
    val record: PlayerRecord? = null,
    /** Cups for coming back seven days running, and the run going now. */
    val cups: Int = 0,
    val streak: Int = 0,
    val training: TrainingCups = TrainingCups(),
    val leagueTier: Int = 0,
    val likes: Int = 0,
    /** The one asking already liked them today. */
    val likedToday: Boolean = false,
    /** Dinars given to them by other players, in all. */
    val gifts: Int = 0,
    /** Frames they own, for their own profile's picker (empty on somebody else's). */
    val frames: List<String> = emptyList(),
    /** This is the asker's own profile. */
    val mine: Boolean = false,
    /** The longest run of days they ever had (review item 12: every stat on the public profile). */
    val bestStreak: Int = 0,
    /** Stars of the road (طريق النجوم), won by playing. */
    val stars: Int = 0,
)
