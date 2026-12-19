package com.teera.server

import com.teera.core.NotifyKind
import com.teera.core.NotifyPrefs
import com.teera.room.NotifyRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The player's say over notifications: kinds, hours and the day's cap. */
class NotifyTest {
    @Test
    fun `nudges keep to the player's hours and cap, people at a table do not`() {
        val p = NotifyPrefs(blocks = setOf("asr", "evening"), cap = 2)
        assertTrue(NotifyRules.mayGo(p, NotifyKind.REMINDER, 17, 0))
        assertFalse(NotifyRules.mayGo(p, NotifyKind.REMINDER, 9, 0), "the morning is off")
        assertFalse(NotifyRules.mayGo(p, NotifyKind.MISSIONS, 21, 2), "the day's cap")
        assertTrue(NotifyRules.mayGo(p, NotifyKind.TURN, 3, 9), "a turn comes whatever the hour")
        assertTrue(NotifyRules.mayGo(p, "admin", 3, 9))
    }

    @Test
    fun `a kind switched off never comes, an invite to a table counts as an invitation`() {
        val p = NotifyPrefs(off = setOf(NotifyKind.INVITE, NotifyKind.FRIEND))
        assertFalse(NotifyRules.mayGo(p, "room", 18, 0))
        assertFalse(NotifyRules.mayGo(p, NotifyKind.FRIEND, 18, 0))
        assertTrue(NotifyRules.mayGo(p, NotifyKind.MATCH, 18, 0))
    }

    @Test
    fun `what comes from a phone is kept within sense`() {
        val clean = NotifyRules.clean(NotifyPrefs(off = setOf("turn", "hack"), blocks = setOf("noon", "nowhere"), cap = 99))
        assertEquals(setOf("turn"), clean.off)
        assertEquals(setOf("noon"), clean.blocks)
        assertEquals(10, clean.cap)
    }
}
