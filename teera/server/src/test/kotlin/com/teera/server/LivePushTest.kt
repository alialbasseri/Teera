package com.teera.server

import com.teera.core.LiveState
import com.teera.core.Room
import com.teera.room.ANDROID_PUSH
import com.teera.room.Pusher
import com.teera.room.RoomRegistry
import com.teera.room.livePushes
import com.teera.room.pushAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Item 22: the server keeps the status bar of a player who left the app at a table up to date. */
class LivePushTest {
    private var now = 50_000L

    private class Heard : Pusher {
        val live = CopyOnWriteArrayList<Pair<String, Map<String, String>>>()
        override fun live(playerId: String, data: Map<String, String>) { live += playerId to data }
    }

    @Test
    fun `one quiet push for each change, only to players who look away`() {
        val room = Room("KHAN", hostId = "a", clock = { now }).apply {
            listOf("a" to "Ali", "b" to "Sara", "c" to "Omar", "d" to "Noor").forEach { (id, name) -> join(id, name) }
            start("a", seed = 7)
        }
        val holder = RoomRegistry.Holder(room)
        val heard = Heard()

        livePushes(holder, heard, on = true)
        assertTrue(heard.live.isEmpty(), "everyone is looking at the table")

        room.setAway("b", true)
        livePushes(holder, heard, on = true)
        livePushes(holder, heard, on = true)
        assertEquals(1, heard.live.size, "the same table is not sent twice")
        val (who, data) = heard.live.single()
        assertEquals("b", who)
        assertEquals("live", data["kind"])
        assertEquals("KHAN", data["code"])

        // A move changes whose turn it is: told again.
        val acting = room.game!!.actingSeat!!
        val actingId = room.info().seats.first { it.seat == acting }.playerId
        val move = room.viewFor(actingId)!!.legalMoves.first()
        room.move(actingId, move)
        livePushes(holder, heard, on = true)
        assertEquals(2, heard.live.size)
        assertTrue(LiveState.fromMap(heard.live.last().second) != null)

        // Back in the app, then away again: told afresh.
        room.setAway("b", false)
        livePushes(holder, heard, on = true)
        room.setAway("b", true)
        livePushes(holder, heard, on = true)
        assertEquals(3, heard.live.size)

        // The admin page's switch (features.liveActivity) off: nothing.
        room.setAway("c", true)
        livePushes(holder, heard, on = false)
        assertEquals(3, heard.live.size)
    }

    @Test
    fun `an Android phone's address is marked, a browser's and an iPhone's are not`() {
        assertEquals(ANDROID_PUSH + "abc:APA91b", pushAddress("abc:APA91b", "android"))
        assertEquals("abc:APA91b", pushAddress("abc:APA91b", "web"))
        assertEquals("apns:00ff", pushAddress("apns:00ff", "ios"))
        assertEquals("apnsla:00ff", pushAddress("apnsla:00ff", "ios"))
        assertEquals(ANDROID_PUSH + "abc", pushAddress(ANDROID_PUSH + "abc", "android"), "never marked twice")
    }
}
