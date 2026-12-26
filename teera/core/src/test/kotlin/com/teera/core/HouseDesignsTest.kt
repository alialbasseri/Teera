package com.teera.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Item 26: the Silencer and TechVision ads, their designs taking turns and their devices. */
class HouseDesignsTest {
    private val m = AdMemory()

    @Test
    fun `Silencer shows only on Android and TechVision everywhere, as they come`() {
        val ads = DEFAULT_HOUSE_ADS
        for (platform in listOf("ios", "windows", "web")) {
            repeat(60) {
                val pick = AdPlanner.pick(ads, platform, AdSpot.BETWEEN, 100, m, Random(it))
                assertNotNull(pick)
                assertTrue(pick.campaign != "silencer", "Silencer on $platform")
            }
            val home = AdPlanner.pick(ads, platform, AdSpot.HOME, 100, m)
            assertEquals("techvision", home?.campaign)
        }
        val seen = (0 until 300).mapNotNull { AdPlanner.pick(ads, "android", AdSpot.BETWEEN, 100, m, Random(it))?.campaign }.toSet()
        assertEquals(setOf("silencer", "techvision", "invite"), seen)
    }

    @Test
    fun `an uploaded design waits for its picture or video`() {
        val ads = DEFAULT_HOUSE_ADS
        val picks = (0 until 300).mapNotNull { AdPlanner.pick(ads, "web", AdSpot.BETWEEN, 100, m, Random(it))?.id }.toSet()
        assertTrue("tv-video" !in picks && "tv-square" !in picks)
        val uploaded = ads.map { if (it.id == "tv-video") it.copy(media = 5) else it }
        assertTrue((0 until 300).any { AdPlanner.pick(uploaded, "web", AdSpot.BETWEEN, 100, m, Random(it))?.id == "tv-video" })
        // Ads from before item 26 (media -1) show as they did.
        assertTrue(HouseAd("old").liveAt(1, "web", AdSpot.BETWEEN))
    }

    @Test
    fun `designs of one campaign take turns, and campaigns take turns`() {
        val ads = listOf(
            HouseAd("a1", kind = HouseKinds.TECHVISION_POSTER, campaign = "techvision"),
            HouseAd("a2", kind = HouseKinds.TECHVISION_POSTER, campaign = "techvision"),
            HouseAd("b1", kind = HouseKinds.SILENCER_POSTER, campaign = "silencer"),
        )
        var memory = AdMemory()
        val shown = mutableListOf<String>()
        repeat(600) { i ->
            val ad = AdPlanner.pick(ads, "android", AdSpot.BETWEEN, 100, memory, Random(i))!!
            shown += ad.id
            memory = AdPlanner.shown(memory, ad.id, 100, ad.group)
        }
        val again = shown.zipWithNext().count { (x, y) -> x == y }
        assertTrue(again < 120, "the same design came twice in a row $again times of 600")
        // Two campaigns: each gets a fair share.
        val silencer = shown.count { it == "b1" }
        assertTrue(silencer in 180..420, "silencer $silencer of 600")
    }

    @Test
    fun `the dinars video comes from the device's own videos or none`() {
        assertEquals("silencer", AdPlanner.pickVideo(DEFAULT_HOUSE_ADS, "android", 100, m)?.id)
        assertNull(AdPlanner.pickVideo(DEFAULT_HOUSE_ADS, "ios", 100, m))
        val uploaded = DEFAULT_HOUSE_ADS.map { if (it.id == "tv-video") it.copy(media = 5) else it }
        assertEquals("tv-video", AdPlanner.pickVideo(uploaded, "ios", 100, m)?.id)
    }

    @Test
    fun `a saved list from before gets the new designs once and keeps what the developer changed`() {
        val old = listOf(
            HouseAd("silencer", "Messenger Silencer", kind = HouseKinds.SILENCER_VIDEO, link = SILENCER_URL, weight = 3),
            HouseAd("mine", "my own", kind = HouseKinds.IMAGE, link = "https://example.com"),
        )
        val up = upgradeHouseAds(old, 0)
        assertEquals(setOf("android"), up.first { it.id == "silencer" }.platforms)
        assertEquals(3, up.first { it.id == "silencer" }.weight)
        assertTrue(up.any { it.id == "tv-poster" } && up.any { it.id == "mine" })
        assertEquals(up.map { it.id }.distinct(), up.map { it.id })
        // Saved again with its version: nothing more changes.
        assertEquals(up, upgradeHouseAds(up, HOUSE_ADS_VERSION))
        // A developer who chose every device for the Silencer keeps that choice.
        val chosen = listOf(HouseAd("silencer", kind = HouseKinds.SILENCER_VIDEO, platforms = setOf("android", "ios")))
        assertEquals(setOf("android", "ios"), upgradeHouseAds(chosen, 0).first().platforms)
    }

    @Test
    fun `the design tapped more is picked more, within half and double, after enough looks`() {
        val ads = listOf(
            HouseAd("t1", kind = HouseKinds.TECHVISION_POSTER, campaign = "techvision"),
            HouseAd("t2", kind = HouseKinds.TECHVISION_CARD, campaign = "techvision"),
            HouseAd("t3", kind = HouseKinds.VIDEO, campaign = "techvision", media = 5),
            HouseAd("s1", kind = HouseKinds.SILENCER_POSTER, campaign = "silencer"),
        )
        val seen = mapOf("t1" to 1000L, "t2" to 1000L, "t3" to 40L, "s1" to 5000L)
        val clicks = mapOf("t1" to 60L, "t2" to 10L, "t3" to 30L, "s1" to 10L)
        val b = AdPlanner.boosts(ads, seen, clicks)
        assertTrue((b["t1"] ?: 1f) > 1.2f, "tapped more: $b")
        assertTrue((b["t2"] ?: 1f) < 0.8f && (b["t2"] ?: 1f) >= 0.5f, "tapped less: $b")
        assertNull(b["t3"], "too few looks to judge")
        assertNull(b["s1"], "alone in its campaign")
        val picks = (0 until 2000).mapNotNull { AdPlanner.pick(ads.take(2), "web", AdSpot.BETWEEN, 100, m, Random(it), b)?.id }
        assertTrue(picks.count { it == "t1" } > picks.count { it == "t2" } * 1.5, "t1 ${picks.count { it == "t1" }} t2 ${picks.count { it == "t2" }}")
    }
}
