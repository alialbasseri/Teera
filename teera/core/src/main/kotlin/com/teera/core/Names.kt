package com.teera.core

import kotlinx.serialization.Serializable

/*
 * Player names that belong to one player only (review item 16, Dec 20): the same name can
 * not be taken twice, on Android, iPhone, Windows or the web. The server keeps who holds each
 * name; these rules are shared so the app and the server read a name the same way.
 *
 * Two names count as the same when they read the same at the table: «علي», «عَلي», «علی» and
 * «علي ⭐» are one name, as are "Ali", "ALI" and "A.li". Only letters and digits count, the
 * Arabic, Persian and Kurdish forms of a letter are one letter, and the Cyrillic letters that
 * look Latin are the Latin ones (UTS #39's idea of a skeleton, kept small).
 */

/** What the developer sets for names from the admin page. Off until the names are put in order. */
@Serializable
data class NameRules(
    /** One name, one player. Switched on by «رتّب الأسماء» on the admin page, after its plan is seen. */
    val unique: Boolean = false,
    /** More names nobody may take (besides [Names.RESERVED]), as typed on the admin page. */
    val reserved: List<String> = emptyList(),
    /**
     * Days a player waits between two changes of their own name (0: no wait), set on the
     * admin page. Choosing the first name, and choosing again after another player was found
     * to hold it, never count.
     */
    val renameDays: Int = 14,
)

object Names {

    /** «يوم», «يومين», «5 أيام», «14 يوم», as Iraqis count days. */
    fun days(n: Int): String = when {
        n <= 1 -> "يوم"
        n == 2 -> "يومين"
        n in 3..10 -> "$n أيام"
        else -> "$n يوم"
    }

    /** What a player is told when they change their name again too soon. */
    fun renameWait(every: Int, left: Int): String = "تكدر تغيّر اسمك بعد ${days(left)}، مرة كل ${days(every)}"
    const val MIN = 2
    const val MAX = 16

    /** Names the game itself uses or that would pass for it. Compared by [key]. */
    val RESERVED = listOf(
        "Player", "لاعب", "لاعب محذوف", "بوت", "Bot", "طيرة", "طيره", "Teera", "Taira",
        "admin", "ادمن", "أدمن", "مشرف", "الدعم", "support", "Claude",
    )

    /** The name as it reads: [key]s that are equal are one name. Empty if it has no letter or digit. */
    fun key(name: String): String = buildString {
        for (c in name) {
            val folded = fold(c) ?: continue
            append(folded)
        }
    }

    private fun fold(c: Char): Char? = when (c) {
        // Alef with hamza or madda, and wasla, read as alef.
        'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> 'ا'
        // Taa marbuta and the other heh shapes.
        'ة', 'ۀ', 'ە', 'ھ', 'ہ' -> 'ه'
        // Alef maqsura, the Persian and Kurdish yeh, and yeh with hamza.
        'ى', 'ی', 'ې', 'ێ', 'ئ' -> 'ي'
        'ک', 'ڪ' -> 'ك'
        'ؤ', 'ۆ', 'ۇ', 'ۊ' -> 'و'
        // Cyrillic letters that are drawn like Latin ones.
        'а', 'А' -> 'a'
        'е', 'Е' -> 'e'
        'о', 'О' -> 'o'
        'р', 'Р' -> 'p'
        'с', 'С' -> 'c'
        'у', 'У' -> 'y'
        'х', 'Х' -> 'x'
        'і', 'І' -> 'i'
        else -> when {
            // Arabic-Indic and Persian digits are the same digits.
            c in '٠'..'٩' -> '0' + (c - '٠')
            c in '۰'..'۹' -> '0' + (c - '۰')
            // Tatweel and the vowel marks do not change a name.
            c == 'ـ' || c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED' -> null
            c.isLetterOrDigit() -> c.lowercaseChar()
            // Spaces, dots, lines, emoji and the marks nobody sees.
            else -> null
        }
    }

    /** Whether [name] is one the game keeps for itself: its own words, and «بوت 2», "Bot7"… */
    fun reserved(name: String, extra: List<String> = emptyList()): Boolean {
        val k = key(name)
        if (k.isEmpty()) return false
        if ((RESERVED + extra).any { key(it) == k }) return true
        return Regex("^(بوت|bot|لاعب|player)[0-9]*$").matches(k)
    }

    /** Why [name] cannot be anybody's, in the words the app shows; null if it can. */
    fun problem(name: String, extra: List<String> = emptyList()): String? {
        val shown = clean(name)
        return when {
            shown.length < MIN || key(shown).length < MIN -> "الاسم لازم بيه حرفين أو أكثر"
            shown.length > MAX -> "الاسم أطول من $MAX حرف"
            reserved(shown, extra) -> "هذا الاسم محجوز للعبة"
            else -> null
        }
    }

    /** The name as it is kept: trimmed, with one space between words and no marks nobody sees. */
    fun clean(name: String): String = name
        .filterNot { it in '\u200B'..'\u200F' || it in '\u202A'..'\u202E' || it in '\u2060'..'\u2069' || it == '\uFEFF' || it == '\u061C' }
        .trim()
        .replace(Regex("\\s+"), " ")

    private fun arabic(name: String) = name.any { it in '\u0600'..'\u06FF' }

    /**
     * Free names close to [wanted], best first: the same name with a number, «أبو …», the game's
     * own words. [free] says which [key]s nobody holds; [seed] varies the numbers.
     */
    fun suggestions(wanted: String, free: (List<String>) -> Set<String>, seed: Int = 0, count: Int = 3, extra: List<String> = emptyList()): List<String> {
        val all = candidates(wanted, seed, extra)
        val open = free(all.map(::key))
        return all.filter { key(it) in open }.take(count)
    }

    /** Names close to [wanted] that anybody may have, best first, before asking which are free. */
    fun candidates(wanted: String, seed: Int = 0, extra: List<String> = emptyList()): List<String> {
        // Shown without vowel marks or tatweel: «عَلي» suggests «أبو علي», not «أبو عَلي».
        val plain = clean(wanted).filterNot { it == 'ـ' || it in '\u064B'..'\u065F' || it == '\u0670' || it in '\u06D6'..'\u06ED' }.let(::clean)
        val base = plain.let { if (problem(it, extra) == null) it else "" }.ifEmpty { "لاعب" }
        val n = (seed and 0x7fffffff)
        fun fit(stem: String, tail: String): String = stem.take(maxOf(0, MAX - tail.length)).trimEnd() + tail
        fun cap(whole: String): String = whole.take(MAX).trimEnd()
        val numbers = listOf(7, 10, 99, 22, 11, 77, 14, 5, 313, 90).let { list -> list.indices.map { list[(it + n) % list.size] } }
        val candidates = buildList {
            if (arabic(base)) {
                if (!base.startsWith("أبو ") && !base.startsWith("ابو ")) add(cap("أبو $base"))
                add(fit(base, " الطيار"))
                numbers.take(4).forEach { add(fit(base, " $it")) }
                add(fit(base, " البطل"))
                add(fit(base, " العراقي"))
            } else {
                numbers.take(4).forEach { add(fit(base, "$it")) }
                add(fit(base, "_${numbers[4]}"))
                add(cap("The$base"))
            }
            // Never empty: a number nobody is likely to have.
            for (i in 0 until 6) add(fit(base, " ${100 + (n + i * 37) % 900}"))
        }
        return candidates.distinctBy(::key).filter { problem(it, extra) == null && key(it) != key(wanted) }
    }
}
