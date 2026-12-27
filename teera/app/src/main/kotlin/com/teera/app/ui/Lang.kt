package com.teera.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection

/**
 * The player's language (review item 24). Arabic is the game's own language and stays the
 * default; Kurdish Sorani and Badini are written in Arabic letters and read right to left
 * like it; English reads left to right.
 *
 * The game's words are written in Arabic straight in the code, as they always were. Every
 * [Text] passes through [tr], which looks the Arabic up in the translations
 * (Translations.kt, made by tools/i18n/build.py from tools/i18n/translations.tsv) and
 * shows the player's language. Anything with no translation yet stays Arabic.
 */
enum class Language(val code: String, val native: String, val rtl: Boolean) {
    AR("ar", "العربية", true),
    CKB("ckb", "کوردی سۆرانی", true),
    BDN("bdn", "کوردی بادینی", true),
    EN("en", "English", false);

    val direction: LayoutDirection get() = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    companion object {
        fun of(code: String?): Language? = entries.firstOrNull { it.code == code }
    }
}

object Lang {
    /** The language the game shows now. Reading it in a composable recomposes on a change. */
    var current by mutableStateOf(Language.AR)
        private set

    /** False on the very first open, until the player picks: the picker shows over everything. */
    var chosen by mutableStateOf(true)

    /** The picker opened again from the profile page. */
    var picking by mutableStateOf(false)

    /** Keeps the choice on this device; set by the view model. */
    var save: (Language) -> Unit = {}

    /** Tells the server, so notifications come in the same language. */
    var tell: (Language) -> Unit = {}

    /** The language read back from this device at start, with no picker and nothing saved. */
    fun load(language: Language) {
        current = language
    }

    fun set(language: Language) {
        current = language
        chosen = true
        picking = false
        save(language)
        tell(language)
    }
}

/** [text] in the player's language; Arabic, or anything not translated, comes back as it is. */
fun tr(text: String): String = Words.tr(text, Lang.current)

/** Words chosen in code for a language, where a line is not a translation of Arabic (rare). */
fun pick(ar: String, ckb: String = ar, bdn: String = ckb, en: String = ar): String = when (Lang.current) {
    Language.AR -> ar
    Language.CKB -> ckb
    Language.BDN -> bdn
    Language.EN -> en
}

/** The look-up behind [tr]: whole lines first, then lines with numbers or names in them, then pieces. */
object Words {
    private class Table(val exact: HashMap<String, String>, val patterns: List<Pair<Regex, List<Part>>>)

    /** A piece of a translated pattern: words, or the n-th value taken from the Arabic. */
    private sealed class Part {
        class Lit(val s: String) : Part()
        class Slot(val n: Int) : Part()
    }

    private val tables = HashMap<Language, Table>()

    /** For the test pictures: every line that still shows Arabic in another language. */
    var missed: MutableSet<String>? = null
    private val cache = HashMap<Language, HashMap<String, String>>()

    fun tr(text: String, language: Language): String {
        if (language == Language.AR || text.isEmpty() || !hasArabic(text)) return text
        // One look-up at a time: on a phone the notifications, the widgets and the screen ask from
        // different threads, and these plain maps break when two of them change them at once (Dec 27).
        return synchronized(this) { look(text, language) }
    }

    private fun look(text: String, language: Language): String {
        val memo = cache.getOrPut(language) { HashMap() }
        memo[text]?.let { return it }
        val table = tables.getOrPut(language) { load(language) }
        // A line kept whole with no-break spaces (item 20) is looked up as its plain-space self first.
        val plain = text.replace('\u00A0', ' ')
        val out = (if (plain != text) translate(plain, table, language, 0).takeIf { it != plain } else null)
            ?: translate(text, table, language, 0)
        missed?.let { if (if (language == Language.EN) hasArabic(out) else out == text) it += text }
        if (memo.size > 4000) memo.clear()
        memo[text] = out
        return out
    }

