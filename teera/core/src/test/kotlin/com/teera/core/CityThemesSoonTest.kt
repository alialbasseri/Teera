package com.teera.core

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Item 31: the «ثيمات المدن · قريباً» card, its words from the admin page and its switch. */
class CityThemesSoonTest {
    @Test
    fun `on by default, in the game's own words`() {
        val soon = AppConfig().cityThemes
        assertTrue(soon.on)
        for (code in ComingSoon.LANGUAGES) {
            assertEquals(ComingSoon.TITLE, soon.titleIn(code))
            assertEquals(ComingSoon.LINE, soon.lineIn(code))
        }
    }

    @Test
    fun `the admin's words in a language, the game's own where left empty`() {
        val soon = ComingSoon(title = mapOf("en" to "Iraq's cities", "ar" to " "), line = mapOf("ckb" to "هەولێر"))
        assertEquals("Iraq's cities", soon.titleIn("en"))
        assertEquals(ComingSoon.TITLE, soon.titleIn("ar"), "a blank one keeps the game's own")
        assertEquals("هەولێر", soon.lineIn("ckb"))
        assertEquals(ComingSoon.LINE, soon.lineIn("bdn"))
    }

    @Test
    fun `clean keeps only the game's languages, trimmed and short`() {
        val soon = ComingSoon(
            title = mapOf("en" to "  City themes  ", "fr" to "Thèmes", "ar" to ""),
            line = mapOf("ar" to "ب".repeat(80)),
        ).clean()
        assertEquals(mapOf("en" to "City themes"), soon.title)
        assertEquals(34, soon.line.getValue("ar").length)
    }

    @Test
    fun `an old config with no card reads as on, and off stays off`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        assertTrue(json.decodeFromString(AppConfig.serializer(), "{}").cityThemes.on)
        val off = AppConfig(cityThemes = ComingSoon(on = false))
        assertFalse(json.decodeFromString(AppConfig.serializer(), json.encodeToString(AppConfig.serializer(), off)).cityThemes.on)
    }
}
