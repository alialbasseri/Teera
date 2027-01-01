package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreaksTest {
    @Test
    fun `marks come close together up to a month and further apart after`() {
        assertEquals(listOf(3, 7, 14, 30, 60, 100, 180, 365), Streaks.MARKS.map { it.days })
        assertEquals(Streaks.FIRST_TITLE, Streaks.titleOf(2))
        assertEquals("زبون جديد", Streaks.titleOf(3))
        assertEquals("صاحب التخت", Streaks.titleOf(45))
        assertEquals(4, Streaks.level(30))
        assertEquals(60, Streaks.next(30)?.days)
        assertNull(Streaks.next(400))
        assertEquals("سلطان الطيرة", Streaks.titleOf(400))
        assertEquals(14, Streaks.reachedToday(14)?.days)
        assertNull(Streaks.reachedToday(15))
    }
}
