package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.Difficulty
import com.teera.core.InsightCounts
import com.teera.core.InsightReports
import com.teera.core.InsightTracker
import com.teera.core.Phase
import com.teera.core.Protocol
import com.teera.core.Room
import com.teera.core.Rules
import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.AnalyticsFilter
import com.teera.room.AnalyticsPage
import com.teera.room.AnalyticsReport
import com.teera.room.Analytics
import com.teera.room.GameClock
import com.teera.room.Insights
import com.teera.room.LiveNow
import com.teera.room.PlayerAnalytics
import com.teera.room.Tallies
import com.teera.room.Xlsx
import com.teera.room.adminPage
import kotlinx.coroutines.runBlocking
import org.h2.jdbcx.JdbcDataSource
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** «التحليلات» and «تحليل لعبك»: counted from real games, kept, read back, exported. */
class AnalyticsTest {
    private fun h2(): SqlRecords = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })

    /** Two people as partners (seats 0 and 2) against two bots, played to the end. */
    private fun match(a: String, b: String, seed: Long): List<Room.Happening> {
        val room = Room("ANL", a, Rules(target = 60))
        room.join(a, "Ali"); room.join(b, "Sara")
        room.takeSeat(b, 2)
        listOf(1, 3).forEach { room.setBot(a, it, true, Difficulty.NORMAL) }
        room.start(a, seed)
        val seen = mutableListOf<Room.Happening>()
        repeat(40_000) {
            seen += room.takeHappenings()
            val game = room.game ?: return seen
            when {
                game.phase == Phase.MATCH_OVER -> return seen + room.takeHappenings()
                game.phase == Phase.GAME_OVER -> room.nextGame(a)
                room.awaitingBot() -> room.stepBot()
                else -> {
                    val mover = listOf(a, b).firstOrNull { room.viewFor(it)?.isYourMove == true } ?: return seen
                    room.move(mover, room.viewFor(mover)!!.legalMoves.first())
                }
            }
        }
        return seen
    }

    @Test
    fun `a match's games are counted for each person in it, partners and all`() {
        val records = h2()
        val a = "a-" + UUID.randomUUID(); val b = "b-" + UUID.randomUUID()
        records.playerSeen(a, "Ali", "p:1"); records.playerSeen(b, "Sara", "p:2")
        val played = (1..3).map { match(a, b, it.toLong()) }
        played.forEach { h -> val id = UUID.randomUUID().toString(); h.forEach { records.happened(id, "ANL", it) } }
        records.flush()
        val games = played.sumOf { h -> h.count { it is Room.Happening.GameFinished } }
        val rows = runBlocking { records.insightGames(0) }
        assertEquals(games, rows.size)
        assertTrue(rows.all { it.seats[0] == a && it.seats[2] == b && it.seats[1] == null })
        val counts = Insights.countOnline(rows)
        assertEquals(games, counts.getValue(a).games)
        assertEquals(3, counts.getValue(a).matches)
        assertEquals(games, counts.getValue(a).partners.getValue(b)[0], "Sara is Ali's partner in every game")
        assertEquals(counts.getValue(a).teamWins, counts.getValue(b).teamWins, "partners win and lose together")
        assertTrue(counts.getValue(a).plays > 0)

        val (report, _) = runBlocking { Insights.reportOf(records, a) }
        assertEquals(6, report.skills.size)
        assertTrue(report.skills.all { it.score in 0..100 })
        assertTrue(report.style.isNotBlank())
        assertEquals(3, report.tips.size)
        assertEquals("Sara", report.partners.first().name)

        // The admin page's numbers and its Excel file, for the same games.
        val today = GameClock.day(System.currentTimeMillis())
        val raw = assertNotNull(runBlocking { records.analyticsRaw(Analytics.previous(today, today).first, today) })
        val r = Analytics.report(raw, AnalyticsFilter(today, today))
        assertEquals(games.toDouble(), r.kpis.first { it.key == "games" }.value)
        assertEquals(2.0, r.kpis.first { it.key == "people" }.value)
        assertTrue(r.actions.any { it.key == "g:tiles" && it.people == 2 })
        assertTrue(r.drill.getValue("games").byHour.sum() > 0)
        val file = Xlsx.write(AnalyticsPage.workbook(r))
        val entries = ZipInputStream(file.inputStream()).use { z -> generateSequence { z.nextEntry?.name }.toList() }
        assertTrue("xl/workbook.xml" in entries && entries.count { it.startsWith("xl/worksheets/") } >= 10, entries.toString())
        // A filter that leaves nobody: every number goes to nought.
        val none = Analytics.report(raw, AnalyticsFilter(today, today, platform = "ios"))
        assertEquals(0.0, none.kpis.first { it.key == "games" }.value)
    }

    @Test
    fun `the phone's counts of a match against the bots are kept once, and go with the account`() {
        val records = h2()
        val me = "solo-" + UUID.randomUUID()
        records.playerSeen(me, "Ali", "p:1")
        // The phone's own way: a tracker on the table it referees.
        val room = Room("SOLO", me, Rules(target = 60))
        room.join(me, "Ali"); (1..3).forEach { room.setBot(me, it, true, Difficulty.NORMAL) }
        room.start(me, 5)
        val tracker = InsightTracker(me) { 1_700_000_000_000 }
        repeat(40_000) {
            tracker.take(room.takeHappenings())
            val game = room.game ?: return@repeat
            when {
                game.phase == Phase.MATCH_OVER -> return@repeat
                game.phase == Phase.GAME_OVER -> room.nextGame(me)
                room.awaitingBot() -> room.stepBot()
                room.viewFor(me)?.isYourMove == true -> room.move(me, room.viewFor(me)!!.legalMoves.first())
            }
        }
        tracker.take(room.takeHappenings())
        tracker.emote("GULP")
        val counts = tracker.drain()
        assertTrue(counts.games > 0 && counts.matches == 1, counts.toString())
        // Sent twice (no answer heard the first time): kept once.
        Insights.keepSolo(records, me, 1_700_000_000_000, counts)
        Insights.keepSolo(records, me, 1_700_000_000_000, counts)
        records.flush()
        val kept = runBlocking { records.soloInsights("2000-01-01", me) }.getValue(me)
        assertEquals(counts.games, kept.games)
        assertEquals(1, kept.emotes["GULP"])
        // A phone that sends nonsense is not believed.
        Insights.keepSolo(records, me, 1_700_000_100_000, InsightCounts(games = 5000))
        records.flush()
        assertEquals(counts.games, runBlocking { records.soloInsights("2000-01-01", me) }.getValue(me).games)

        runBlocking { records.deletePlayer(me) }
        records.flush()
        assertTrue(runBlocking { records.soloInsights("2000-01-01", me) }.isEmpty(), "deleting the account deletes its analysis")
    }

    @Test
    fun `the analysis opens with dinars at its own price, and not before`() {
        val records = h2()
        val me = "buy-" + UUID.randomUUID()
        records.playerSeen(me, "Ali", "p:1")
        runBlocking { records.addDinars(me, 5000) }
        val app = AppConfig()
        val closed = runBlocking { Insights.answer(records, me, app) }
        assertEquals(false, closed.opened)
        assertEquals(com.teera.core.DEFAULT_INSIGHT_PRICE, closed.price)
        assertEquals(null, closed.report)
        runBlocking { records.buyWithDinars(me, com.teera.core.INSIGHT_ITEM, Insights.priceOf(app)) }
        val open = runBlocking { Insights.answer(records, me, app) }
        assertTrue(open.opened)
        assertEquals(5000 - com.teera.core.DEFAULT_INSIGHT_PRICE, open.dinars)
        assertEquals(1500, Insights.priceOf(app.copy(price = mapOf(com.teera.core.INSIGHT_ITEM to 1500))))
        assertTrue(runBlocking { Insights.answer(records, me, app.copy(features = app.features.copy(insight = false))) }.off)
    }

    @Test
    fun `the crowd puts a player's skills on the same scale as everybody's`() {
        val weak = InsightCounts(games = 40, plays = 200, earlyPlays = 120, heavyEarly = 20, blocks = 2, leftoverGames = 30, leftover = 900, alerts = 10, scored = 1200, scoredSq = 60000)
        val strong = InsightCounts(games = 40, plays = 200, earlyPlays = 120, heavyEarly = 90, blocks = 30, xs = 14, teeras = 4, leftoverGames = 22, leftover = 150, scored = 400, scoredSq = 6000)
        val crowd = List(10) { InsightReports.raw(if (it % 2 == 0) weak else strong) }
        val a = InsightReports.of(strong, InsightCounts(), crowd)
        val b = InsightReports.of(weak, InsightCounts(), crowd)
        assertTrue(a.skills.zip(b.skills).all { (x, y) -> x.score >= y.score }, "$a\n$b")
        assertTrue(Skill6.contains(a.style))
    }

    private val Skill6 = com.teera.core.Skill.entries.map { it.style } + "المتوازن"

    /** The admin page's «التحليلات», drawn from made-up numbers, for the screenshot sweep. */
    @Test
    fun `the analytics page draws`() {
        val records = h2()
        val a = "a-1"; val b = "b-2"
        records.playerSeen(a, "عبود نفط", "p:1", 31, "SM-S921B"); records.playerSeen(b, "سارة", "p:2", 10031, "iPhone15,2")
        repeat(4) { i -> val id = UUID.randomUUID().toString(); match(a, b, 10L + i).forEach { records.happened(id, "ANL", it) } }
        listOf(a to "android", b to "ios").forEach { (id, p) ->
            records.track(Tallies.OPEN, p, id, 3); records.track(Tallies.MINUTES, p, id, 48); records.track(Tallies.REGION, "IQ", id)
            records.track(Tallies.EARNED, "all", id, 640); records.track(Tallies.SPENT, "all", id, 250); records.track(Tallies.EMOTE, "FEEMA_BAAD", id, 7)
        }
        // Item 21: opened from a phone's game center.
        records.track(Tallies.TAP, "gamecenter:realme|open", a, 5); records.track(Tallies.TAP, "gamecenter:samsung|open", b, 2)
        records.flush()
        val today = GameClock.day(System.currentTimeMillis())
        val from = java.time.LocalDate.parse(today).minusDays(29).toString()
        val raw = assertNotNull(runBlocking { records.analyticsRaw(Analytics.previous(from, today).first, today) })
        val report = Analytics.report(raw, AnalyticsFilter(from, today))
        val centers = report.actions.filter { it.group == "مراكز الألعاب" }
        assertEquals(setOf("فتحوا طيرة من مركز الألعاب · ريلمي (Game Space)", "فتحوا طيرة من مركز الألعاب · سامسونگ (Game Launcher)"), centers.map { it.title }.toSet())
        assertEquals(5L, centers.first { "ريلمي" in it.title }.times)
        val (insight, counts) = runBlocking { Insights.reportOf(records, a) }
        val player = PlayerAnalytics(report.players.firstOrNull { it.id == a }, listOf(listOf(today, "3", "48", "12", "0", "640", "250")), report.actions, listOf(listOf("$today 21:40", "6", "فاز", "سارة")), insight, counts, true)
        val json = Protocol.json
        val stub = """<script>
            sessionStorage.setItem("teera-admin-page", "analytics");
            (function () {
              var answers = {
                "/admin/api/analytics?": ${json.encodeToString(AnalyticsReport.serializer(), report)},
                "/admin/api/analytics/player/": ${json.encodeToString(PlayerAnalytics.serializer(), player)},
                "/admin/api/analytics/settings": {"insightPrice":3500,"insightOn":true,"monthCardOn":true,"weeklyTo":[{"id":"a-1","name":"عبود نفط","value":0}]}
              };
              var real = window.fetch;
              window.fetch = function (url) {
                for (var k in answers) if (String(url).indexOf(k) === 0) return Promise.resolve(new Response(JSON.stringify(answers[k]), { headers: { "Content-Type": "application/json" } }));
                return Promise.resolve(new Response("{}", { headers: { "Content-Type": "application/json" } }));
              };
              if (location.hash === "#player") document.addEventListener("DOMContentLoaded", function () { setTimeout(function () { window.teeraAnalytics.openPlayer("a-1"); }, 400); });
              // Item 21: the game centers' rows, brought to the top of the page for the picture.
              if (location.hash === "#centers") document.addEventListener("DOMContentLoaded", function () { setTimeout(function () {
                var sel = document.getElementById("anActGroup"); sel.value = "مراكز الألعاب"; sel.dispatchEvent(new Event("change"));
                var card = document.getElementById("anActions").closest(".card"), page = document.getElementById("page-analytics");
                var head = card.previousElementSibling; page.insertBefore(card, page.firstChild); page.insertBefore(head, card);
              }, 1500); });
              if (location.hash === "#drill") document.addEventListener("DOMContentLoaded", function () { setTimeout(function () { var k = document.querySelector('.an-kpi[data-k="games"]'); if (k) k.click(); }, 1200); });
            })();
            </script>"""
        val page = adminPage(AdminOverview(LiveNow(0, 0, 0, 0, 0), null, AdminSettings())).replace("<script src=", stub + "<script src=")
        File("build/analytics-preview.html").writeText(page)
        assertTrue("page-analytics" in page && "التحليلات" in page)
    }
}
