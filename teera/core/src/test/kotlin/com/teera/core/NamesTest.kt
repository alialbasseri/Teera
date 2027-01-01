package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One name, one player (review item 16): what counts as the same name, and what may be anybody's. */
class NamesTest {
    @Test
    fun `names that read the same are one name`() {
        val same = listOf("علي", "عَلي", "علی", "علي ⭐", " علي ", "عـلي", "عل\u200Bي")
        same.forEach { assertEquals(Names.key("علي"), Names.key(it), it) }
        assertEquals(Names.key("أحمد"), Names.key("احمد"))
        assertEquals(Names.key("فاطمة"), Names.key("فاطمه"))
        assertEquals(Names.key("مصطفى"), Names.key("مصطفي"))
        assertEquals(Names.key("كاظم"), Names.key("کاظم"))
        assertEquals(Names.key("Ali"), Names.key("ALI"))
        assertEquals(Names.key("Ali"), Names.key("A.li"))
        assertEquals(Names.key("Omar"), Names.key("Оmar"), "a Cyrillic O passes for a Latin one")
        assertEquals(Names.key("علي 7"), Names.key("علي ٧"))
        assertEquals(Names.key("علي 7"), Names.key("علي ۷"))
        // Different names stay different.
        assertNotEquals(Names.key("علي"), Names.key("عالي"))
        assertNotEquals(Names.key("علي"), Names.key("علي 2"))
        assertNotEquals(Names.key("گاطع"), Names.key("كاطع"))
    }

    @Test
    fun `what cannot be anybody's name`() {
        assertNotNull(Names.problem(""))
        assertNotNull(Names.problem("ع"))
        assertNotNull(Names.problem("⭐⭐⭐"), "no letters")
        assertNotNull(Names.problem("12345678901234567"), "too long")
        assertNotNull(Names.problem("بوت"))
        assertNotNull(Names.problem("بوت 2"))
        assertNotNull(Names.problem("Bot7"))
        assertNotNull(Names.problem("طيرة"))
        assertNotNull(Names.problem("player"))
        assertNotNull(Names.problem("فلان", extra = listOf("فلان")))
        assertNull(Names.problem("علي البصري"))
        assertNull(Names.problem("أبو بوتي"))
        assertNull(Names.problem("Ali 7"))
    }

    @Test
    fun `suggestions are free, fit and are not the name asked for`() {
        val taken = setOf(Names.key("أبو علي"), Names.key("علي 7"))
        val got = Names.suggestions("علي", { keys -> keys.filter { it !in taken }.toSet() })
        assertEquals(3, got.size)
        got.forEach {
            assertNull(Names.problem(it), it)
            assertTrue(Names.key(it) !in taken, it)
            assertNotEquals(Names.key("علي"), Names.key(it))
            assertTrue(it.length <= Names.MAX, it)
        }
        // A long name still gives names that fit.
        Names.candidates("عبدالرحمن البصري").forEach { assertTrue(it.length <= Names.MAX, it) }
        Names.candidates("Christopher Lee").forEach { assertTrue(it.length <= Names.MAX, it) }
        // A name the game keeps for itself gives other names, never "بوت 2".
        Names.candidates("بوت").forEach { assertNull(Names.problem(it), it) }
        // Even with nearly everything taken there is always something.
        val few = Names.suggestions("علي", { keys -> keys.drop(keys.size - 1).toSet() })
        assertEquals(1, few.size)
    }
}