    private fun hasArabic(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' }

    private fun translate(text: String, table: Table, language: Language, depth: Int): String {
        table.exact[text]?.let { return it }
        val trimmed = text.trim()
        if (trimmed != text) table.exact[trimmed]?.let { return text.replace(trimmed, it) }
        if (depth < 2) {
            for ((regex, parts) in table.patterns) {
                val m = regex.matchEntire(text) ?: continue
                return buildString {
                    for (p in parts) when (p) {
                        is Part.Lit -> append(p.s)
                        is Part.Slot -> {
                            val v = m.groupValues.getOrElse(p.n + 1) { "" }
                            append(if (hasArabic(v)) translate(v, table, language, depth + 1) else v)
                        }
                    }
                }
            }
        }
        // Parts joined in code with « · » or new lines: each part on its own.
        if (depth < 3) for (sep in SEPARATORS) if (text.contains(sep)) {
            val parts = text.split(sep)
            val done = parts.map { translate(it, table, language, depth + 1) }
            if (done != parts) return done.joinToString(sep)
        }
        // Pieces: a line put together in code ("5 " + "دنانير"); each Arabic run on its own.
        var changed = false
        val pieced = PIECE.replace(text) { r ->
            val hit = table.exact[r.value]
            if (hit != null) { changed = true; hit } else r.value
        }
        return if (changed) pieced else text
    }

    private val SEPARATORS = listOf("\n", " · ", " — ")

    /** Runs of Arabic words, letters, marks and the spaces between them. */
    private val PIECE = Regex("[\\u0600-\\u06FF][\\u0600-\\u06FF\\u200c\\u200d ]*[\\u0600-\\u06FF]|[\\u0600-\\u06FF]")

    private fun load(language: Language): Table {
        val keys = Translations.keys()
        val values = Translations.values(language.code)
        val exact = HashMap<String, String>(keys.size * 2)
        val patterns = ArrayList<Pair<Regex, List<Part>>>()
        for (i in keys.indices) {
            val k = keys[i]
            val v = values.getOrNull(i)?.takeIf { it.isNotEmpty() } ?: continue
            if (!k.contains('{')) { exact[k] = v.replace("{{", "{").replace("}}", "}"); continue }
            val regex = patternOf(k) ?: continue
            patterns += regex to partsOf(v)
        }
        // Longer patterns first, so the most particular line wins.
        patterns.sortByDescending { it.first.pattern.length }
        return Table(exact, patterns)
    }

    /** "ربحت {0} دينار" -> ^ربحت (.+?) دينار$; a pattern with no Arabic of its own is left out. */
    private fun patternOf(key: String): Regex? {
        val sb = StringBuilder()
        var i = 0
        var literal = StringBuilder()
        var slots = 0
        fun flush() { if (literal.isNotEmpty()) { sb.append(Regex.escape(literal.toString())); literal = StringBuilder() } }
        while (i < key.length) {
            val c = key[i]
            when {
                key.startsWith("{{", i) -> { literal.append('{'); i += 2 }
                key.startsWith("}}", i) -> { literal.append('}'); i += 2 }
                c == '{' -> {
                    val end = key.indexOf('}', i)
                    if (end < 0) return null
                    flush(); sb.append("([\\s\\S]*?)"); slots++; i = end + 1
                }
                else -> { literal.append(c); i++ }
            }
        }
        flush()
        if (slots == 0) return null
        // Both braces escaped: Android reads patterns with ICU, which refuses a bare «}» that a
        // computer and a browser let pass, and the app closed on picking any language but Arabic (Dec 27).
        val bare = key.replace(Regex("\\{\\d+\\}"), "")
        if (!hasArabic(bare)) return null
        return runCatching { Regex(sb.toString()) }.getOrNull()
    }

    private fun partsOf(value: String): List<Part> {
        val out = ArrayList<Part>()
        var i = 0
        val lit = StringBuilder()
        fun flush() { if (lit.isNotEmpty()) { out += Part.Lit(lit.toString()); lit.setLength(0) } }
        while (i < value.length) {
            val c = value[i]
            when {
                value.startsWith("{{", i) -> { lit.append('{'); i += 2 }
                value.startsWith("}}", i) -> { lit.append('}'); i += 2 }
                c == '{' -> {
                    val end = value.indexOf('}', i)
                    val n = if (end > i) value.substring(i + 1, end).toIntOrNull() else null
                    if (n == null) { lit.append(c); i++ } else { flush(); out += Part.Slot(n); i = end + 1 }
                }
                else -> { lit.append(c); i++ }
            }
        }
        flush()
        return out
    }
}
