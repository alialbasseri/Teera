package com.teera.core

/**
 * The game's words in another language (review item 24), for the screens and for the server's
 * notifications alike. The words are written in Arabic in the code; [tr] looks a line up in
 * [Translations] (made by tools/i18n/build.py from tools/i18n/translations.tsv): whole lines
 * first, then lines with numbers or names in them, then pieces. Anything not translated, and
 * everything in Arabic ("ar"), comes back as it is.
 */
object I18n {
    /** The languages besides Arabic: Kurdish Sorani, Kurdish Badini, English. */
    val CODES: Set<String> = setOf("ar", "ckb", "bdn", "en")

    private class Table(val exact: HashMap<String, String>, val patterns: List<Pair<Regex, List<Part>>>)

    /** A piece of a translated pattern: words, or the n-th value taken from the Arabic. */
    private sealed class Part {
        class Lit(val s: String) : Part()
        class Slot(val n: Int) : Part()
    }

    private val tables = HashMap<String, Table>()

    /** For the test pictures: every line that still shows Arabic in another language. */
    var missed: MutableSet<String>? = null
    private val cache = HashMap<String, HashMap<String, String>>()

    fun tr(text: String, language: String): String {
        if (language == "ar" || language !in CODES || text.isEmpty() || !hasArabic(text)) return text
        val memo = cache.getOrPut(language) { HashMap() }
        memo[text]?.let { return it }
        val table = tables.getOrPut(language) { load(language) }
        val out = translate(text, table, language, 0)
        missed?.let { if (if (language == "en") hasArabic(out) else out == text) it += text }
        if (memo.size > 4000) memo.clear()
        memo[text] = out
        return out
    }

    /**
     * For the server's notifications: the line only when all of it is known (whole lines, or
     * lines with names and numbers in them), else the Arabic as it is, never half and half.
     * A name or number in a line stays as it is unless it is itself a known word (a league's name).
     */
    fun whole(text: String, language: String): String = known(text, language) ?: text

    /** [whole]'s answer, or null when the line is not known whole (a line with no Arabic is known as it is). */
    fun known(text: String, language: String): String? {
        if (language == "ar" || language !in CODES || text.isEmpty() || !hasArabic(text)) return text
        val table = tables.getOrPut(language) { load(language) }
        return full(text, table, true) ?: full(text, table, false)
    }

    /**
     * The line when all of it is known. [strict]: every Arabic name or word that a pattern
     * leaves in it must be known too (so "{0} يوم" never swallows a whole sentence); not
     * strict: a pattern's Arabic values stay as they are (a player's name).
     */
    private fun full(text: String, table: Table, strict: Boolean, depth: Int = 0, seps: Int = 0): String? {
        if (text.isEmpty() || !hasArabic(text)) return text
        table.exact[text]?.let { return it }
        val trimmed = text.trim()
        if (trimmed != text) table.exact[trimmed]?.let { return text.replace(trimmed, it) }
        if (depth < 2) for ((regex, parts) in table.patterns) {
            val m = regex.matchEntire(text) ?: continue
            val out = StringBuilder()
            var ok = true
            for (p in parts) when (p) {
                is Part.Lit -> out.append(p.s)
                is Part.Slot -> {
                    val v = m.groupValues.getOrElse(p.n + 1) { "" }
                    val done = full(v, table, strict, depth + 1, seps)
                    if (done == null && strict) { ok = false; break }
                    out.append(done ?: v)
                }
            }
            if (ok) return out.toString()
        }
        if (seps < 2) for (sep in SEPARATORS) if (text.contains(sep)) {
            val done = text.split(sep).map { full(it, table, strict, depth, seps + 1) ?: return null }
            return done.joinToString(sep)
        }
        return null
    }

    private fun hasArabic(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' }

    private fun translate(text: String, table: Table, language: String, depth: Int): String {
        table.exact[text]?.let { return it }
        // Known whole, every piece of it: that first.
        if (depth == 0) full(text, table, true)?.let { return it }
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

    private fun load(language: String): Table {
        val keys = Translations.keys()
        val values = Translations.values(language)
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
