package com.teera.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SeasonTest {
    @Test
    fun `the count to New Year is in Baghdad time`() {
        // 19 Dec 2026, 12:00 Baghdad = 09:00 UTC: 12 days and 12 hours to midnight.
        val noon = WinterSeason.NEW_YEAR - ((12L * 24 + 12) * 60 * 60_000)
        assertEquals(Triple(12, 12, 0), WinterSeason.countdown(noon))
        assertEquals(Triple(0, 0, 0), WinterSeason.countdown(WinterSeason.NEW_YEAR + 1))
        assertFalse(WinterSeason.on(noon))
        assertTrue(WinterSeason.on(WinterSeason.NEW_YEAR))
        assertTrue(WinterSeason.newYearNight(WinterSeason.NEW_YEAR - 60_000))
        assertFalse(WinterSeason.newYearNight(WinterSeason.NEW_YEAR - 24 * 60 * 60_000))
    }

    @Test
    fun `the road gives each reward when its task is done`() {
        val road = rewardRoad(SeasonProgress(played = 4, won = 10, newYearNight = false))
        assertEquals(listOf(true, true, false, false), road.map { it.done })
        assertTrue(rewardRoad(SeasonProgress(played = 1, won = 0, newYearNight = true))[2].done)
    }
}
