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

/** The look-up behind [tr], shared with the server (com.teera.core.I18n). */
object Words {
    /** For the test pictures: every line that still shows Arabic in another language. */
    var missed: MutableSet<String>?
        get() = com.teera.core.I18n.missed
        set(value) { com.teera.core.I18n.missed = value }

    fun tr(text: String, language: Language): String = com.teera.core.I18n.tr(text, language.code)
}
