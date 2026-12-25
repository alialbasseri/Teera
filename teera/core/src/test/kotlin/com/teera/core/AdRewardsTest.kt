package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** The day's rewarded ads: the full ones, then smaller rewards step by step (Ali, 20 Dec). */
class AdRewardsTest {
    private val e = Economy(adDinars = 100, adsPerDay = 6, adLater = listOf(AdStep(50, 4), AdStep(25, 4)))

    @Test
    fun `the full reward first, then each smaller step, then nothing`() {
        assertEquals(AdRun(pays = 100, atThisPay = 6, thenPays = 50, left = 14), e.adRun(0))
        assertEquals(AdRun(pays = 100, atThisPay = 1, thenPays = 50, left = 9), e.adRun(5))
        assertEquals(AdRun(pays = 50, atThisPay = 4, thenPays = 25, left = 8), e.adRun(6))
        assertEquals(AdRun(pays = 25, atThisPay = 1, thenPays = 0, left = 1), e.adRun(13))
        assertEquals(AdRun(0, 0, 0, 0), e.adRun(14))
        assertEquals(AdRun(0, 0, 0, 0), e.adRun(40))
    }

    @Test
    fun `no later steps means the day ends at the full ones, and empty steps are skipped`() {
        assertEquals(AdRun(0, 0, 0, 0), e.copy(adLater = emptyList()).adRun(6))
        val gaps = e.copy(adLater = listOf(AdStep(0, 3), AdStep(40, 0), AdStep(30, 2)))
        assertEquals(AdRun(pays = 100, atThisPay = 6, thenPays = 30, left = 8), gaps.adRun(0))
        assertEquals(AdRun(pays = 30, atThisPay = 2, thenPays = 0, left = 2), gaps.adRun(6))
        assertEquals(AdRun(pays = 50, atThisPay = 4, thenPays = 25, left = 8), e.copy(adDinars = 0).adRun(0))
    }

    @Test
    fun `settings saved before the steps existed still get the steps`() {
        val old = Protocol.json.decodeFromString(Economy.serializer(), """{"adDinars":100,"adsPerDay":6}""")
        assertEquals(DEFAULT_AD_LATER, old.adLater)
    }
}
