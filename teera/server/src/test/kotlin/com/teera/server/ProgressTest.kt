package com.teera.server

import com.teera.core.Economy
import com.teera.core.MissionDef
import com.teera.core.MissionKind
import com.teera.core.RewardStep
import com.teera.room.Deed
import com.teera.room.GameClock
import com.teera.room.ProgressBook
import com.teera.room.ProgressRules
import com.teera.room.SeasonDeed
import com.teera.core.SeasonGoal
import com.teera.core.DEFAULT_PASS
import com.teera.core.OLD_PASS
import com.teera.room.dailyDinars
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.h2.jdbcx.JdbcDataSource

/** Missions, the chest, freezes, ads' dinars, the road, the pass and the weekly league. */
class ProgressTest {
    // Thursday 17 Dec 2026, noon in Baghdad.
    private var now = 1_797_498_000_000L
    private val day = 24L * 3600 * 1000

    private fun books(): SqlRecords {
        val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }
        return SqlRecords(source, clock = { now })
    }

    private val economy = Economy(
        missions = listOf(
            MissionDef("g3", MissionKind.GAME, 3, 40, "العب 3"),
            MissionDef("w1", MissionKind.WIN, 1, 60, "اربح"),
            MissionDef("b3", MissionKind.BOTS, 3, 30, "بوتات"),
        ),
        chestNeeds = 2, chestDinars = 400,
        road = listOf(RewardStep(20, dinars = 100, text = "100"), RewardStep(50, item = "frame:copper", text = "إطار")),
        adsPerDay = 2, adDinars = 100, adLater = emptyList(),
    )

    @Test
    fun `missions are counted, claimed once, and open the chest`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        val start = book.view("ali", economy)
        assertEquals(setOf("g3", "w1", "b3"), start.missions.map { it.id }.toSet())
        assertNull(book.claimMission("ali", "g3", economy), "not done yet")
        book.did("ali", "Ali", "", economy, listOf(Deed(MissionKind.GAME, 5)))
        assertEquals(3, book.view("ali", economy).missions.first { it.id == "g3" }.count, "never past the target")
        assertEquals(40, book.claimMission("ali", "g3", economy))
        assertNull(book.claimMission("ali", "g3", economy), "once")
        assertNull(book.claimChest("ali", economy), "one mission is not enough")
        book.did("ali", "Ali", "", economy, listOf(Deed(MissionKind.WIN)))
        assertEquals(60, book.claimMission("ali", "w1", economy))
        assertEquals(400, book.claimChest("ali", economy))
        assertNull(book.claimChest("ali", economy))
        books.flush()
        assertEquals(500, books.wallet("ali")?.first)
        // The next day the missions start again; the week's count stays.
        now += day
        val next = book.view("ali", economy)
        assertTrue(next.missions.all { it.count == 0 && !it.claimed })
        assertEquals(2, next.weekDone)
    }

    @Test
    fun `a mission done also counts league and season points`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        val e = economy.copy(xpMission = 20)
        book.did("ali", "Ali", "", e, listOf(Deed(MissionKind.BOTS, 3)))
        assertEquals(0, book.view("ali", e).league.xp, "bots alone give no league points")
        assertEquals(30, book.claimMission("ali", "b3", e, "Ali", ""))
        val after = book.view("ali", e)
        assertEquals(20, after.league.xp)
        assertEquals(1, after.league.rank)
        assertEquals("Ali", after.league.rows.single().name)
        assertEquals(20, after.seasonXp)
        books.flush()
        assertEquals(30, books.wallet("ali")?.first, "and the dinars")
    }

    @Test
    fun `the day's three missions change every day at midnight in Baghdad`() = runBlocking {
        val e = Economy()
        val book = ProgressBook(books()) { now }
        // Wednesday 23 Dec 2026, 23:59 in Baghdad (20:59 UTC).
        now = 1_798_059_540_000L
        assertEquals("2026-12-23", GameClock.day(now))
        val before = book.view("ali", e).missions.map { it.id }
        now += 2 * 60_000L
        assertEquals("2026-12-24", GameClock.day(now))
        val after = book.view("ali", e).missions.map { it.id }
        assertEquals(3, before.toSet().size)
        assertEquals(3, after.toSet().size)
        assertNotEquals(before.toSet(), after.toSet())
        // Over a month, for many players: three different missions a day, and the set changes
        // from one day to the next nearly always (two days may by chance draw the same three).
        var same = 0
        var pairs = 0
        for (player in (1..50).map { "player-$it" } + "2cd8e2ee-1f6f-4b61-962b-287dc7933eb6") {
            var last: Set<String>? = null
            for (d in 1..30) {
                val today = ProgressRules.pick(player, "2027-01-%02d".format(d), e)
                assertEquals(3, today.toSet().size)
                last?.let { pairs++; if (it == today.toSet()) same++ }
                last = today.toSet()
            }
        }
        assertTrue(same * 10 < pairs, "the same three two days running $same times of $pairs")
    }

    @Test
    fun `progress is kept in the books across a restart`() = runBlocking {
        val books = books()
        ProgressBook(books) { now }.did("ali", "Ali", "", economy, listOf(Deed(MissionKind.BOTS, 2)), stars = 7)
        books.flush()
        val again = ProgressBook(books) { now }.view("ali", economy)
        assertEquals(2, again.missions.first { it.id == "b3" }.count)
        assertEquals(7, again.stars)
    }

    @Test
    fun `after the day's full ads come smaller rewards, step by step, then none`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        val stepped = economy.copy(adsPerDay = 2, adDinars = 100, adLater = listOf(com.teera.core.AdStep(50, 2), com.teera.core.AdStep(25, 1)))
        val start = book.view("ali", stepped)
        assertEquals(5, start.adsLeft)
        assertEquals(100, start.adDinars)
        assertEquals(2, start.adsAtThisPay)
        assertEquals(50, start.adThenDinars)
        val paid = (1..6).map { book.adWatched("ali", stepped) }
        assertEquals(listOf(100, 100, 50, 50, 25, 0), paid)
        books.flush()
        assertEquals(325, books.wallet("ali")?.first)
        val end = book.view("ali", stepped)
        assertEquals(0, end.adsLeft)
        assertEquals("خلصت إعلانات اليوم، ترجع باچر", com.teera.room.adNote(0, book.adRun("ali", stepped)))
        now += day
        assertEquals(100, book.adWatched("ali", stepped), "a new day starts at the full reward")
    }

    @Test
    fun `ads pay a few times a day, freezes cost dinars and keep a run`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        assertEquals(100, book.adWatched("ali", economy))
        assertEquals(100, book.adWatched("ali", economy))
        assertEquals(0, book.adWatched("ali", economy), "the day's cap")
        books.flush()
        assertTrue(book.buyFreeze("ali", economy.copy(freezePrice = 150)))
        assertFalse(book.buyFreeze("ali", economy.copy(freezePrice = 150)), "too few dinars left")
        books.flush()
        assertEquals(50, books.wallet("ali")?.first)
        now += day
        assertEquals(100, book.adWatched("ali", economy), "a new day, new ads")

        // The run: two days, one missed, the freeze keeps it going.
        books.playerSeen("ali", "Ali", "")
        books.flush()
        assertEquals(1, books.dailyVisit("ali")?.streak)
        now += day
        assertEquals(2, books.dailyVisit("ali")?.streak)
        now += 2 * day
        val kept = books.dailyVisit("ali", freezes = 1)
        assertEquals(3, kept?.streak)
        assertEquals(1, kept?.froze)
        now += 3 * day
        assertEquals(1, books.dailyVisit("ali", freezes = 1)?.streak, "two days missed, one freeze: gone")
    }

    @Test
    fun `a won match's dinars can be doubled once by a video, a few times a day, for a while`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        val e = economy.copy(doubleWinPerDay = 2)
        assertEquals(0, book.view("ali", e).doubleWin, "nothing won yet")
        assertEquals(0, book.doubleWin("ali", e))
        book.won("ali", 30, e)
        assertEquals(30, book.view("ali", e).doubleWin)
        assertEquals(30, book.doubleWin("ali", e))
        assertEquals(0, book.doubleWin("ali", e), "once per win")
        assertEquals(0, book.view("ali", e).doubleWin)
        // Too late: past the minutes.
        book.won("ali", 30, e)
        now += (com.teera.core.DOUBLE_WIN_MINUTES + 1) * 60_000L
        assertEquals(0, book.doubleWin("ali", e), "too late")
        // A match lost after a win ends the offer.
        book.won("ali", 30, e)
        book.won("ali", 0, e)
        assertEquals(0, book.view("ali", e).doubleWin)
        // The day's cap, and switched off from the admin page.
        book.won("ali", 30, e)
        assertEquals(30, book.doubleWin("ali", e))
        book.won("ali", 30, e)
        assertEquals(0, book.doubleWin("ali", e), "two a day")
        now += day
        book.won("ali", 30, e)
        assertEquals(0, book.view("ali", e.copy(doubleWinOn = false)).doubleWin)
        assertEquals(30, book.doubleWin("ali", e), "a new day")
        books.flush()
        assertEquals(90, books.wallet("ali")?.first)
    }

    @Test
    fun `the season's ticket counts games, wins, days and the night, each stop once`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        val e = economy.copy(
            pass = listOf(
                RewardStep(1, dinars = 20, text = "ثلج", goal = SeasonGoal.PLAY),
                RewardStep(2, dinars = 50, text = "50", goal = SeasonGoal.DAYS),
                RewardStep(1, item = "frame:fireworks", text = "راس السنة", goal = SeasonGoal.NIGHT),
                RewardStep(2, item = "frame:snow", text = "ثلج", goal = SeasonGoal.WIN),
                RewardStep(1, dinars = 30, text = "ويا ناس", goal = SeasonGoal.PEOPLE),
            ),
        )
        // Before the season (17 Dec) nothing counts.
        book.did("ali", "Ali", "", e, emptyList(), season = SeasonDeed(played = 3, won = 1))
        assertEquals(0, book.view("ali", e).seasonPlayed)
        now += 8 * day // 25 Dec, inside the season
        assertNull(book.claimStep("ali", 1, true, e, SeasonGoal.PLAY), "nothing played yet")
        book.did("ali", "Ali", "", e, emptyList(), season = SeasonDeed(played = 2))
        book.did("ali", "Ali", "", e, emptyList(), season = SeasonDeed(won = 1))
        val v = book.view("ali", e)
        assertEquals(2, v.seasonPlayed)
        assertEquals(1, v.seasonWon)
        assertEquals(1, v.seasonDays, "one day however many games")
        assertEquals(listOf(2, 1, 0, 1, 0), v.pass.map { it.have })
        assertEquals("العب جيم واحد", v.pass[0].words)
        assertEquals(20, book.claimStep("ali", 1, true, e, SeasonGoal.PLAY)?.dinars)
        assertNull(book.claimStep("ali", 1, true, e, SeasonGoal.PLAY), "once")
        assertNull(book.claimStep("ali", 2, true, e, SeasonGoal.DAYS), "one day so far")
        assertNull(book.claimStep("ali", 1, true, e, SeasonGoal.PEOPLE), "a win on the bots is not with people")
        assertNull(book.claimStep("ali", 1, true, e), "an old app asks for a points step that is not there")
        now += day
        book.did("ali", "Ali", "", e, emptyList(), season = SeasonDeed(played = 1, won = 1, people = 1))
        assertEquals(50, book.claimStep("ali", 2, true, e, SeasonGoal.DAYS)?.dinars)
        assertEquals("frame:snow", book.claimStep("ali", 2, true, e, SeasonGoal.WIN)?.item)
        assertEquals(30, book.claimStep("ali", 1, true, e, SeasonGoal.PEOPLE)?.dinars)
        assertNull(book.claimStep("ali", 1, true, e, SeasonGoal.NIGHT), "not the night yet")
        now = e.nightFrom + 3_600_000L // New Year's Eve, 9 in the evening
        book.did("ali", "Ali", "", e, emptyList(), season = SeasonDeed(played = 1))
        assertTrue(book.view("ali", e).seasonNight)
        assertEquals("frame:fireworks", book.claimStep("ali", 1, true, e, SeasonGoal.NIGHT)?.item)
        assertTrue(book.view("ali", e).pass.all { it.claimed })
        // A new season starts the counts again.
        val next = e.copy(season = "ربيع 2027", seasonEnds = e.seasonEnds + 100 * day)
        assertEquals(0, book.view("ali", next).seasonPlayed)
        assertFalse(book.view("ali", next).pass.any { it.claimed })
        books.flush()
        assertEquals(100 to listOf("frame:snow", "frame:fireworks"), books.wallet("ali")?.let { it.first to it.second.filter { s -> s.startsWith("frame:") } })
    }

    @Test
    fun `the winter ticket has many stops spread over the season, and the old pass gives way to it`() {
        assertTrue(DEFAULT_PASS.size >= 12)
        assertEquals(DEFAULT_PASS.size, DEFAULT_PASS.map { it.key }.distinct().size, "each stop its own")
        assertTrue(DEFAULT_PASS.count { it.goal == SeasonGoal.DAYS } >= 3, "days played carry it over the season")
        assertTrue(DEFAULT_PASS.all { it.dinars > 0 || it.item.isNotEmpty() }, "every stop gives something")
        assertEquals(DEFAULT_PASS, com.teera.room.AppSettings.cleanEconomy(Economy(pass = OLD_PASS)).pass)
        assertEquals(DEFAULT_PASS, com.teera.room.AppSettings.cleanEconomy(Economy()).pass, "kept in its order")
    }

    @Test
    fun `the road gives each step once it is reached`() = runBlocking {
        val books = books()
        val book = ProgressBook(books) { now }
        assertNull(book.claimStep("ali", 20, false, economy))
        book.did("ali", "Ali", "", economy, emptyList(), stars = 55)
        assertEquals(100, book.claimStep("ali", 20, false, economy)?.dinars)
        assertNull(book.claimStep("ali", 20, false, economy))
        assertEquals("frame:copper", book.claimStep("ali", 50, false, economy)?.item)
        books.flush()
        assertEquals(100 to listOf("frame:copper"), books.wallet("ali"))
    }

    @Test
    fun `the league puts players in groups and settles the week`() = runBlocking {
        val books = books()
        val e = economy.copy(leagueSize = 3, leagueUp = 1, leagueDown = 1, leaguePrizes = listOf(300))
        val book = ProgressBook(books) { now }
        for ((i, id) in listOf("a", "b", "c", "d").withIndex()) book.did(id, id, "", e, emptyList(), xp = 10 * (i + 1))
        val a = book.view("a", e).league
        assertEquals(3, a.rows.size, "a group of three")
        assertEquals(3, a.rank)
        assertEquals("c", a.rows.first().playerId)
        assertEquals(1, book.view("d", e).league.rows.size, "the fourth starts a new group")
        // Next week: the first goes up with the prize, the others stay.
        now += 7 * day
        val c = book.view("c", e).league
        assertEquals(1, c.tier)
        assertTrue(c.note.contains("فضة"))
        assertEquals("", book.view("c", e).league.note.let { book.takeNote("c"); book.view("c", e).league.note })
        assertEquals(0, book.view("a", e).league.tier)
        books.flush()
        assertEquals(300, books.wallet("c")?.first)
    }

    @Test
    fun `days, weeks and the day's dinars`() {
        assertEquals("2026-12-17", GameClock.day(now))
        // Saturday starts the week in Iraq: Friday and Saturday fall in different weeks.
        assertNotEquals(GameClock.week(now + day), GameClock.week(now + 2 * day))
        assertEquals(GameClock.week(now + 2 * day), GameClock.week(now + 8 * day))
        assertEquals(now + 2 * day - 12 * 3600_000L, GameClock.weekEnds(now))
        assertEquals(20, dailyDinars(1, Economy()))
        assertEquals(100, dailyDinars(7, Economy()))
        assertEquals(100, dailyDinars(40, Economy()))
        assertEquals(ProgressRules.pick("ali", "2026-12-17", Economy()), ProgressRules.pick("ali", "2026-12-17", Economy()))
        assertEquals(3, ProgressRules.pick("ali", "2026-12-17", Economy()).size)
    }
}
