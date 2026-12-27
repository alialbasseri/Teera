package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The store's catalog and who owns what (item 10, Ali 20 Dec 2026). */
class StoreTest {
    private val locked = StoreRules(lockSince = 1_800_000_000_000L)

    @Test
    fun `every thing has its own id and the catalog covers the game's voices, stickers and pictures`() {
        val ids = Store.CATALOG.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "no two things share an id")
        assertEquals(Emote.BOARD.size, Store.CATALOG.count { it.section == StoreSection.VOICES })
        assertEquals(Emote.STICKERS.size + Emote.CAFE_STICKERS.size, Store.CATALOG.count { it.section == StoreSection.STICKERS })
        assertEquals(16, Store.CATALOG.count { it.section == StoreSection.AVATARS })
        assertEquals(Frames.ALL.size, Store.CATALOG.count { it.section == StoreSection.FRAMES })
        assertEquals(10, Store.FELTS.size)
        assertEquals(7, Store.BONES.size)
    }

    @Test
    fun `the road's and the pass's sticker prizes are the stickers they name`() {
        (DEFAULT_ROAD + DEFAULT_PASS).map { it.item }.filter { it.startsWith("sticker:") }.forEach { prize ->
            val item = assertNotNull(Store.item(prize), "$prize is in the store")
            assertTrue(item.earned.isNotEmpty(), "$prize is won, not bought")
            assertFalse(Store.forSale(item, StoreRules()))
        }
    }

    @Test
    fun `with the locks off everybody has every old thing, as before the store`() {
        Store.CATALOG.filter { it.legacy }.forEach { assertTrue(Store.owns(it.id, emptySet(), StoreRules()), it.id) }
        // The new ones are bought even then.
        assertFalse(Store.owns("felt:lapis", emptySet(), StoreRules()))
        assertFalse(Store.owns("avatar:9", emptySet(), StoreRules()))
    }

    @Test
    fun `with the locks on a newcomer has the starter things only`() {
        val voices = Emote.BOARD.filter { Store.owns(Store.voiceId(it), emptySet(), locked) }
        assertEquals(Store.STARTER_VOICES, voices.toSet())
        val stickers = (Emote.CAFE_STICKERS + Emote.STICKERS).filter { Store.owns(Store.stickerId(it), emptySet(), locked) }
        assertEquals(Store.STARTER_STICKERS, stickers.toSet())
        assertEquals(Store.STARTER_AVATARS, (0 until 16).filter { Store.owns(Store.avatarId(it), emptySet(), locked) }.toSet())
        assertTrue(Store.owns("felt:green", emptySet(), locked))
        assertFalse(Store.owns("felt:red", emptySet(), locked))
        assertTrue(Store.owns("bone:ivory", emptySet(), locked))
        assertFalse(Store.owns("bone:black", emptySet(), locked))
        // What they bought is theirs.
        assertTrue(Store.owns("voice:maqamat", setOf("voice:maqamat"), locked))
    }

    @Test
    fun `the players from before the locks keep every old thing, and the new ones only if the page says`() {
        val veteran = setOf(Store.VETERAN)
        Store.CATALOG.filter { it.legacy }.forEach { assertTrue(Store.owns(it.id, veteran, locked), it.id) }
        assertFalse(Store.owns("avatar:12", veteran, locked))
        assertTrue(Store.owns("avatar:12", veteran, locked.copy(veteransGetNew = true)))
    }

    @Test
    fun `the page's starter set and prices win`() {
        val rules = locked.copy(starter = setOf("voice:maqamat"), prices = mapOf("felt:lapis" to 999))
        assertTrue(Store.owns("voice:maqamat", emptySet(), rules))
        assertFalse(Store.owns("voice:afya", emptySet(), rules))
        assertEquals(999, Store.priceOf(Store.item("felt:lapis")!!, rules))
        // A price of nothing makes it everybody's.
        assertTrue(Store.owns("felt:lapis", emptySet(), rules.copy(prices = mapOf("felt:lapis" to 0))))
    }

    @Test
    fun `the day's deal is the same all day, changes from day to day, and takes its percent off`() {
        val rules = StoreRules(dealPercent = 30)
        val day = Store.dayOf(1_800_000_000_000L)
        val deal = assertNotNull(Store.dealOf(day, rules))
        assertEquals(deal, Store.dealOf(day, rules), "the same all day")
        assertTrue(Store.forSale(deal, rules) && !deal.starter)
        val full = Store.priceOf(deal, rules)
        assertEquals(full - full * 30 / 100, Store.priceToday(deal, rules, day))
        val week = (0 until 7).mapNotNull { Store.dealOf(day + it, rules)?.id }.toSet()
        assertTrue(week.size > 1, "not the same thing every day")
        assertEquals(null, Store.dealOf(day, rules.copy(dealPercent = 0)))
    }

    @Test
    fun `nonsense from the page is cleaned`() {
        val clean = Store.clean(StoreRules(lockSince = -5, prices = mapOf("felt:lapis" to -1, "hack" to 5), off = setOf("hack", "voice:afya"), dealPercent = 500))
        assertEquals(0, clean.lockSince)
        assertEquals(mapOf("felt:lapis" to 0), clean.prices)
        assertEquals(setOf("voice:afya"), clean.off)
        assertEquals(90, clean.dealPercent)
    }

    @Test
    fun seasonsRarityAndSets() {
        val r = StoreRules()
        val winter = Store.item("WINTER")!!
        val jan = 1767225600000L + 10 * 86_400_000L  // 2026-01-11
        val jul = 1782864000000L                     // 2026-07-01
        assertTrue(Store.forSale(winter, r, jan))
        assertFalse(Store.forSale(winter, r, jul))
        assertEquals("يرجع بموسم الشتاء", Store.howToGet(winter, r, jul))
        assertEquals(49, Store.seasonDaysLeft(winter, r, jan))
        assertEquals(2, Store.rarityOf(Store.item("frame:phoenix")!!, r))
        assertEquals(0, Store.rarityOf(Store.item("avatar:5")!!, r))
        assertEquals(1, Store.rarityOf(Store.item("avatar:5")!!, r.copy(rarity = mapOf("avatar:5" to 1))))
        val lockOn = r.copy(lockSince = 1)
        val babylon = Store.DEFAULT_SETS.first { it.id == "babylon" }
        assertTrue(Store.setsToPay(babylon.items, lockOn).any { it.id == "babylon" })
        assertTrue(Store.setsToPay(babylon.items + Store.setDone("babylon"), lockOn).none { it.id == "babylon" })
        assertTrue(Store.hasTicket(listOf(Store.ticketFor(7)), 7))
    }

    @Test
    fun `under the locks a newcomer has two free frames and buys the other three, the old players keep all five`() {
        val free = Frames.ALL.filter { it.how == "free" }.map { it.id }
        assertEquals(5, free.size)
        // Locks off: all five for everybody, as before.
        assertEquals(free.toSet(), Frames.owned(FrameFacts()).intersect(free.toSet()))
        // A newcomer under the locks: the starters only; the rest are for sale at the store's price.
        val newcomer = Frames.owned(FrameFacts(rules = locked))
        assertEquals(Frames.STARTER, newcomer.intersect(free.toSet()))
        (free - Frames.STARTER).forEach { id ->
            val item = Store.item(Frames.item(id))!!
            assertTrue(Store.forSale(item, locked), "$id is sold")
            assertTrue(Store.priceOf(item, locked) > 0)
        }
        // Bought, it is theirs; a player from before the locks has all five.
        assertTrue("ivory" in Frames.owned(FrameFacts(opened = setOf("frame:ivory"), rules = locked)))
        assertEquals(free.toSet(), Frames.owned(FrameFacts(opened = setOf(Store.VETERAN), rules = locked)).intersect(free.toSet()))
        // The admin page decides: another starter set, or a price of 0 makes one free again.
        assertTrue("olive" in Frames.owned(FrameFacts(rules = locked.copy(starter = setOf("frame:olive")))))
        assertTrue("lapis" in Frames.owned(FrameFacts(rules = locked.copy(prices = mapOf("frame:lapis" to 0)))))
        // The frames won by playing stay won, never bought, locks or not.
        assertFalse("streak30" in Frames.owned(FrameFacts(opened = setOf(Store.VETERAN), rules = locked)))
        assertFalse(Store.forSale(Store.item("frame:streak30")!!, locked))
    }

    @Test
    fun `training cups say how many wins the next one needs`() {
        val t = Training.of(mapOf("EASY" to 13, "HARD" to 10))
        assertEquals(7, Training.toNextCup(t, "EASY"))
        assertEquals(10, Training.toNextCup(t, "HARD"))
        assertEquals(10, Training.toNextCup(t, "NORMAL"))
        assertEquals(13 + 40, t.points)
    }
}
