package com.teera.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Windows app's notifications: where it asks, what it reads, when the tray is worth it. */
class DesktopPushTest {
    @Test
    fun `asks the game's own server for its box`() {
        val name = "poll:" + "0".repeat(32)
        assertEquals("https://teera.techvisi0n.com/push/poll?t=$name", DesktopPush.pollUrl("wss://teera.techvisi0n.com/ws", name))
        assertEquals("http://192.168.1.5:8080/push/poll?t=$name", DesktopPush.pollUrl("ws://192.168.1.5:8080/ws", name))
        assertEquals(null, DesktopPush.pollUrl("", name), "a Wi-Fi game on this computer has no box")
    }

    @Test
    fun `reads what waits, the room's code with it`() {
        val notes = DesktopPush.parse("""[{"title":"عزيمة على طيرة","body":"سارة يعزمك","code":"KHAN"},{"title":"يلا نلعب","body":"جماعتك بالقهوة"}]""")
        assertEquals(2, notes.size)
        assertEquals("KHAN", notes[0].code)
        assertEquals(null, notes[1].code)
        assertEquals(emptyList(), DesktopPush.parse("not json"))
    }

    @Test
    fun `stays in the tray only for a player who wants some notification`() {
        assertTrue(DesktopPush.wanted(com.teera.core.NotifyPrefs()))
        val allOff = com.teera.core.NotifyKind.CHOICES.map { it.first }.toSet()
        assertFalse(DesktopPush.wanted(com.teera.core.NotifyPrefs(off = allOff)))
    }
}
