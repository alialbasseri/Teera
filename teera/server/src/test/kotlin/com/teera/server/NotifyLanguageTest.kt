package com.teera.server

import com.teera.core.I18n
import com.teera.core.NotifyPrefs
import com.teera.core.Words
import com.teera.room.NotifyGate
import com.teera.room.NotifyRules
import com.teera.room.Pusher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Review item 24: each player's notifications come in the language their app is in. */
class NotifyLanguageTest {
    private val gate = NotifyGate(Pusher.NONE, com.teera.room.Records.NONE, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
    private fun arabic(s: String) = s.any { it in '\u0600'..'\u06FF' }

    @Test
    fun `the game's own notifications in English and Kurdish`() {
        assertEquals("Your turn in Teera!" to "The table is waiting for you, come back and play", gate.inLanguage("en", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب"))
        val (it1, ib1) = gate.inLanguage("en", "عزيمة على طيرة", "Ali يعزمك على طاولته")
        assertEquals("Invited to a Teera table", it1)
        assertTrue(ib1.startsWith("Ali") && !arabic(ib1), ib1)
        val (t, b) = gate.inLanguage("en", "Ali هسه أونلاين 🟢", "تعال العبوا سوا")
        assertEquals("Ali is online now 🟢", t)
        assertEquals("Come play together", b)
        // A player's name in Arabic stays as it is.
        assertEquals("علي is online now 🟢", gate.inLanguage("en", "علي هسه أونلاين 🟢", "تعال العبوا سوا").first)
        val (kt, kb) = gate.inLanguage("ckb", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب")
        assertEquals("نۆرەی تۆیە لە تەیرە!", kt)
        assertNotEquals("الطاولة تنتظرك، ارجع العب", kb)
        assertNotEquals("دورك بطيرة!", gate.inLanguage("bdn", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب").first)
        // Arabic stays Arabic.
        assertEquals("دورك بطيرة!" to "x", gate.inLanguage("ar", "دورك بطيرة!", "x"))
        // Missions: "3 مهام" inside the line.
        assertTrue(!arabic(gate.inLanguage("en", "دنانيرك تنطرك 🪙", "خلصت 3 مهام وما أخذت جائزتها").second))
    }

    @Test
    fun `words the admin page wrote go in Arabic, title and body together`() {
        assertEquals("دورك بطيرة!" to "ارجع بسرعة يا بطل", gate.inLanguage("en", "دورك بطيرة!", "ارجع بسرعة يا بطل"))
    }

    @Test
    fun `every reminder line is known in every language`() {
        val values = mapOf("name" to "Ali", "title" to "King", "rank" to "3", "live" to "5")
        val all = ReminderLines.LINES + ReminderLines.TITLE + ReminderLines.RANK + ReminderLines.LIVE
        for ((title, body) in all) {
            val t = Words.fill(title, values)
            val b = Words.fill(body, values)
            val (et, eb) = gate.inLanguage("en", t, b)
            assertTrue(!arabic(et) && !arabic(eb), "not in English: $t / $b -> $et / $eb")
            for (lang in listOf("ckb", "bdn")) {
                assertTrue(I18n.known(t, lang) != null && I18n.known(b, lang) != null, "not in $lang: $t / $b")
            }
        }
    }

    @Test
    fun `the app's language is kept with the player's choices`() {
        assertEquals("ar", NotifyRules.clean(NotifyPrefs(lang = "xx")).lang)
        assertEquals("ckb", NotifyRules.clean(NotifyPrefs(lang = "ckb")).lang)
        val sent = ArrayList<Pair<String, String>>()
        val real = NotifyGate(object : Pusher {
            override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) { sent += title to body }
        }, com.teera.room.Records.NONE, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        real.set("p1", NotifyPrefs(lang = "en"))
        real.notify("p1", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب", mapOf("kind" to "turn", "say" to "turn"))
        real.notify("p2", "دورك بطيرة!", "الطاولة تنتظرك، ارجع العب", mapOf("kind" to "turn", "say" to "turn"))
        assertEquals(listOf("Your turn in Teera!" to "The table is waiting for you, come back and play", "دورك بطيرة!" to "الطاولة تنتظرك، ارجع العب"), sent)
        assertEquals("Your turn in Teera!", I18n.whole("دورك بطيرة!", "en"))
    }
}
