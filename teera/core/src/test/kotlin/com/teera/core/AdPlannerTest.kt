package com.teera.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdPlannerTest {
    private val rules = AdRules(everyGames = 3, minGapMinutes = 4, maxPerDay = 2, freshGames = 3, sittingGames = 1)
    private fun played(games: Int, m: AdMemory = AdMemory(day = "d")) = (1..games).fold(m) { acc, _ -> AdPlanner.gameEnded(acc) }

    @Test
    fun `a new player and a new sitting see no ad at first`() {
        assertFalse(AdPlanner.due(rules, played(2), 0, matchOver = true), "first games of their life")
        val sitting = AdPlanner.newSitting(played(10))
        assertFalse(AdPlanner.due(rules, AdPlanner.gameEnded(sitting), 0, matchOver = true), "first game of the sitting")
        assertTrue(AdPlanner.due(rules, played(10), 0, matchOver = true))
    }

    @Test
    fun `the gap, the minutes and the day's cap hold, and a match's end comes first`() {
        val m = played(10)
        val shown = AdPlanner.shown(m, "silencer", 1_000_000)
        assertFalse(AdPlanner.due(rules, played(5, shown), 1_000_000 + 60_000, true), "too soon in minutes")
        assertTrue(AdPlanner.due(rules, played(2, shown), 1_000_000 + 5 * 60_000, true), "a match's end: one game fewer")
        assertFalse(AdPlanner.due(rules, played(2, shown), 1_000_000 + 5 * 60_000, false), "mid-match: one game more")
        val twice = AdPlanner.shown(played(5, shown), "x", 2_000_000)
        assertFalse(AdPlanner.due(rules, played(9, twice), 9_000_000, true), "two a day at most")
        assertEquals(0, AdPlanner.today(twice, "next").shownToday)
    }

    @Test
    fun `closing ads at once makes them rarer, watching them brings them back`() {
        var m = played(10)
        repeat(4) { m = AdPlanner.closed(m, quick = true) }
        assertEquals(7, AdPlanner.gap(rules, m, matchOver = false))
        repeat(4) { m = AdPlanner.closed(m, quick = false) }
        assertEquals(4, AdPlanner.gap(rules, m, matchOver = false))
    }

    @Test
    fun `the house ad is picked by weight among the live ones under their limits`() {
        val ads = listOf(
            HouseAd("a", weight = 1),
            HouseAd("b", weight = 0),
            HouseAd("c", weight = 5, platforms = setOf("ios")),
            HouseAd("d", weight = 1, perDay = 1),
            HouseAd("e", weight = 1, spots = setOf(AdSpot.HOME)),
            HouseAd("f", weight = 1, endsAt = 10),
        )
        val m = AdMemory(seenToday = mapOf("d" to 1))
        repeat(50) { assertEquals("a", AdPlanner.pick(ads, "android", AdSpot.BETWEEN, 100, m, Random(it))?.id) }
        assertEquals("e", AdPlanner.pick(ads, "android", AdSpot.HOME, 100, m)?.id)
        assertNull(AdPlanner.pick(ads, "web", AdSpot.AFTER, 100, m))
    }

    @Test
    fun `the mix sends the share of slots to Google first, and the old way is all Google`() {
        assertEquals(100, AdRules().googleShare, "before item 1 Google always came first")
        assertTrue(AdPlanner.googleFirst(AdRules(googleShare = 100), Random(1)))
        assertFalse(AdPlanner.googleFirst(AdRules(googleShare = 0), Random(1)))
        val random = Random(7)
        val google = (1..10_000).count { AdPlanner.googleFirst(AdRules(googleShare = 70), random) }
        assertTrue(google in 6_700..7_300, "about 70 of every 100: $google")
    }

    @Test
    fun `an old setting with no mix reads as Google on, both kinds, first always`() {
        val old = Protocol.json.decodeFromString(AppConfig.serializer(), """{"adsOn":true,"adRules":{"everyGames":4}}""")
        assertTrue(old.adRules.googleBetween && old.adRules.googleRewarded)
        assertEquals(100, old.adRules.googleShare)
        assertEquals(4, old.adRules.everyGames)
    }

    @Test
    fun `the test units are Google's and the real ones are not`() {
        assertTrue(TestAds.isTest(TestAds.ANDROID_REWARDED) && TestAds.isTest(TestAds.IOS_APP))
        listOf(RealAds.ANDROID_APP, RealAds.ANDROID_REWARDED, RealAds.ANDROID_INTERSTITIAL, RealAds.IOS_APP, RealAds.IOS_REWARDED, RealAds.IOS_INTERSTITIAL)
            .forEach { assertFalse(TestAds.isTest(it), it) }
        assertEquals("pub-8409808508228842", RealAds.PUBLISHER)
    }

    @Test
    fun `the developer's own phones get Google's test units`() {
        val real = AppConfig(
            androidRewarded = RealAds.ANDROID_REWARDED, androidInterstitial = RealAds.ANDROID_INTERSTITIAL,
            iosRewarded = RealAds.IOS_REWARDED, iosInterstitial = RealAds.IOS_INTERSTITIAL,
            adTesters = listOf("ab12cd", "player-xyz"),
        )
        assertTrue(real.isAdTester("AB12CDEF-1234"), "by the six-letter code, any case")
        assertTrue(real.isAdTester("player-xyz"), "by the whole id")
        assertFalse(real.isAdTester("ZZ99YY-0000"))
        assertFalse(real.isAdTester(""))
        assertFalse(AppConfig().isAdTester("AB12CDEF"))
        val test = real.withTestUnits()
        listOf(test.androidRewarded, test.androidInterstitial, test.iosRewarded, test.iosInterstitial).forEach { assertTrue(TestAds.isTest(it), it) }
        assertEquals(real.adsOn, test.adsOn)
    }
}
