package com.teera.server

import com.teera.core.DayBlock
import com.teera.core.NotifyDefault
import com.teera.core.NotifyKind
import com.teera.core.NotifyPrefs
import com.teera.core.ProgressView
import com.teera.core.StepView
import com.teera.room.NotifyRules
import com.teera.room.readyPrizes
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

    @Test
    fun `all day by default, evening only by choice, and the page's default until the player chooses`() {
        assertEquals(setOf("morning", "noon", "asr", "evening"), NotifyPrefs().blocks)
        assertTrue(NotifyRules.mayGo(NotifyPrefs(), NotifyKind.REMINDER, 10, 0), "a morning reminder comes by default")
        val page = NotifyDefault(blocks = DayBlock.EVENING, cap = 2)
        assertEquals(DayBlock.EVENING, NotifyPrefs().withDefault(page).blocks, "not chosen: the page's hours")
        assertEquals(2, NotifyPrefs().withDefault(page).cap)
        assertEquals(DayBlock.EVENING, NotifyPrefs(blocks = setOf("noon", "asr", "evening")).withDefault(page).blocks, "an older app's untouched default")
        val mine = NotifyPrefs(blocks = DayBlock.DEFAULT, chosen = true)
        assertEquals(DayBlock.DEFAULT, mine.withDefault(page).blocks, "chosen: the player's own")
        assertEquals(setOf("evening"), NotifyPrefs(blocks = setOf("evening"), cap = 3).withDefault(page).blocks, "an older app's own pick stays")
        val off = NotifyPrefs(off = setOf(NotifyKind.REMINDER)).withDefault(page)
        assertFalse(NotifyRules.mayGo(off, NotifyKind.REMINDER, 21, 0), "switched off stays off whatever the hours")
    }

    @Test
    fun `a day's reminders spread over the hours allowed`() {
        assertEquals(listOf("morning", "asr", "evening"), DayBlock.spread(DayBlock.DEFAULT, 3))
        assertEquals(listOf("morning", "evening"), DayBlock.spread(DayBlock.DEFAULT, 2))
        assertEquals(listOf("evening"), DayBlock.spread(DayBlock.DEFAULT, 1))
        assertEquals(listOf("morning", "noon", "asr", "evening"), DayBlock.spread(DayBlock.DEFAULT, 5))
        assertEquals(listOf("asr", "evening"), DayBlock.spread(DayBlock.EVENING, 3))
        assertEquals(emptyList(), DayBlock.spread(DayBlock.EVENING, 0))
        assertEquals(emptyList(), DayBlock.spread(emptySet(), 3))
    }
}

/** «جرّب إشعار»: a test notification after a few seconds, or why none can come. */
class PushCheckTest {
    @Test
    fun `a reachable phone gets a test notification, one a minute, and an unreachable one is told why`() = kotlinx.coroutines.runBlocking {
        var now = 1_000_000L
        val sent = java.util.concurrent.CopyOnWriteArrayList<String>()
        val pusher = object : com.teera.room.Pusher {
            override fun canReach(playerId: String) = playerId == "ali"
            override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) { sent += "$playerId:${data["kind"]}" }
        }
        val checks = com.teera.room.PushChecks(pusher, this, { now }, wait = 200)
        val first = checks.ask("ali") as com.teera.core.ServerMessage.TableNote
        assertTrue("سدّ طيرة" in first.text)
        assertTrue(sent.isEmpty(), "not at once: time to close the app")
        kotlinx.coroutines.delay(400)
        assertEquals(listOf("ali:test"), sent.toList())
        assertTrue("انطر" in (checks.ask("ali") as com.teera.core.ServerMessage.TableNote).text, "one a minute")
        now += 61_000
        checks.ask("ali")
        kotlinx.coroutines.delay(400)
        assertEquals(2, sent.size)
        assertEquals(com.teera.room.PushChecks.UNREACHED, (checks.ask("sara") as com.teera.core.ServerMessage.TableNote).text)
    }

    @Test
    fun `a prize reached and not taken is ready, the ticket's only while its season runs`() {
        val v = ProgressView(
            road = listOf(StepView(50, "", claimed = false, have = 60), StepView(100, "", claimed = false, have = 60), StepView(20, "", claimed = true, have = 60)),
            pass = listOf(StepView(1, "", claimed = false, goal = "play", have = 3), StepView(5, "", claimed = false, goal = "play", have = 3)),
            seasonEnds = 1_000L,
        )
        assertEquals(setOf("r:50", "p:play:1"), readyPrizes(v, now = 500L))
        assertEquals(setOf("r:50"), readyPrizes(v, now = 2_000L), "the season is over")
        assertEquals(setOf("p:play:1"), readyPrizes(v, now = 500L, road = false), "the road switched off")
    }
}
