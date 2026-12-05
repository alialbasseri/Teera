package com.teera.server

import com.teera.room.PlayerRow
import com.teera.room.SignInRow
import com.teera.room.groupPeople
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.h2.jdbcx.JdbcDataSource

/** The real-players page: every id on one account counts once, tests apart. */
class RealPlayersTest {
    private fun row(id: String, name: String = id, email: String = "", device: String = "", build: Int = 99, seen: Long = 1) =
        PlayerRow(id, id.take(6), name, firstSeen = seen, lastSeen = seen, appVersion = build, matches = 1, banned = false, device = device, email = email)

    @Test
    fun `ids on one account are one player, with every device`() {
        val players = listOf(
            row("main", "Ali", email = "ali@x.com", device = "Pixel 8", seen = 30),
            row("guest-pc", "Ali", device = "Windows PC", build = 20_005, seen = 20),
            row("guest-ip", "علي", device = "iPhone 15", build = 10_004, seen = 10),
            row("sara", "Sara", device = "Galaxy A54", seen = 5),
        )
        val links = listOf("main" to "ali@x.com", "guest-pc" to "ali@x.com", "guest-ip" to "ALI@x.com")
        val answer = groupPeople(players, links, emptyList(), now = 40)
        assertEquals(2, answer.real)
        val ali = answer.people.first { it.name == "Ali" }
        assertEquals("main", ali.id)
        assertEquals(3, ali.ids.size)
        assertEquals(setOf("android", "windows", "ios"), ali.devices.map { it.platform }.toSet())
        assertEquals(3, ali.matches)
    }

    @Test
    fun `tests are guessed from names and emulators, and the page's marks win`() {
        val players = listOf(
            row("t1", "Test 2"), row("t2", "Ali", device = "sdk_gphone64_x86_64"),
            row("t3", "تجربة"), row("real", "Haider", device = "Redmi Note 12"),
        )
        val guessed = groupPeople(players, emptyList(), emptyList())
        assertEquals(1, guessed.real)
        assertEquals(3, guessed.tests)
        val marked = groupPeople(players, emptyList(), emptyList(), marked = setOf("real"), unmarked = setOf("t2"))
        assertTrue(marked.people.first { it.id == "real" }.test)
        assertTrue(!marked.people.first { it.id == "t2" }.test)
    }

    @Test
    fun `a guest put back on the same phone is the same player, and scripts are tests`() {
        val players = listOf(
            row("g1", "Haider", device = "Redmi Note 12", seen = 1),
            row("g2", "haider", device = "Redmi Note 12", seen = 2),
            row("g3", "Haider", device = "Galaxy A54", seen = 3),
            row("probe-1", "Ali", device = "Pixel"),
            PlayerRow("s1", "s1", "Zed", 1, 1, 0, matches = 0, banned = false),
        )
        val answer = groupPeople(players, emptyList(), emptyList())
        assertEquals(2, answer.people.first { "g1" in it.ids }.ids.size)
        assertEquals("سكربت", answer.people.first { it.id == "s1" }.testReason)
        assertTrue(answer.people.first { it.id == "probe-1" }.test)
        assertEquals(2, answer.real)
    }

    @Test
    fun `the books keep every device and every sign-in link`() = runBlocking {
        val books = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })
        books.playerSeen("p1", "Ali", "", 99, "Pixel 8")
        books.playerSeen("p1", "Ali", "", 20_003, "Windows PC")
        books.playerSeen("p1", "Ali", "", 100, "Pixel 8")
        books.playerSeen("g1", "Ali", "", 10_002, "iPhone 15")
        books.signedIn(SignInRow(1, "g1", "Ali", "google", "ali@x.com", true))
        books.signedIn(SignInRow(2, "g2", "Bad", "google", "", false))
        books.flush()
        assertTrue(books.saveAccount("ali@x.com", "p1", "social:google"))
        val devices = books.devicesSeen()
        assertEquals(2, devices.count { it.playerId == "p1" })
        assertEquals(100, devices.first { it.device == "Pixel 8" }.appVersion)
        val links = books.accountLinks().toSet()
        assertEquals(setOf("p1" to "ali@x.com", "g1" to "ali@x.com"), links)
        val answer = groupPeople(books.players("", 100), links.toList(), devices)
        assertEquals(1, answer.people.size)
        assertEquals(3, answer.people[0].devices.size)
    }
}
