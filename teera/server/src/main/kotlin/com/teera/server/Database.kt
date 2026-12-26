package com.teera.server

import com.teera.core.GameEvent
import com.teera.core.Leaderboard
import com.teera.core.MatchDetail
import com.teera.core.MatchSummary
import com.teera.core.PlayedGame
import com.teera.core.RankedPair
import com.teera.core.RankedPlayer
import com.teera.core.Ranking
import com.teera.core.PlayerRecord
import com.teera.core.Protocol
import com.teera.core.Room
import com.teera.core.teamOf
import com.teera.room.AdCount
import com.teera.room.AdminStats
import com.teera.room.Engagement
import com.teera.room.IN_GAME_AD
import com.teera.room.PushStat
import com.teera.room.Ads
import com.teera.room.FeedbackItem
import com.teera.room.PlayerRow
import com.teera.room.SignInRow
import com.teera.room.SoloRun
import com.teera.room.StoredAccount
import com.teera.room.DayStat
import com.teera.room.DeviceSeen
import com.teera.room.Records
import java.util.concurrent.ConcurrentHashMap
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.net.URI
import java.net.URLDecoder
import java.sql.Connection
import java.sql.Types
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("Database")

/**
 * The server's books in a SQL database: Postgres in the cloud, H2 in the tests.
 *
 * Writes go onto one background thread in the order they happened, so a slow or sleeping
 * database never holds a table up; if it is down, the record is lost and the game goes
 * on. Times are kept as milliseconds since 1970, the way the rest of the game keeps them.
 */
class SqlRecords(
    internal val source: DataSource,
    private val clock: () -> Long = System::currentTimeMillis,
) : Records, TokenStore {

    /** Kept with the player, so a restart does not forget where to reach them. Called off the game's threads. */
    override fun save(playerId: String, token: String?) {
        withConnection { db ->
            db.prepareStatement("UPDATE players SET push_token = ? WHERE id = ?").use {
                if (token == null) it.setNull(1, Types.VARCHAR) else it.setString(1, token)
                it.setString(2, playerId)
                it.executeUpdate()
            }
        }
    }

    override fun load(playerId: String): String? = withConnection { db ->
        db.prepareStatement("SELECT push_token FROM players WHERE id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { row -> if (row.next()) row.getString(1) else null }
        }
    }

    // One writer, a bounded queue: a database that is gone for good must not eat the memory.
    private val writer = ThreadPoolExecutor(
        1, 1, 0, TimeUnit.MILLISECONDS, LinkedBlockingQueue(10_000),
        { task -> Thread(task, "records").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardPolicy(),
    )

    @Volatile
    private var ready = false

    private val creating = Any()

    private fun <T> withConnection(block: (Connection) -> T): T {
        source.connection.use { connection ->
            // One thread makes the tables; a read racing the first write must not try too.
            if (!ready) synchronized(creating) {
                if (!ready) {
                    createTables(connection)
                    ready = true
                }
            }
            return block(connection)
        }
    }

    private fun write(what: String, block: (Connection) -> Unit) {
        writer.execute {
            try {
                withConnection(block)
            } catch (e: Exception) {
                log.warn("could not record {}: {}", what, e.message)
            }
        }
    }

    /** Waits for every write so far to land. For tests and shutdown. */
    fun flush() {
        writer.submit {}.get(30, TimeUnit.SECONDS)
    }

    /** Days a player's opening of the app is already counted for, so each counts once a day. */
    private val visitsCounted = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    override fun playerSeen(playerId: String, name: String, avatar: String, appVersion: Int, device: String) = write("player") { db ->
        val now = clock()
        val updated = db.prepareStatement(
            "UPDATE players SET name = ?, avatar = ?, last_seen = ?, app_version = ?, device = COALESCE(NULLIF(?, ''), device) WHERE id = ?",
        ).use {
            it.setString(1, name); it.setString(2, avatar); it.setLong(3, now); it.setInt(4, appVersion); it.setString(5, device); it.setString(6, playerId)
            it.executeUpdate()
        }
        if (updated == 0) {
            db.prepareStatement("INSERT INTO players (id, name, avatar, first_seen, last_seen, app_version, device) VALUES (?, ?, ?, ?, ?, ?, ?)").use {
                it.setString(1, playerId); it.setString(2, name); it.setString(3, avatar)
                it.setLong(4, now); it.setLong(5, now); it.setInt(6, appVersion); it.setString(7, device)
                it.executeUpdate()
            }
        }
        // Every device a player opens the app on, for the developer's real-players page.
        if (device.isNotBlank()) {
            val known = db.prepareStatement("UPDATE devices SET last_seen = ?, app_version = ? WHERE player_id = ? AND device = ?").use {
                it.setLong(1, now); it.setInt(2, appVersion); it.setString(3, playerId); it.setString(4, device.take(80))
                it.executeUpdate()
            }
            if (known == 0) {
                db.prepareStatement("INSERT INTO devices (player_id, device, app_version, first_seen, last_seen) VALUES (?, ?, ?, ?, ?)").use {
                    it.setString(1, playerId); it.setString(2, device.take(80)); it.setInt(3, appVersion); it.setLong(4, now); it.setLong(5, now)
                    it.executeUpdate()
                }
            }
        }
        // Who opened the app which day, for the developer's numbers.
        val day = dayOf(now)
        if (visitsCounted.add("$playerId|$day")) {
            val seen = db.prepareStatement("SELECT 1 FROM visits WHERE player_id = ? AND on_day = ?").use {
                it.setString(1, playerId); it.setString(2, day)
                it.executeQuery().use { row -> row.next() }
            }
            if (!seen) {
                db.prepareStatement("INSERT INTO visits (player_id, on_day) VALUES (?, ?)").use {
                    it.setString(1, playerId); it.setString(2, day)
                    it.executeUpdate()
                }
            }
        }
    }

    override fun setReminders(playerId: String, on: Boolean) = write("reminders") { db ->
        db.prepareStatement("UPDATE players SET reminders_off = ? WHERE id = ?").use {
            it.setBoolean(1, !on); it.setString(2, playerId)
            it.executeUpdate()
        }
    }

    // -- reminders ------------------------------------------------------------------

    /** Somebody a reminder can reach: a phone address, reminders on. */
    data class Reachable(val playerId: String, val name: String, val lastSeen: Long)

    fun reachable(): List<Reachable> = withConnection { db ->
        db.prepareStatement(
            "SELECT id, name, last_seen FROM players WHERE push_token IS NOT NULL AND (reminders_off IS NULL OR reminders_off = FALSE)",
        ).use {
            it.executeQuery().use { row ->
                buildList { while (row.next()) add(Reachable(row.getString(1), row.getString(2), row.getLong(3))) }
            }
        }
    }

    /** How many reminders this player has had in all; it picks the next line, so none repeats soon. */
    fun remindersSent(playerId: String): Int = withConnection { db ->
        db.prepareStatement("SELECT COUNT(*) FROM reminders WHERE player_id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { row -> if (row.next()) row.getInt(1) else 0 }
        }
    }

    fun reminded(playerId: String, day: String, slot: Int): Boolean = withConnection { db ->
        db.prepareStatement("SELECT 1 FROM reminders WHERE player_id = ? AND on_day = ? AND slot = ?").use {
            it.setString(1, playerId); it.setString(2, day); it.setInt(3, slot)
            it.executeQuery().use { row -> row.next() }
        }
    }

    fun noteReminder(playerId: String, day: String, slot: Int, line: Int) = withConnection { db ->
        db.prepareStatement("INSERT INTO reminders (player_id, on_day, slot, line, sent_at) VALUES (?, ?, ?, ?, ?)").use {
            it.setString(1, playerId); it.setString(2, day); it.setInt(3, slot); it.setInt(4, line); it.setLong(5, clock())
            it.executeUpdate()
        }
    }

    // -- the developer's numbers --------------------------------------------------------

    override suspend fun adminStats(): AdminStats? = withContext(Dispatchers.IO) {
        try {
            withConnection { db -> readAdmin(db) }
        } catch (e: Exception) {
            log.warn("could not read the numbers: {}", e.message)
            null
        }
    }

    private fun readAdmin(db: Connection): AdminStats {
        val now = clock()
        val today = dayOf(now)
        // Ninety days back, so the page can add up any day, week or month in that time.
        val since = now - (STAT_DAYS + 1L) * 24 * 3600 * 1000
        val month = now - 30L * 24 * 3600 * 1000
        fun count(sql: String, vararg args: Any): Int = db.prepareStatement(sql).use {
            args.forEachIndexed { i, a -> if (a is Long) it.setLong(i + 1, a) else it.setString(i + 1, a.toString()) }
            it.executeQuery().use { row -> if (row.next()) row.getInt(1) else 0 }
        }

        // Matches and games of the last two weeks, bucketed by Baghdad's day.
        class M(val id: String, val started: Long, val ended: Long?)
        val matches = db.prepareStatement("SELECT id, started_at, ended_at FROM matches WHERE started_at >= ?").use {
            it.setLong(1, since)
            it.executeQuery().use { row ->
                buildList { while (row.next()) add(M(row.getString(1), row.getLong(2), row.getLong(3).takeUnless { row.wasNull() })) }
            }
        }
        val lastGame = HashMap<String, Long>()
        val gamesByDay = HashMap<String, Int>()
        db.prepareStatement("SELECT match_id, ended_at FROM games WHERE ended_at >= ?").use {
            it.setLong(1, since)
            it.executeQuery().use { row ->
                while (row.next()) {
                    val at = row.getLong(2)
                    lastGame.merge(row.getString(1), at, ::maxOf)
                    gamesByDay.merge(dayOf(at), 1, Int::plus)
                }
            }
        }
        fun minutes(m: M): Int {
            val end = m.ended ?: lastGame[m.id] ?: m.started
            return ((end - m.started) / 60_000).toInt().coerceIn(0, 6 * 60)
        }
        val seatedByMatch = HashMap<String, MutableSet<String>>()
        if (matches.isNotEmpty()) {
            matches.map { it.id }.chunked(500).forEach { chunk ->
                val marks = chunk.joinToString(",") { "?" }
                db.prepareStatement("SELECT match_id, player_id FROM match_seats WHERE player_id IS NOT NULL AND match_id IN ($marks)").use {
                    chunk.forEachIndexed { i, id -> it.setString(i + 1, id) }
                    it.executeQuery().use { row -> while (row.next()) seatedByMatch.getOrPut(row.getString(1)) { HashSet() } += row.getString(2) }
                }
            }
        }
        val openedByDay = HashMap<String, Int>()
        db.prepareStatement("SELECT on_day, COUNT(*) FROM visits WHERE on_day >= ? GROUP BY on_day").use {
            it.setString(1, dayOf(since))
            it.executeQuery().use { row -> while (row.next()) openedByDay[row.getString(1)] = row.getInt(2) }
        }
        val newByDay = HashMap<String, Int>()
        db.prepareStatement("SELECT first_seen FROM players WHERE first_seen >= ?").use {
            it.setLong(1, since)
            it.executeQuery().use { row -> while (row.next()) newByDay.merge(dayOf(row.getLong(1)), 1, Int::plus) }
        }
        // Sittings at the bots on people's own phones, and the server's matches with a bot seated.
        class S(val player: String, val name: String, val started: Long, val minutes: Int, val result: String)
        val solos = db.prepareStatement("SELECT player_id, name, started_at, ended_at, COALESCE(result, '') FROM solo_runs WHERE started_at >= ?").use {
            it.setLong(1, since)
            it.executeQuery().use { row ->
                buildList { while (row.next()) add(S(row.getString(1), row.getString(2), row.getLong(3), ((row.getLong(4) - row.getLong(3)) / 60_000).toInt(), row.getString(5))) }
            }
        }
        val solosByDay = solos.groupBy { dayOf(it.started) }
        val botMatchIds = HashSet<String>()
        db.prepareStatement(
            "SELECT DISTINCT s.match_id FROM match_seats s JOIN matches m ON m.id = s.match_id WHERE s.is_bot = TRUE AND m.started_at >= ?",
        ).use {
            it.setLong(1, since)
            it.executeQuery().use { row -> while (row.next()) botMatchIds += row.getString(1) }
        }
        val days = (STAT_DAYS - 1 downTo 0).map { back ->
            val day = dayOf(now - back * 24L * 3600 * 1000)
            val ofDay = matches.filter { dayOf(it.started) == day }
            DayStat(
                day = day,
                opened = openedByDay[day] ?: 0,
                played = ofDay.flatMap { seatedByMatch[it.id].orEmpty() }.toSet().size,
                matches = ofDay.size,
                games = gamesByDay[day] ?: 0,
                minutes = ofDay.sumOf(::minutes),
                newPlayers = newByDay[day] ?: 0,
                soloRuns = solosByDay[day].orEmpty().size,
                soloPlayers = solosByDay[day].orEmpty().map { it.player }.toSet().size,
                soloMinutes = solosByDay[day].orEmpty().sumOf { it.minutes },
                soloWon = solosByDay[day].orEmpty().count { it.result == "won" },
                soloLost = solosByDay[day].orEmpty().count { it.result == "lost" },
                botMatches = ofDay.count { it.id in botMatchIds },
            )
        }
        // Today's matches by the hour they started, Baghdad time.
        val hours = IntArray(24)
        matches.filter { dayOf(it.started) == today }.forEach {
            hours[java.time.Instant.ofEpochMilli(it.started).atZone(ZONE).hour]++
        }
        val todays = days.last()
        val finished = matches.filter { it.ended != null }

        val versions = LinkedHashMap<Int, Int>()
        db.prepareStatement("SELECT app_version, COUNT(*) FROM players WHERE last_seen >= ? GROUP BY app_version ORDER BY app_version DESC").use {
            it.setLong(1, month)
            it.executeQuery().use { row -> while (row.next()) versions[row.getInt(1)] = row.getInt(2) }
        }
        val top = db.prepareStatement(
            """SELECT p.name, COUNT(*) FROM match_seats s
               JOIN matches m ON m.id = s.match_id JOIN players p ON p.id = s.player_id
               WHERE m.started_at >= ? GROUP BY p.id, p.name ORDER BY 2 DESC""",
        ).use {
            it.setLong(1, month)
            it.maxRows = 10
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1) to row.getInt(2)) } }
        }
        // When people play: the last 30 days' matches by weekday (Saturday first) and hour.
        val heat = IntArray(7 * 24)
        matches.filter { it.started >= month }.forEach {
            val at = java.time.Instant.ofEpochMilli(it.started).atZone(ZONE)
            val weekday = (at.dayOfWeek.value + 1) % 7 // Saturday 0 … Friday 6
            heat[weekday * 24 + at.hour]++
        }
        // Platforms, from the build numbers as booked (10000 iPhone, 20000 Windows, 30000 web).
        val platforms = LinkedHashMap<String, Int>()
        versions.forEach { (build, people) ->
            val name = when {
                build >= 30000 -> "web"
                build >= 20000 -> "windows"
                build >= 10000 -> "ios"
                else -> "android"
            }
            platforms.merge(name, people, Int::plus)
        }
        val devices = db.prepareStatement(
            "SELECT device, COUNT(*) FROM players WHERE last_seen >= ? AND device IS NOT NULL AND device <> '' GROUP BY device ORDER BY 2 DESC",
        ).use {
            it.setLong(1, month)
            it.maxRows = 12
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1) to row.getInt(2)) } }
        }
        val ends = LinkedHashMap<String, Int>()
        db.prepareStatement("SELECT end_kind, COUNT(*) FROM games WHERE ended_at >= ? GROUP BY end_kind").use {
            it.setLong(1, month)
            it.executeQuery().use { row -> while (row.next()) ends[row.getString(1)] = row.getInt(2) }
        }
        fun distinctSince(day: String) = count("SELECT COUNT(DISTINCT player_id) FROM visits WHERE on_day >= ?", day)
        val weekAgo = dayOf(now - 6L * 24 * 3600 * 1000)
        val monthAgo = dayOf(now - 29L * 24 * 3600 * 1000)
        // Coming back: of those new in the last 30 days (and old enough to have had the chance).
        val newcomers = db.prepareStatement("SELECT id, first_seen FROM players WHERE first_seen >= ? AND first_seen < ?").use {
            it.setLong(1, month); it.setLong(2, startOfDay(now))
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1) to dayOf(row.getLong(2))) } }
        }
        val visitsOf = HashMap<String, MutableSet<String>>()
        if (newcomers.isNotEmpty()) {
            db.prepareStatement("SELECT player_id, on_day FROM visits WHERE on_day >= ?").use {
                it.setString(1, dayOf(month))
                it.executeQuery().use { row -> while (row.next()) visitsOf.getOrPut(row.getString(1)) { HashSet() } += row.getString(2) }
            }
        }
        fun after(day: String, n: Long) = java.time.LocalDate.parse(day).plusDays(n).toString()
        val backNextDay = newcomers.count { (id, day) -> after(day, 1) in visitsOf[id].orEmpty() }
        val backInWeek = newcomers.count { (id, day) -> (1L..7L).any { after(day, it) in visitsOf[id].orEmpty() } }
        // Day 30: of those new 30 to 60 days ago, who came by again in their fifth week.
        val elders = db.prepareStatement("SELECT id, first_seen FROM players WHERE first_seen >= ? AND first_seen < ?").use {
            it.setLong(1, startOfDay(now - 60L * 24 * 3600 * 1000)); it.setLong(2, startOfDay(now - 30L * 24 * 3600 * 1000))
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1) to dayOf(row.getLong(2))) } }
        }
        val elderVisits = HashMap<String, MutableSet<String>>()
        if (elders.isNotEmpty()) {
            db.prepareStatement("SELECT player_id, on_day FROM visits WHERE on_day >= ?").use {
                it.setString(1, dayOf(now - 60L * 24 * 3600 * 1000))
                it.executeQuery().use { row -> while (row.next()) elderVisits.getOrPut(row.getString(1)) { HashSet() } += row.getString(2) }
            }
        }
        val backMonth = elders.count { (id, day) -> (28L..34L).any { after(day, it) in elderVisits[id].orEmpty() } }
        // The first steps of the newcomers: opened the app, played the bots, played people.
        val newIds = newcomers.map { it.first }.toSet()
        fun idsIn(sql: String): Set<String> = if (newIds.isEmpty()) emptySet() else db.prepareStatement(sql).use {
            it.setLong(1, month)
            it.executeQuery().use { row -> buildSet { while (row.next()) row.getString(1)?.let { id -> if (id in newIds) add(id) } } }
        }
        val playedBots = idsIn("SELECT DISTINCT player_id FROM solo_runs WHERE started_at >= ?")
        val playedPeople = idsIn("SELECT DISTINCT s.player_id FROM match_seats s JOIN matches m ON m.id = s.match_id WHERE m.started_at >= ?")
        val streakTop = db.prepareStatement(
            "SELECT name, streak FROM players WHERE streak IS NOT NULL AND streak > 1 AND streak_day >= ? ORDER BY streak DESC",
        ).use {
            it.setString(1, dayOf(now - 24L * 3600 * 1000))
            it.maxRows = 10
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1) to row.getInt(2)) } }
        }
        return AdminStats(
            heat = heat.toList(),
            platforms = platforms,
            devices = devices,
            ends = ends,
            dau = distinctSince(today),
            wau = distinctSince(weekAgo),
            mau = distinctSince(monthAgo),
            retentionDay1 = if (newcomers.isEmpty()) 0 else backNextDay * 100 / newcomers.size,
            retentionWeek = if (newcomers.isEmpty()) 0 else backInWeek * 100 / newcomers.size,
            retentionMonth = if (elders.isEmpty()) 0 else backMonth * 100 / elders.size,
            funnel = listOf(newcomers.size, (playedBots + playedPeople).size, playedPeople.size),
            accounts = count("SELECT COUNT(*) FROM accounts"),
            cups = count("SELECT COALESCE(SUM(cups), 0) FROM players"),
            streaks = streakTop,
            totalPlayers = count("SELECT COUNT(*) FROM players"),
            newToday = count("SELECT COUNT(*) FROM players WHERE first_seen >= ?", startOfDay(now)),
            openedToday = todays.opened,
            playedToday = todays.played,
            matchesToday = todays.matches,
            finishedToday = finished.count { dayOf(it.ended!!) == today },
            gamesToday = todays.games,
            minutesToday = todays.minutes,
            totalMatches = count("SELECT COUNT(*) FROM matches"),
            totalGames = count("SELECT COUNT(*) FROM games"),
            averageMatchMinutes = if (finished.isEmpty()) 0 else finished.sumOf(::minutes) / finished.size,
            days = days,
            versions = versions,
            topPlayers = top,
            reachable = count("SELECT COUNT(*) FROM players WHERE push_token IS NOT NULL AND (reminders_off IS NULL OR reminders_off = FALSE)"),
            remindersToday = count("SELECT COUNT(*) FROM reminders WHERE on_day = ?", today),
            tournaments = count("SELECT COUNT(*) FROM tournaments"),
            hours = hours.toList(),
            totalSoloRuns = count("SELECT COUNT(*) FROM solo_runs"),
            totalSoloMinutes = count("SELECT COALESCE(SUM((ended_at - started_at) / 60000), 0) FROM solo_runs"),
            topSolo = solos.filter { it.started >= month }.groupBy { it.player }
                .map { (_, runs) -> runs.maxBy { it.started }.name to runs.sumOf { it.minutes } }
                .sortedByDescending { it.second }.take(10),
            engagement = engagement(db, month, matches.filter { it.started >= month }.map { minutes(it) to (seatedByMatch[it.id] ?: emptySet<String>()) },
                solos.filter { it.started >= month }.map { it.player to it.minutes }),
        )
    }

    /**
     * The page's last 30 days of play time, notifications, ratings, invites and ads.
     * [online]: each match's minutes and the people at it; [solo]: each sitting at the bots.
     */
    private fun engagement(db: Connection, month: Long, online: List<Pair<Int, Set<String>>>, solo: List<Pair<String, Int>>): Engagement {
        // campaign → kind → (people, times), from the events of the last 30 days.
        val events = HashMap<String, HashMap<String, Pair<Int, Int>>>()
        db.prepareStatement(
            """SELECT campaign, kind, COUNT(DISTINCT CASE WHEN kind = 'install' THEN player_id ELSE visitor END), COUNT(*)
               FROM ad_events WHERE at_ms >= ? GROUP BY campaign, kind""",
        ).use {
            it.setLong(1, month)
            it.executeQuery().use { r -> while (r.next()) events.getOrPut(r.getString(1)) { HashMap() }[r.getString(2)] = r.getInt(3) to r.getInt(4) }
        }
        val leads = HashMap<String, Int>()
        db.prepareStatement(
            """SELECT e.campaign, COUNT(DISTINCT e.player_id) FROM ad_events e
               WHERE e.kind = 'install' AND e.at_ms >= ? AND EXISTS (SELECT 1 FROM match_seats s WHERE s.player_id = e.player_id)
               GROUP BY e.campaign""",
        ).use {
            it.setLong(1, month)
            it.executeQuery().use { r -> while (r.next()) leads[r.getString(1)] = r.getInt(2) }
        }
        fun times(campaign: String, kind: String) = events[campaign]?.get(kind)?.second ?: 0
        fun people(campaign: String, kind: String) = events[campaign]?.get(kind)?.first ?: 0
        // The links of ads Ali made: everything that is not a notification, the rating, an invite or the in-game ad.
        val ads = events.keys.filter { c -> !c.startsWith("p-") && !c.startsWith("i-") && c != "review" && c != "invite" && c != "invite-ad" && c != IN_GAME_AD }
        val pushes = events.keys.filter { it.startsWith("p-") }.map { c ->
            PushStat(c.removePrefix("p-"), sent = times(c, "sent"), failed = times(c, "failed"), opened = times(c, "opened"))
        }.sortedByDescending { it.sent + it.opened }
        val seatMinutes = online.sumOf { (m, people) -> m * people.size }
        val soloMinutes = solo.sumOf { it.second }
        val everyone = HashSet<String>().apply { online.forEach { addAll(it.second) }; solo.forEach { add(it.first) } }
        fun count(sql: String): Int = db.prepareStatement(sql).use {
            it.setLong(1, month)
            it.executeQuery().use { r -> if (r.next()) r.getInt(1) else 0 }
        }
        return Engagement(
            onlineMinutes = seatMinutes,
            soloMinutes = soloMinutes,
            players = everyone.size,
            minutesPerPlayer = if (everyone.isEmpty()) 0 else (seatMinutes + soloMinutes) / everyone.size,
            pushes = pushes,
            ratingAsked = times("review", "asked"),
            ratingPeople = people("review", "asked"),
            invitesShared = times("invite", "shared"),
            inviteClicks = events.filterKeys { it.startsWith("i-") }.values.sumOf { it["click"]?.second ?: 0 } + times("invite-ad", "click"),
            invitesJoined = count("SELECT COUNT(*) FROM invites WHERE at_ms >= ?"),
            invitesRewarded = count("SELECT COUNT(*) FROM invites WHERE rewarded = TRUE AND at_ms >= ?"),
            adClicks = ads.sumOf { people(it, "click") },
            adDownloads = ads.sumOf { people(it, "download") },
            adInstalls = ads.sumOf { people(it, "install") },
            adLeads = ads.sumOf { leads[it] ?: 0 },
            inGameSeen = times(IN_GAME_AD, "seen"),
            inGameFull = times(IN_GAME_AD, "full"),
            inGameClicks = times(IN_GAME_AD, "click"),
        )
    }

    // -- the developer's page: problems and suggestions, players, settings --------------

    override fun saveFeedback(item: FeedbackItem, image: ByteArray?) = write("feedback") { db ->
        db.prepareStatement(
            "INSERT INTO feedback (id, player_id, name, kind, body, app_version, room_code, at_ms, done, image, device, about, about_name) VALUES (?, ?, ?, ?, ?, ?, ?, ?, FALSE, ?, ?, ?, ?)",
        ).use {
            it.setString(10, item.device)
            it.setString(11, item.about.take(64)); it.setString(12, item.aboutName.take(48))
            if (image == null) it.setNull(9, Types.VARCHAR) else it.setString(9, java.util.Base64.getEncoder().encodeToString(image))
            it.setString(1, item.id); it.setString(2, item.playerId); it.setString(3, item.name.take(48))
            it.setString(4, item.kind); it.setString(5, item.text); it.setInt(6, item.appVersion)
            if (item.roomCode == null) it.setNull(7, Types.VARCHAR) else it.setString(7, item.roomCode)
            it.setLong(8, item.atEpochMs)
            it.executeUpdate()
        }
    }

    override suspend fun feedback(limit: Int): List<FeedbackItem> = read(emptyList()) { db ->
        db.prepareStatement(
            "SELECT id, player_id, name, kind, body, app_version, room_code, at_ms, done, CASE WHEN image IS NULL THEN 0 ELSE 1 END, COALESCE(device, ''), COALESCE(about, ''), COALESCE(about_name, '') FROM feedback ORDER BY at_ms DESC",
        ).use {
            it.maxRows = limit
            it.executeQuery().use { row ->
                buildList {
                    while (row.next()) add(
                        FeedbackItem(
                            id = row.getString(1), playerId = row.getString(2), name = row.getString(3),
                            kind = row.getString(4), text = row.getString(5), appVersion = row.getInt(6),
                            roomCode = row.getString(7), atEpochMs = row.getLong(8), done = row.getBoolean(9),
                            hasImage = row.getInt(10) == 1,
                            device = row.getString(11),
                            about = row.getString(12), aboutName = row.getString(13),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun feedbackImage(id: String): ByteArray? = read(null) { db ->
        db.prepareStatement("SELECT image FROM feedback WHERE id = ?").use {
            it.setString(1, id)
            it.executeQuery().use { row ->
                if (row.next()) row.getString(1)?.let { text -> java.util.Base64.getDecoder().decode(text) } else null
            }
        }
    }

    override fun setFeedbackDone(id: String, done: Boolean) = write("feedback done") { db ->
        db.prepareStatement("UPDATE feedback SET done = ? WHERE id = ?").use {
            it.setBoolean(1, done); it.setString(2, id)
            it.executeUpdate()
        }
    }

    override suspend fun deletePlayer(playerId: String): Boolean = queued(false) { db ->
        db.autoCommit = false
        try {
            fun run(sql: String) = db.prepareStatement(sql).use { it.setString(1, playerId); it.executeUpdate() }
            run("DELETE FROM accounts WHERE player_id = ?")
            run("DELETE FROM signins WHERE player_id = ?")
            run("DELETE FROM visits WHERE player_id = ?")
            run("DELETE FROM reminders WHERE player_id = ?")
            run("DELETE FROM devices WHERE player_id = ?")
            run("DELETE FROM solo_runs WHERE player_id = ?")
            run("DELETE FROM tallies WHERE player_id = ?")
            run("DELETE FROM likes WHERE liker = ?")
            run("DELETE FROM likes WHERE target = ?")
            run("UPDATE gifts SET giver = '' WHERE giver = ?")
            run("DELETE FROM gifts WHERE target = ?")
            run("DELETE FROM feedback WHERE player_id = ?")
            // Others' reports about them stay for the developer, without the name.
            run("UPDATE feedback SET about = '', about_name = '' WHERE about = ?")
            run("UPDATE ad_events SET player_id = '' WHERE player_id = ?")
            // Matches others played stay whole; the seat no longer says who sat in it.
            run("UPDATE match_seats SET player_id = NULL, name = 'لاعب محذوف' WHERE player_id = ?")
            run("DELETE FROM wallets WHERE player_id = ?")
            run("DELETE FROM invites WHERE invitee = ?")
            run("UPDATE invites SET inviter = '' WHERE inviter = ?")
            run("UPDATE purchases SET player_id = '' WHERE player_id = ?")
            run("DELETE FROM names WHERE player_id = ?")
            run("DELETE FROM players WHERE id = ?")
            db.prepareStatement("DELETE FROM blobs WHERE k = ?").use { it.setString(1, "p:$playerId".take(80)); it.executeUpdate() }
            db.prepareStatement("DELETE FROM blobs WHERE k = ?").use { it.setString(1, com.teera.room.Photos.key(playerId).take(80)); it.executeUpdate() }
            db.prepareStatement("DELETE FROM blobs WHERE k = ?").use { it.setString(1, com.teera.room.ProfileDesk.frameKey(playerId).take(80)); it.executeUpdate() }
            db.commit()
            true
        } catch (e: Exception) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = true
        }
    }

    override fun deleteFeedback(id: String) = write("feedback delete") { db ->
        db.prepareStatement("DELETE FROM feedback WHERE id = ?").use {
            it.setString(1, id)
            it.executeUpdate()
        }
    }

    // In the writes' queue, after the playerSeen of the same hello: somebody new has a row
    // by then, so their first day counts (and the day's page shows) at once.
    override suspend fun dailyVisit(playerId: String, freezes: Int): com.teera.core.ServerMessage.Daily? = queued(null) { db ->
        val today = dayOf(clock())
        val yesterday = java.time.LocalDate.parse(today).minusDays(1).toString()
        val row = db.prepareStatement("SELECT COALESCE(streak, 0), COALESCE(best_streak, 0), COALESCE(cups, 0), streak_day FROM players WHERE id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { r -> if (r.next()) listOf(r.getInt(1), r.getInt(2), r.getInt(3)) to r.getString(4) else null }
        } ?: return@queued null
        val (numbers, lastDay) = row
        if (lastDay == today) return@queued null
        // Days missed since the last visit, each kept by a freeze if there are enough of them.
        val missed = lastDay?.let { runCatching { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(it), java.time.LocalDate.parse(today)).toInt() - 1 }.getOrNull() } ?: -1
        val froze = if (missed in 1..freezes && numbers[0] > 0) missed else 0
        val streak = if (lastDay == yesterday || froze > 0) numbers[0] + 1 else 1
        // A cup for every full week running.
        val newCup = streak % DAYS_FOR_A_CUP == 0
        val cups = numbers[2] + if (newCup) 1 else 0
        db.prepareStatement("UPDATE players SET streak = ?, best_streak = ?, cups = ?, streak_day = ? WHERE id = ?").use {
            it.setInt(1, streak); it.setInt(2, maxOf(streak, numbers[1])); it.setInt(3, cups); it.setString(4, today); it.setString(5, playerId)
            it.executeUpdate()
        }
        com.teera.core.ServerMessage.Daily(streak, cups, newCup, best = maxOf(streak, numbers[1]), froze = froze)
    }

    override suspend fun dailyNow(playerId: String): com.teera.core.ServerMessage.Daily? = read(null) { db ->
        val yesterday = java.time.LocalDate.parse(dayOf(clock())).minusDays(1).toString()
        db.prepareStatement("SELECT COALESCE(streak, 0), COALESCE(best_streak, 0), COALESCE(cups, 0), streak_day FROM players WHERE id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { r ->
                if (!r.next()) return@read com.teera.core.ServerMessage.Daily(0, 0)
                // A run is still going if the last day counted was today or yesterday.
                val going = (r.getString(4) ?: "") >= yesterday
                com.teera.core.ServerMessage.Daily(if (going) r.getInt(1) else 0, r.getInt(3), best = r.getInt(2))
            }
        }
    }

    override suspend fun topStreaks(limit: Int): List<com.teera.core.StreakRow> = read(emptyList()) { db ->
        val yesterday = java.time.LocalDate.parse(dayOf(clock())).minusDays(1).toString()
        db.prepareStatement(
            """SELECT id, COALESCE(name, ''), COALESCE(avatar, ''), streak FROM players
               WHERE streak > 0 AND streak_day >= ? ORDER BY streak DESC, best_streak DESC, id LIMIT ?""",
        ).use {
            it.setString(1, yesterday)
            it.setInt(2, limit)
            it.executeQuery().use { r ->
                buildList { while (r.next()) add(com.teera.core.StreakRow(r.getString(1), r.getString(2), r.getString(3), r.getInt(4))) }
            }
        }
    }

    override suspend fun saveAccount(email: String, playerId: String, secret: String): Boolean = read(false) { db ->
        val owner = db.prepareStatement("SELECT player_id FROM accounts WHERE email = ?").use {
            it.setString(1, email)
            it.executeQuery().use { r -> if (r.next()) r.getString(1) else null }
        }
        when (owner) {
            null -> {
                // One email per player: a new one replaces the old.
                db.prepareStatement("DELETE FROM accounts WHERE player_id = ?").use { it.setString(1, playerId); it.executeUpdate() }
                db.prepareStatement("INSERT INTO accounts (email, player_id, secret, created_at) VALUES (?, ?, ?, ?)").use {
                    it.setString(1, email); it.setString(2, playerId); it.setString(3, secret); it.setLong(4, clock())
                    it.executeUpdate()
                }
                true
            }
            playerId -> {
                db.prepareStatement("UPDATE accounts SET secret = ? WHERE email = ?").use { it.setString(1, secret); it.setString(2, email); it.executeUpdate() }
                true
            }
            else -> false
        }
    }

    override fun saveProfile(email: String, profile: String) = write("profile") { db ->
        db.prepareStatement("UPDATE accounts SET profile = ? WHERE email = ?").use {
            it.setString(1, profile.take(200)); it.setString(2, email); it.executeUpdate()
        }
    }

    override fun signedIn(row: SignInRow) = write("sign-in") { db ->
        db.prepareStatement(
            "INSERT INTO signins (at_ms, player_id, name, method, account, ok, platform, device, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        ).use {
            it.setLong(1, row.at); it.setString(2, row.playerId.take(64)); it.setString(3, row.name.take(48))
            it.setString(4, row.method.take(12)); it.setString(5, row.account.take(120)); it.setBoolean(6, row.ok)
            it.setString(7, row.platform.take(12)); it.setString(8, row.device.take(80)); it.setString(9, row.note.take(120))
            it.executeUpdate()
        }
    }

    override suspend fun signIns(limit: Int): List<SignInRow> = read(emptyList()) { db ->
        db.prepareStatement(
            "SELECT at_ms, player_id, name, method, account, ok, platform, device, note FROM signins ORDER BY at_ms DESC",
        ).use {
            it.maxRows = limit
            it.executeQuery().use { r ->
                buildList {
                    while (r.next()) add(
                        SignInRow(
                            at = r.getLong(1), playerId = r.getString(2), name = r.getString(3), method = r.getString(4),
                            account = r.getString(5), ok = r.getBoolean(6), platform = r.getString(7),
                            device = r.getString(8), note = r.getString(9),
                        ),
                    )
                }
            }
        }
    }

    override fun soloPlayed(run: SoloRun) = write("solo") { db ->
        // A phone sends its games again until it hears they are kept: keep each once.
        val known = db.prepareStatement("SELECT 1 FROM solo_runs WHERE player_id = ? AND started_at = ?").use {
            it.setString(1, run.playerId); it.setLong(2, run.startedAt)
            it.executeQuery().use { row -> row.next() }
        }
        if (known) return@write
        db.prepareStatement(
            """INSERT INTO solo_runs (player_id, name, app_version, device, started_at, ended_at,
                 games, result, my_score, their_score, difficulty, target, sent_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
        ).use {
            it.setString(1, run.playerId); it.setString(2, run.name.take(48)); it.setInt(3, run.appVersion)
            it.setString(4, run.device.take(80)); it.setLong(5, run.startedAt); it.setLong(6, run.endedAt)
            it.setInt(7, run.games); it.setString(8, run.result.take(8)); it.setInt(9, run.myScore); it.setInt(10, run.theirScore)
            it.setString(11, run.difficulty.take(8)); it.setInt(12, run.target); it.setLong(13, run.sentAt)
            it.executeUpdate()
        }
    }

    override suspend fun soloRuns(limit: Int): List<SoloRun> = read(emptyList()) { db ->
        db.prepareStatement(
            """SELECT player_id, name, app_version, device, started_at, ended_at, COALESCE(games, 0), COALESCE(result, ''),
                      COALESCE(my_score, 0), COALESCE(their_score, 0), COALESCE(difficulty, ''), COALESCE(target, 0), COALESCE(sent_at, 0)
               FROM solo_runs ORDER BY started_at DESC""",
        ).use {
            it.maxRows = limit
            it.executeQuery().use { r ->
                buildList {
                    while (r.next()) add(
                        SoloRun(
                            r.getString(1), r.getString(2), r.getInt(3), r.getString(4), r.getLong(5), r.getLong(6),
                            games = r.getInt(7), result = r.getString(8), myScore = r.getInt(9), theirScore = r.getInt(10),
                            difficulty = r.getString(11), target = r.getInt(12), sentAt = r.getLong(13),
                        ),
                    )
                }
            }
        }
    }

    // -- one name, one player (Names.kt) ---------------------------------------------

    override val keepsNames: Boolean get() = true

    override suspend fun heldName(playerId: String): com.teera.room.HeldName? = read(null) { db ->
        db.prepareStatement("SELECT name, was, renamed_ms FROM names WHERE player_id = ?").use {
            it.setString(1, playerId.take(64))
            it.executeQuery().use { r -> if (r.next()) com.teera.room.HeldName(r.getString(1), r.getString(2), r.getLong(3)) else null }
        }
    }

    override suspend fun freeNames(keys: List<String>): Set<String> = read(emptySet()) { db ->
        val wanted = keys.map { it.take(64) }.filter { it.isNotEmpty() }.distinct()
        if (wanted.isEmpty()) return@read emptySet()
        val marks = wanted.joinToString(",") { "?" }
        val held = db.prepareStatement("SELECT k FROM names WHERE k IN ($marks)").use {
            wanted.forEachIndexed { i, k -> it.setString(i + 1, k) }
            it.executeQuery().use { r -> buildSet { while (r.next()) add(r.getString(1)) } }
        }
        wanted.toSet() - held
    }

    override suspend fun holdName(playerId: String, name: String, was: String?, renamedAt: Long?): Boolean = queued(false) { db ->
        val id = playerId.take(64)
        val key = com.teera.core.Names.key(name).take(64)
        if (key.isEmpty()) return@queued false
        val holder = db.prepareStatement("SELECT player_id FROM names WHERE k = ?").use {
            it.setString(1, key)
            it.executeQuery().use { r -> if (r.next()) r.getString(1) else null }
        }
        if (holder != null && holder != id) return@queued false
        val renamed = renamedAt ?: db.prepareStatement("SELECT MAX(renamed_ms) FROM names WHERE player_id = ?").use {
            it.setString(1, id)
            it.executeQuery().use { r -> if (r.next()) r.getLong(1) else 0L }
        }
        db.autoCommit = false
        try {
            db.prepareStatement("DELETE FROM names WHERE player_id = ? AND k <> ?").use { it.setString(1, id); it.setString(2, key); it.executeUpdate() }
            if (holder == null) {
                db.prepareStatement("INSERT INTO names (k, player_id, name, was, at_ms, renamed_ms) VALUES (?, ?, ?, ?, ?, ?)").use {
                    it.setString(1, key); it.setString(2, id); it.setString(3, name.take(48))
                    if (was == null) it.setNull(4, Types.VARCHAR) else it.setString(4, was.take(48))
                    it.setLong(5, clock()); it.setLong(6, renamed); it.executeUpdate()
                }
            } else {
                db.prepareStatement("UPDATE names SET name = ?, was = ?, renamed_ms = ? WHERE k = ?").use {
                    it.setString(1, name.take(48))
                    if (was == null) it.setNull(2, Types.VARCHAR) else it.setString(2, was.take(48))
                    it.setLong(3, renamed); it.setString(4, key); it.executeUpdate()
                }
            }
            db.prepareStatement("UPDATE players SET name = ? WHERE id = ?").use { it.setString(1, name.take(48)); it.setString(2, id); it.executeUpdate() }
            db.commit()
            true
        } catch (e: Exception) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = true
        }
    }

    override suspend fun namedPlayers(): List<com.teera.room.NamedPlayer> = read(emptyList()) { db ->
        db.prepareStatement(
            """SELECT p.id, p.name, p.first_seen, p.last_seen,
                      (SELECT COUNT(*) FROM match_seats s WHERE s.player_id = p.id),
                      COALESCE((SELECT a.email FROM accounts a WHERE a.player_id = p.id), '')
               FROM players p""",
        ).use {
            it.executeQuery().use { r ->
                buildList {
                    while (r.next()) add(
                        com.teera.room.NamedPlayer(r.getString(1), r.getString(2), r.getLong(3), r.getLong(4), r.getInt(5), r.getString(6)),
                    )
                }
            }
        }
    }

    override suspend fun account(email: String): StoredAccount? = read(null) { db ->
        db.prepareStatement(
            "SELECT a.player_id, a.secret, COALESCE(p.name, ''), COALESCE(p.avatar, '') FROM accounts a LEFT JOIN players p ON p.id = a.player_id WHERE a.email = ?",
        ).use {
            it.setString(1, email)
            it.executeQuery().use { r -> if (r.next()) StoredAccount(r.getString(1), r.getString(2), r.getString(3), r.getString(4)) else null }
        }
    }

    override suspend fun cupsOf(playerIds: Collection<String>): Map<String, Int> = read(emptyMap()) { db ->
        if (playerIds.isEmpty()) return@read emptyMap()
        val marks = playerIds.joinToString(",") { "?" }
        db.prepareStatement("SELECT id, cups FROM players WHERE cups > 0 AND id IN ($marks)").use {
            playerIds.forEachIndexed { i, id -> it.setString(i + 1, id) }
            it.executeQuery().use { r -> buildMap { while (r.next()) put(r.getString(1), r.getInt(2)) } }
        }
    }

    override suspend fun players(query: String, limit: Int): List<PlayerRow> = read(emptyList()) { db ->
        val all = db.prepareStatement(
            """SELECT p.id, p.name, p.first_seen, p.last_seen, COALESCE(p.app_version, 0),
                      CASE WHEN p.push_token IS NULL THEN 0 ELSE 1 END,
                      CASE WHEN p.banned = TRUE THEN 1 ELSE 0 END, COALESCE(p.ban_reason, ''),
                      (SELECT COUNT(*) FROM match_seats s WHERE s.player_id = p.id),
                      COALESCE(p.device, ''), COALESCE(p.cups, 0), COALESCE(p.streak, 0),
                      COALESCE((SELECT a.email FROM accounts a WHERE a.player_id = p.id), ''),
                      COALESCE((SELECT a.profile FROM accounts a WHERE a.player_id = p.id), ''),
                      (SELECT COUNT(*) FROM solo_runs r WHERE r.player_id = p.id),
                      (SELECT COALESCE(SUM((r.ended_at - r.started_at) / 60000), 0) FROM solo_runs r WHERE r.player_id = p.id)
               FROM players p ORDER BY p.last_seen DESC""",
        ).use {
            it.maxRows = 5_000
            it.executeQuery().use { row ->
                buildList {
                    while (row.next()) add(
                        PlayerRow(
                            id = row.getString(1), code = com.teera.core.shortCodeOf(row.getString(1)), name = row.getString(2),
                            firstSeen = row.getLong(3), lastSeen = row.getLong(4), appVersion = row.getInt(5),
                            reachable = row.getInt(6) == 1, banned = row.getInt(7) == 1, banReason = row.getString(8),
                            matches = row.getInt(9),
                            device = row.getString(10),
                            cups = row.getInt(11),
                            streak = row.getInt(12),
                            email = row.getString(13),
                            profile = row.getString(14),
                            soloRuns = row.getInt(15),
                            soloMinutes = row.getInt(16),
                        ),
                    )
                }
            }
        }
        val q = query.trim()
        (if (q.isEmpty()) all else all.filter { it.name.contains(q, ignoreCase = true) || it.code.equals(q, ignoreCase = true) })
            .take(limit)
    }

    override fun setBanned(playerId: String, banned: Boolean, reason: String) = write("ban") { db ->
        val updated = db.prepareStatement("UPDATE players SET banned = ?, ban_reason = ? WHERE id = ?").use {
            it.setBoolean(1, banned); it.setString(2, reason.take(200)); it.setString(3, playerId)
            it.executeUpdate()
        }
        if (updated == 0 && banned) {
            // Barred before the books ever saw them: keep a row so the bar survives a restart.
            val now = clock()
            db.prepareStatement("INSERT INTO players (id, name, avatar, first_seen, last_seen, banned, ban_reason) VALUES (?, '', '', ?, ?, TRUE, ?)").use {
                it.setString(1, playerId); it.setLong(2, now); it.setLong(3, now); it.setString(4, reason.take(200))
                it.executeUpdate()
            }
        }
    }

    override suspend fun bannedPlayers(): Map<String, String> = read(emptyMap()) { db ->
        db.prepareStatement("SELECT id, COALESCE(ban_reason, '') FROM players WHERE banned = TRUE").use {
            it.executeQuery().use { row -> buildMap { while (row.next()) put(row.getString(1), row.getString(2)) } }
        }
    }

    override suspend fun loadSettings(): Map<String, String> = read(emptyMap()) { db ->
        db.prepareStatement("SELECT setting, content FROM settings").use {
            it.executeQuery().use { row -> buildMap { while (row.next()) put(row.getString(1), row.getString(2)) } }
        }
    }

    override suspend fun loadBlob(key: String): String? = read(null) { db ->
        db.prepareStatement("SELECT content FROM blobs WHERE k = ?").use {
            it.setString(1, key.take(80))
            it.executeQuery().use { row -> if (row.next()) row.getString(1) else null }
        }
    }

    override suspend fun like(liker: String, target: String, day: String): Boolean = queued(false) { db ->
        if (liker == target) return@queued false
        val seen = db.prepareStatement("SELECT 1 FROM likes WHERE on_day = ? AND liker = ? AND target = ?").use {
            it.setString(1, day); it.setString(2, liker.take(64)); it.setString(3, target.take(64))
            it.executeQuery().use { r -> r.next() }
        }
        if (seen) return@queued false
        db.prepareStatement("INSERT INTO likes (on_day, liker, target, at_ms) VALUES (?, ?, ?, ?)").use {
            it.setString(1, day); it.setString(2, liker.take(64)); it.setString(3, target.take(64)); it.setLong(4, clock())
            it.executeUpdate()
        }
        true
    }

    override suspend fun likesOf(target: String, asker: String, day: String): Pair<Int, Boolean> = read(0 to false) { db ->
        val all = db.prepareStatement("SELECT COUNT(*) FROM likes WHERE target = ?").use {
            it.setString(1, target); it.executeQuery().use { r -> if (r.next()) r.getInt(1) else 0 }
        }
        val today = asker.isNotEmpty() && db.prepareStatement("SELECT 1 FROM likes WHERE on_day = ? AND liker = ? AND target = ?").use {
            it.setString(1, day); it.setString(2, asker); it.setString(3, target)
            it.executeQuery().use { r -> r.next() }
        }
        all to today
    }

    override suspend fun giveDinars(from: String, to: String, dinars: Int, day: String, perDay: Int): String? = queued("dinars") { db ->
        if (from == to || dinars <= 0) return@queued "dinars"
        val given = db.prepareStatement("SELECT COALESCE(SUM(dinars), 0) FROM gifts WHERE on_day = ? AND giver = ?").use {
            it.setString(1, day); it.setString(2, from); it.executeQuery().use { r -> if (r.next()) r.getLong(1) else 0L }
        }
        if (given + dinars > perDay) return@queued "limit"
        val (have, opened) = walletIn(db, from)
        if (have < dinars) return@queued "dinars"
        db.autoCommit = false
        try {
            keepWallet(db, from, have - dinars to opened)
            val (theirs, theirOpened) = walletIn(db, to)
            keepWallet(db, to, (theirs.toLong() + dinars).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() to theirOpened)
            db.prepareStatement("INSERT INTO gifts (on_day, giver, target, dinars, at_ms) VALUES (?, ?, ?, ?, ?)").use {
                it.setString(1, day); it.setString(2, from.take(64)); it.setString(3, to.take(64)); it.setInt(4, dinars); it.setLong(5, clock())
                it.executeUpdate()
            }
            db.commit()
            null
        } catch (e: Exception) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = true
        }
    }

    override suspend fun giftsTo(target: String): Int = read(0) { db ->
        db.prepareStatement("SELECT COALESCE(SUM(dinars), 0) FROM gifts WHERE target = ?").use {
            it.setString(1, target); it.executeQuery().use { r -> if (r.next()) r.getLong(1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else 0 }
        }
    }

    override suspend fun trainingWins(playerId: String): Map<String, Int> = read(emptyMap()) { db ->
        db.prepareStatement("SELECT COALESCE(difficulty, ''), COUNT(*) FROM solo_runs WHERE player_id = ? AND result = 'won' GROUP BY difficulty").use {
            it.setString(1, playerId)
            it.executeQuery().use { r ->
                buildMap { while (r.next()) put(r.getString(1).uppercase(), r.getInt(2)) }
            }
        }
    }

    override fun track(name: String, dim: String, playerId: String, amount: Long) = write("tally") { db ->
        val day = com.teera.room.GameClock.day(clock())
        val key = listOf(day, name.take(24), dim.take(40), playerId.take(64))
        val updated = db.prepareStatement("UPDATE tallies SET times = times + ? WHERE on_day = ? AND what = ? AND dim = ? AND player_id = ?").use {
            it.setLong(1, amount); key.forEachIndexed { i, v -> it.setString(i + 2, v) }
            it.executeUpdate()
        }
        if (updated == 0) {
            db.prepareStatement("INSERT INTO tallies (on_day, what, dim, player_id, times) VALUES (?, ?, ?, ?, ?)").use {
                key.forEachIndexed { i, v -> it.setString(i + 1, v) }; it.setLong(5, amount)
                it.executeUpdate()
            }
        }
    }

    override suspend fun tallies(days: Int): List<com.teera.room.Tally> = read(emptyList()) { db ->
        val from = com.teera.room.GameClock.day(clock() - days.coerceIn(1, 400) * 24L * 3600_000L)
        db.prepareStatement(
            "SELECT on_day, what, dim, COUNT(*), SUM(times) FROM tallies WHERE on_day > ? GROUP BY on_day, what, dim ORDER BY on_day",
        ).use {
            it.setString(1, from)
            it.executeQuery().use { r ->
                buildList { while (r.next()) add(com.teera.room.Tally(r.getString(1), r.getString(2), r.getString(3), r.getInt(4), r.getLong(5))) }
            }
        }
    }

    override fun saveBlob(key: String, value: String) = write("blob") { db ->
        val updated = db.prepareStatement("UPDATE blobs SET content = ? WHERE k = ?").use {
            it.setString(1, value); it.setString(2, key.take(80))
            it.executeUpdate()
        }
        if (updated == 0) {
            db.prepareStatement("INSERT INTO blobs (k, content) VALUES (?, ?)").use {
                it.setString(1, key.take(80)); it.setString(2, value)
                it.executeUpdate()
            }
        }
    }

    override fun saveSetting(key: String, value: String) = write("setting") { db ->
        val updated = db.prepareStatement("UPDATE settings SET content = ? WHERE setting = ?").use {
            it.setString(1, value); it.setString(2, key)
            it.executeUpdate()
        }
        if (updated == 0) {
            db.prepareStatement("INSERT INTO settings (setting, content) VALUES (?, ?)").use {
                it.setString(1, key); it.setString(2, value)
                it.executeUpdate()
            }
        }
    }

    override suspend fun accountLinks(): List<Pair<String, String>> = read(emptyList()) { db ->
        db.prepareStatement(
            """SELECT player_id, email FROM accounts
               UNION SELECT player_id, account FROM signins WHERE ok = TRUE AND account <> '' AND player_id <> ''""",
        ).use {
            it.executeQuery().use { r -> buildList { while (r.next()) add(r.getString(1) to r.getString(2)) } }
        }
    }

    override suspend fun devicesSeen(): List<DeviceSeen> = read(emptyList()) { db ->
        db.prepareStatement("SELECT player_id, device, app_version, first_seen, last_seen FROM devices ORDER BY last_seen DESC").use {
            it.maxRows = 20_000
            it.executeQuery().use { r ->
                buildList { while (r.next()) add(DeviceSeen(r.getString(1), r.getString(2), r.getInt(3), r.getLong(4), r.getLong(5))) }
            }
        }
    }

    override suspend fun pushable(): List<String> = read(emptyList()) { db ->
        db.prepareStatement("SELECT id FROM players WHERE push_token IS NOT NULL").use {
            it.executeQuery().use { row -> buildList { while (row.next()) add(row.getString(1)) } }
        }
    }

    override fun adEvent(kind: String, campaign: String, visitor: String, device: String, playerId: String) = write("ad $kind") { db ->
        db.prepareStatement("INSERT INTO ad_events (at_ms, campaign, kind, visitor, device, player_id) VALUES (?, ?, ?, ?, ?, ?)").use {
            it.setLong(1, clock()); it.setString(2, campaign.take(12)); it.setString(3, kind.take(12))
            it.setString(4, visitor.take(32)); it.setString(5, device.take(12)); it.setString(6, playerId.take(64))
            it.executeUpdate()
        }
    }

    override fun adFollow(kind: String, visitor: String, platform: String, playerId: String) = write("ad $kind") { db ->
        val now = clock()
        if (kind == "install") {
            // Only a player id seen for the first time just now is a new install, and only once.
            val firstSeen = db.prepareStatement("SELECT first_seen FROM players WHERE id = ?").use {
                it.setString(1, playerId)
                it.executeQuery().use { r -> if (r.next()) r.getLong(1) else null }
            } ?: return@write
            if (now - firstSeen > Ads.NEW_PLAYER_MS) return@write
            val counted = db.prepareStatement("SELECT 1 FROM ad_events WHERE kind = 'install' AND player_id = ?").use {
                it.setString(1, playerId)
                it.executeQuery().use { r -> r.next() }
            }
            if (counted) return@write
        }
        // The latest click from the same address, on the same kind of device (the web plays anywhere).
        val campaign = db.prepareStatement(
            """SELECT campaign, device FROM ad_events WHERE kind = 'click' AND visitor = ? AND at_ms >= ?
               ORDER BY at_ms DESC""",
        ).use {
            it.setString(1, visitor); it.setLong(2, now - Ads.WINDOW_MS)
            it.executeQuery().use { r ->
                var found: String? = null
                while (found == null && r.next()) {
                    val device = r.getString(2)
                    if (platform == "web" || device == platform || device == "other") found = r.getString(1)
                }
                found
            }
        } ?: return@write
        db.prepareStatement("INSERT INTO ad_events (at_ms, campaign, kind, visitor, device, player_id) VALUES (?, ?, ?, ?, ?, ?)").use {
            it.setLong(1, now); it.setString(2, campaign); it.setString(3, kind.take(12))
            it.setString(4, visitor.take(32)); it.setString(5, platform.take(12)); it.setString(6, playerId.take(64))
            it.executeUpdate()
        }
    }

    override suspend fun adCounts(): List<AdCount> = read(emptyList()) { db ->
        buildList {
            db.prepareStatement(
                """SELECT campaign, kind, COUNT(DISTINCT CASE WHEN kind = 'install' THEN player_id ELSE visitor END), COUNT(*)
                   FROM ad_events GROUP BY campaign, kind""",
            ).use { it.executeQuery().use { r -> while (r.next()) add(AdCount(r.getString(1), r.getString(2), r.getInt(3), r.getInt(4))) } }
            db.prepareStatement(
                """SELECT e.campaign, COUNT(DISTINCT e.player_id) FROM ad_events e
                   WHERE e.kind = 'install' AND EXISTS (SELECT 1 FROM match_seats s WHERE s.player_id = e.player_id)
                   GROUP BY e.campaign""",
            ).use { it.executeQuery().use { r -> while (r.next()) add(AdCount(r.getString(1), "played", r.getInt(2))) } }
        }
    }

    /** A read for the developer's page: off the game's threads, and empty rather than failing. */
    /** A read that waits for every write queued before it. */
    private suspend fun <T> queued(fallback: T, block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        try {
            writer.submit(java.util.concurrent.Callable { withConnection(block) }).get(30, TimeUnit.SECONDS)
        } catch (e: Exception) {
            log.warn("could not read for the page: {}", e.message)
            fallback
        }
    }

    // -- dinars and invites ----------------------------------------------------------

    private fun walletIn(db: Connection, playerId: String): Pair<Int, List<String>> =
        db.prepareStatement("SELECT dinars, opened FROM wallets WHERE player_id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { r ->
                if (r.next()) r.getInt(1) to r.getString(2).split(',').filter { o -> o.isNotBlank() } else 0 to emptyList()
            }
        }

    private fun keepWallet(db: Connection, playerId: String, wallet: Pair<Int, List<String>>) {
        val opened = wallet.second.distinct().joinToString(",")
        val updated = db.prepareStatement("UPDATE wallets SET dinars = ?, opened = ? WHERE player_id = ?").use {
            it.setInt(1, wallet.first); it.setString(2, opened); it.setString(3, playerId)
            it.executeUpdate()
        }
        if (updated == 0) db.prepareStatement("INSERT INTO wallets (player_id, dinars, opened) VALUES (?, ?, ?)").use {
            it.setString(1, playerId); it.setInt(2, wallet.first); it.setString(3, opened)
            it.executeUpdate()
        }
    }

    override suspend fun wallet(playerId: String): Pair<Int, List<String>>? = read(null) { db -> walletIn(db, playerId) }

    // On the writer's queue, one at a time, so two at once cannot both spend the same dinars.
    override suspend fun addDinars(playerId: String, dinars: Int): Int? = queued(null) { db ->
        val (have, opened) = walletIn(db, playerId)
        val next = (have.toLong() + dinars).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        keepWallet(db, playerId, next to opened)
        next
    }

    override suspend fun spendDinars(playerId: String, dinars: Int): Int? = queued(null) { db ->
        val (have, opened) = walletIn(db, playerId)
        if (dinars < 0 || have < dinars) return@queued null
        keepWallet(db, playerId, have - dinars to opened)
        have - dinars
    }

    override suspend fun buyWithDinars(playerId: String, item: String, price: Int): Pair<Int, List<String>>? = queued(null) { db ->
        val (have, opened) = walletIn(db, playerId)
        when {
            item in opened -> have to opened
            have < price -> null
            else -> (have - price to opened + item).also { keepWallet(db, playerId, it) }
        }
    }

    override suspend fun giftItem(from: String, to: String, item: String, price: Int): Pair<Int, List<String>>? = queued(null) { db ->
        if (from == to || price < 0) return@queued null
        val (have, opened) = walletIn(db, from)
        if (have < price) return@queued null
        db.autoCommit = false
        try {
            val (theirs, theirOpened) = walletIn(db, to)
            if (item in theirOpened) { db.rollback(); return@queued null }
            val mine = have - price to opened
            keepWallet(db, from, mine)
            keepWallet(db, to, theirs to theirOpened + item)
            db.commit()
            mine
        } catch (e: Exception) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = true
        }
    }

    override suspend fun grantEveryone(item: String): Int = queued(0) { db ->
        val ids = linkedSetOf<String>()
        db.prepareStatement("SELECT id FROM players").use { st -> st.executeQuery().use { r -> while (r.next()) ids += r.getString(1) } }
        db.prepareStatement("SELECT player_id FROM wallets").use { st -> st.executeQuery().use { r -> while (r.next()) ids += r.getString(1) } }
        var given = 0
        for (id in ids) {
            val (have, opened) = walletIn(db, id)
            if (item !in opened) { keepWallet(db, id, have to opened + item); given++ }
        }
        given
    }

    override suspend fun firstUseOfPurchase(token: String, playerId: String, product: String): Boolean = queued(false) { db ->
        val seen = db.prepareStatement("SELECT 1 FROM purchases WHERE token = ?").use {
            it.setString(1, token.take(400))
            it.executeQuery().use { r -> r.next() }
        }
        if (!seen) db.prepareStatement("INSERT INTO purchases (token, player_id, product, at_ms) VALUES (?, ?, ?, ?)").use {
            it.setString(1, token.take(400)); it.setString(2, playerId); it.setString(3, product.take(40)); it.setLong(4, clock())
            it.executeUpdate()
        }
        !seen
    }

    override suspend fun saveInvite(invitee: String, inviter: String): Boolean = queued(false) { db ->
        if (invitee == inviter) return@queued false
        // Only a player new to the game (seen first within a week) can be somebody's invite.
        val firstSeen = db.prepareStatement("SELECT first_seen FROM players WHERE id = ?").use {
            it.setString(1, invitee)
            it.executeQuery().use { r -> if (r.next()) r.getLong(1) else null }
        } ?: return@queued false
        if (clock() - firstSeen > INVITE_NEW_MS) return@queued false
        val taken = db.prepareStatement("SELECT 1 FROM invites WHERE invitee = ?").use {
            it.setString(1, invitee)
            it.executeQuery().use { r -> r.next() }
        }
        if (taken) return@queued false
        // Nor the one who invited them, the other way round.
        val circle = db.prepareStatement("SELECT 1 FROM invites WHERE invitee = ? AND inviter = ?").use {
            it.setString(1, inviter); it.setString(2, invitee)
            it.executeQuery().use { r -> r.next() }
        }
        if (circle) return@queued false
        db.prepareStatement("INSERT INTO invites (invitee, inviter, at_ms, rewarded) VALUES (?, ?, ?, FALSE)").use {
            it.setString(1, invitee); it.setString(2, inviter); it.setLong(3, clock())
            it.executeUpdate()
        }
        true
    }

    override suspend fun invitesToReward(playerIds: Collection<String>): List<Pair<String, String>> = queued(emptyList()) { db ->
        if (playerIds.isEmpty()) return@queued emptyList()
        val marks = playerIds.joinToString(",") { "?" }
        val found = db.prepareStatement("SELECT invitee, inviter FROM invites WHERE rewarded = FALSE AND inviter <> '' AND invitee IN ($marks)").use {
            playerIds.forEachIndexed { i, id -> it.setString(i + 1, id) }
            it.executeQuery().use { r -> buildList { while (r.next()) add(r.getString(1) to r.getString(2)) } }
        }
        found.forEach { (invitee, _) ->
            db.prepareStatement("UPDATE invites SET rewarded = TRUE WHERE invitee = ?").use { it.setString(1, invitee); it.executeUpdate() }
        }
        found
    }

    override suspend fun playerByCode(code: String): String? = read(null) { db ->
        val wanted = code.trim().uppercase()
        if (wanted.isEmpty()) return@read null
        // A code is the id's first six letters and digits: look among ids starting so first.
        fun among(sql: String, vararg args: String) = db.prepareStatement(sql).use {
            args.forEachIndexed { i, v -> it.setString(i + 1, v) }
            it.executeQuery().use { r ->
                var hit: String? = null
                while (hit == null && r.next()) {
                    val id = r.getString(1)
                    if (com.teera.core.shortCodeOf(id) == wanted) hit = id
                }
                hit
            }
        }
        among("SELECT id FROM players WHERE UPPER(id) LIKE ?", "$wanted%") ?: among("SELECT id FROM players")
    }

    override suspend fun inviteByVisit(visitor: String, invitee: String): Boolean {
        val code = read(null) { db ->
            db.prepareStatement(
                "SELECT campaign FROM ad_events WHERE kind = 'click' AND visitor = ? AND campaign LIKE 'i-%' AND at_ms >= ? ORDER BY at_ms DESC",
            ).use {
                it.setString(1, visitor); it.setLong(2, clock() - Ads.WINDOW_MS)
                it.executeQuery().use { r -> if (r.next()) r.getString(1).removePrefix("i-") else null }
            }
        } ?: return false
        val inviter = playerByCode(code) ?: return false
        return saveInvite(invitee, inviter)
    }

    override suspend fun invitesOf(inviter: String): Pair<Int, Int> = read(0 to 0) { db ->
        db.prepareStatement("SELECT COUNT(*), COALESCE(SUM(CASE WHEN rewarded THEN 1 ELSE 0 END), 0) FROM invites WHERE inviter = ?").use {
            it.setString(1, inviter)
            it.executeQuery().use { r -> if (r.next()) r.getInt(1) to r.getInt(2) else 0 to 0 }
        }
    }

    private suspend fun <T> read(fallback: T, block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        try {
            withConnection(block)
        } catch (e: Exception) {
            log.warn("could not read for the page: {}", e.message)
            fallback
        }
    }

    override fun happened(matchId: String, roomCode: String, happening: Room.Happening) = when (happening) {
        is Room.Happening.MatchStarted -> write("match start") { db ->
            db.autoCommit = false
            try {
                db.prepareStatement(
                    "INSERT INTO matches (id, room_code, started_at, target, score0, score1, games) VALUES (?, ?, ?, ?, 0, 0, 0)",
                ).use {
                    it.setString(1, matchId); it.setString(2, roomCode); it.setLong(3, clock())
                    it.setInt(4, happening.rules.target)
                    it.executeUpdate()
                }
                db.prepareStatement(
                    "INSERT INTO match_seats (match_id, seat, player_id, name, is_bot) VALUES (?, ?, ?, ?, ?)",
                ).use { insert ->
                    for (seat in happening.seats) {
                        insert.setString(1, matchId)
                        insert.setInt(2, seat.seat)
                        if (seat.isBot || seat.playerId.isBlank()) insert.setNull(3, Types.VARCHAR) else insert.setString(3, seat.playerId)
                        insert.setString(4, seat.name.take(48))
                        insert.setBoolean(5, seat.isBot)
                        insert.addBatch()
                    }
                    insert.executeBatch()
                }
                db.commit()
            } catch (e: Exception) {
                db.rollback()
                throw e
            } finally {
                db.autoCommit = true
            }
        }

        is Room.Happening.GameFinished -> write("game") { db ->
            val result = happening.result
            db.prepareStatement(
                """INSERT INTO games (match_id, game_number, ended_at, end_kind, winner_seat,
                   scored0, scored1, score0, score1, hand_pips, steps)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            ).use {
                it.setString(1, matchId)
                it.setInt(2, result.gameNumber)
                it.setLong(3, clock())
                it.setString(4, result.end.name)
                if (result.winnerSeat == null) it.setNull(5, Types.INTEGER) else it.setInt(5, result.winnerSeat!!)
                it.setInt(6, result.scored.getOrElse(0) { 0 })
                it.setInt(7, result.scored.getOrElse(1) { 0 })
                it.setInt(8, happening.scores.getOrElse(0) { 0 })
                it.setInt(9, happening.scores.getOrElse(1) { 0 })
                it.setString(10, result.handPips.joinToString(","))
                it.setString(11, Protocol.json.encodeToString(STEPS, happening.steps))
                it.executeUpdate()
            }
            db.prepareStatement("UPDATE matches SET score0 = ?, score1 = ?, games = ? WHERE id = ?").use {
                it.setInt(1, happening.scores.getOrElse(0) { 0 })
                it.setInt(2, happening.scores.getOrElse(1) { 0 })
                it.setInt(3, result.gameNumber)
                it.setString(4, matchId)
                it.executeUpdate()
            }
        }

        is Room.Happening.MatchFinished -> write("match end") { db ->
            db.prepareStatement(
                "UPDATE matches SET ended_at = ?, losing_team = ?, score0 = ?, score1 = ?, games = ? WHERE id = ?",
            ).use {
                it.setLong(1, clock())
                it.setInt(2, happening.losingTeam)
                it.setInt(3, happening.scores.getOrElse(0) { 0 })
                it.setInt(4, happening.scores.getOrElse(1) { 0 })
                it.setInt(5, happening.games)
                it.setString(6, matchId)
                it.executeUpdate()
            }
        }
    }

    override suspend fun recordOf(playerId: String): PlayerRecord? = withContext(Dispatchers.IO) {
        try {
            withConnection { db -> readRecord(db, playerId) }
        } catch (e: Exception) {
            log.warn("could not read a record: {}", e.message)
            null
        }
    }

    override suspend fun headToHead(asker: String, other: String): com.teera.core.HeadToHead? = read(null) { db ->
        db.prepareStatement(
            """SELECT SUM(CASE WHEN MOD(a.seat, 2) <> MOD(b.seat, 2) AND m.losing_team <> MOD(a.seat, 2) THEN 1 ELSE 0 END),
                      SUM(CASE WHEN MOD(a.seat, 2) <> MOD(b.seat, 2) AND m.losing_team = MOD(a.seat, 2) THEN 1 ELSE 0 END),
                      SUM(CASE WHEN MOD(a.seat, 2) = MOD(b.seat, 2) THEN 1 ELSE 0 END),
                      SUM(CASE WHEN MOD(a.seat, 2) = MOD(b.seat, 2) AND m.losing_team <> MOD(a.seat, 2) THEN 1 ELSE 0 END)
               FROM matches m JOIN match_seats a ON a.match_id = m.id JOIN match_seats b ON b.match_id = m.id
               WHERE a.player_id = ? AND b.player_id = ? AND a.seat <> b.seat AND m.ended_at IS NOT NULL AND m.losing_team IS NOT NULL""",
        ).use {
            it.setString(1, asker); it.setString(2, other)
            it.executeQuery().use { r -> if (r.next()) com.teera.core.HeadToHead(r.getInt(1), r.getInt(2), r.getInt(3), r.getInt(4)) else null }
        }
    }

    override suspend fun favouritePartner(playerId: String): com.teera.core.Partner? = read(null) { db ->
        db.prepareStatement(
            """SELECT b.player_id, MAX(b.name), COUNT(*), SUM(CASE WHEN m.losing_team <> MOD(a.seat, 2) THEN 1 ELSE 0 END) AS w
               FROM matches m JOIN match_seats a ON a.match_id = m.id JOIN match_seats b ON b.match_id = m.id
               WHERE a.player_id = ? AND b.seat = MOD(a.seat + 2, 4) AND b.is_bot = FALSE AND b.player_id IS NOT NULL
                     AND m.ended_at IS NOT NULL AND m.losing_team IS NOT NULL
               GROUP BY b.player_id ORDER BY COUNT(*) DESC, w DESC LIMIT 1""",
        ).use {
            it.setString(1, playerId)
            it.executeQuery().use { r -> if (r.next()) com.teera.core.Partner(r.getString(1), r.getString(2), r.getInt(3), r.getInt(4)) else null }
        }
    }

    private fun readRecord(db: Connection, playerId: String): PlayerRecord {
        val firstSeen = db.prepareStatement("SELECT first_seen FROM players WHERE id = ?").use {
            it.setString(1, playerId)
            it.executeQuery().use { row -> if (row.next()) row.getLong(1) else null }
        }

        var matches = 0; var wins = 0; var losses = 0
        db.prepareStatement(
            """SELECT COUNT(*),
                      SUM(CASE WHEN m.losing_team <> MOD(s.seat, 2) THEN 1 ELSE 0 END),
                      SUM(CASE WHEN m.losing_team = MOD(s.seat, 2) THEN 1 ELSE 0 END)
               FROM matches m JOIN match_seats s ON s.match_id = m.id
               WHERE s.player_id = ? AND m.ended_at IS NOT NULL""",
        ).use {
            it.setString(1, playerId)
            it.executeQuery().use { row ->
                if (row.next()) { matches = row.getInt(1); wins = row.getInt(2); losses = row.getInt(3) }
            }
        }

        var games = 0; var finishes = 0; var teeras = 0
        db.prepareStatement(
            """SELECT COUNT(*),
                      SUM(CASE WHEN g.end_kind = 'X' AND g.winner_seat = s.seat THEN 1 ELSE 0 END),
                      SUM(CASE WHEN g.end_kind = 'TEERA' AND g.winner_seat = s.seat THEN 1 ELSE 0 END)
               FROM games g JOIN match_seats s ON s.match_id = g.match_id
               WHERE s.player_id = ?""",
        ).use {
            it.setString(1, playerId)
            it.executeQuery().use { row ->
                if (row.next()) { games = row.getInt(1); finishes = row.getInt(2); teeras = row.getInt(3) }
            }
        }

        class Mine(val id: String, val started: Long, val code: String, val ended: Boolean, val losing: Int?,
                   val scores: List<Int>, val games: Int, val seat: Int)
        val mine = db.prepareStatement(
            """SELECT m.id, m.started_at, m.room_code, m.ended_at, m.losing_team, m.score0, m.score1, m.games, s.seat
               FROM matches m JOIN match_seats s ON s.match_id = m.id
               WHERE s.player_id = ?
               ORDER BY m.started_at DESC""",
        ).use {
            it.setString(1, playerId)
            it.maxRows = RECENT
            it.executeQuery().use { row ->
                buildList {
                    while (row.next()) {
                        add(
                            Mine(
                                row.getString(1), row.getLong(2), row.getString(3), row.getObject(4) != null,
                                row.getInt(5).takeUnless { row.wasNull() }, listOf(row.getInt(6), row.getInt(7)),
                                row.getInt(8), row.getInt(9),
                            ),
                        )
                    }
                }
            }
        }

        val names = HashMap<String, Map<Int, String>>()
        if (mine.isNotEmpty()) {
            val marks = mine.joinToString(",") { "?" }
            db.prepareStatement("SELECT match_id, seat, name, is_bot FROM match_seats WHERE match_id IN ($marks)").use {
                mine.forEachIndexed { index, match -> it.setString(index + 1, match.id) }
                it.executeQuery().use { row ->
                    while (row.next()) {
                        val name = if (row.getBoolean(4)) "بوت" else row.getString(3)
                        names[row.getString(1)] = names[row.getString(1)].orEmpty() + (row.getInt(2) to name)
                    }
                }
            }
        }

        val recent = mine.map { match ->
            val seats = names[match.id].orEmpty()
            val team = teamOf(match.seat)
            MatchSummary(
                startedAtEpochMs = match.started,
                roomCode = match.code,
                won = if (match.ended && match.losing != null) match.losing != team else null,
                id = match.id,
                seat = match.seat,
                partner = seats[(match.seat + 2) % 4].orEmpty(),
                opponents = listOfNotNull(seats[(match.seat + 1) % 4], seats[(match.seat + 3) % 4]),
                ourScore = match.scores[team],
                theirScore = match.scores[1 - team],
                games = match.games,
            )
        }
        val board = readLeaderboard(db)
        val place = board.players.indexOfFirst { it.playerId == playerId }
        val streak = lastStreaks[playerId] ?: 0
        val badges = com.teera.core.Badges.earned(wins, teeras, finishes, games, streak)
        return PlayerRecord(
            matches, wins, losses, games, finishes, teeras, firstSeen, recent,
            rating = board.players.getOrNull(place)?.rating,
            rank = if (place >= 0) place + 1 else null,
            badges = badges,
            titles = board.titles.filter { it.playerId == playerId }.map { it.title },
        )
    }

    override fun saveTournament(tournament: com.teera.core.Tournament) = write("tournament") { db ->
        val data = Protocol.json.encodeToString(com.teera.core.Tournament.serializer(), tournament)
        val updated = db.prepareStatement("UPDATE tournaments SET data = ?, updated_at = ? WHERE id = ?").use {
            it.setString(1, data); it.setLong(2, clock()); it.setString(3, tournament.id)
            it.executeUpdate()
        }
        if (updated == 0) {
            db.prepareStatement("INSERT INTO tournaments (id, data, updated_at) VALUES (?, ?, ?)").use {
                it.setString(1, tournament.id); it.setString(2, data); it.setLong(3, clock())
                it.executeUpdate()
            }
        }
    }

    override suspend fun loadTournament(id: String): com.teera.core.Tournament? = withContext(Dispatchers.IO) {
        try {
            withConnection { db ->
                db.prepareStatement("SELECT data FROM tournaments WHERE id = ?").use {
                    it.setString(1, id)
                    it.executeQuery().use { row ->
                        if (row.next()) Protocol.json.decodeFromString(com.teera.core.Tournament.serializer(), row.getString(1)) else null
                    }
                }
            }
        } catch (e: Exception) {
            log.warn("could not read a tournament: {}", e.message)
            null
        }
    }

    override suspend fun leaderboard(): Leaderboard? = withContext(Dispatchers.IO) {
        try {
            withConnection { db -> readLeaderboard(db) }
        } catch (e: Exception) {
            log.warn("could not read the ranking: {}", e.message)
            null
        }
    }

    /** Every finished match, oldest first, worked into ratings and pairs. */
    private fun readLeaderboard(db: Connection): Leaderboard {
        val seats = LinkedHashMap<String, Array<String?>>()
        val losing = HashMap<String, Int>()
        db.prepareStatement(
            """SELECT m.id, m.losing_team, s.seat, s.player_id
               FROM matches m JOIN match_seats s ON s.match_id = m.id
               WHERE m.ended_at IS NOT NULL AND m.losing_team IS NOT NULL
               ORDER BY m.ended_at, m.id, s.seat""",
        ).use {
            it.executeQuery().use { row ->
                while (row.next()) {
                    val id = row.getString(1)
                    losing[id] = row.getInt(2)
                    val seat = row.getInt(3)
                    if (seat in 0 until 4) seats.getOrPut(id) { arrayOfNulls(4) }[seat] = row.getString(4)
                }
            }
        }
        val played = seats.map { (id, players) -> Ranking.Played(players.toList(), losing.getValue(id)) }
        val standings = Ranking.standings(played)
        val pairs = Ranking.pairs(played)

        // Names and pictures as each player has them now.
        val people = HashMap<String, Pair<String, String>>()
        val ids = (standings.keys + pairs.keys.flatMap { listOf(it.first, it.second) }).toList()
        ids.chunked(500).forEach { chunk ->
            val marks = chunk.joinToString(",") { "?" }
            db.prepareStatement("SELECT id, name, avatar FROM players WHERE id IN ($marks)").use {
                chunk.forEachIndexed { index, id -> it.setString(index + 1, id) }
                it.executeQuery().use { row -> while (row.next()) people[row.getString(1)] = row.getString(2) to row.getString(3) }
            }
        }
        fun name(id: String) = people[id]?.first ?: "لاعب"
        fun avatar(id: String) = people[id]?.second.orEmpty().takeIf { it != "photo" }.orEmpty()

        val titles = readTitles(db, played, standings, ::name, ::avatar)
        lastStreaks = streaks(played)

        return Leaderboard(
            titles = titles,
            players = standings.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Ranking.Standing>> { it.value.matches >= Ranking.MIN_MATCHES }
                        .thenByDescending { it.value.rating }
                        .thenByDescending { it.value.wins },
                )
                .take(LEADERBOARD_SIZE)
                .map { (id, s) -> RankedPlayer(id, name(id), avatar(id), Ranking.shown(s.rating), s.matches, s.wins) },
            pairs = pairs.entries
                .sortedWith(
                    compareByDescending<Map.Entry<Pair<String, String>, Ranking.PairStanding>> { it.value.matches >= Ranking.MIN_PAIR_MATCHES }
                        .thenByDescending { it.value.wins.toDouble() / it.value.matches }
                        .thenByDescending { it.value.matches },
                )
                .take(LEADERBOARD_SIZE)
                .map { (key, s) -> RankedPair(listOf(name(key.first), name(key.second)), listOf(avatar(key.first), avatar(key.second)), s.matches, s.wins) },
        )
    }

    /** Each player's longest run of ranked wins, as of the last ranking read. */
    @Volatile
    private var lastStreaks: Map<String, Int> = emptyMap()

    private fun streaks(played: List<Ranking.Played>): Map<String, Int> {
        val current = HashMap<String, Int>()
        val best = HashMap<String, Int>()
        for (match in played.filter(Ranking::counts)) {
            for (seat in 0 until 4) {
                val id = match.players[seat] ?: continue
                val won = match.losingTeam != teamOf(seat)
                val run = if (won) (current[id] ?: 0) + 1 else 0
                current[id] = run
                if (run > (best[id] ?: 0)) best[id] = run
            }
        }
        return best
    }

    /**
     * The titles: one holder each, from the books. The most teeras and the most X from
     * finished games; the most upheld alerts, credited to the side that raised them; the
     * longest run of wins and the most matches, from ranked matches.
     */
    private fun readTitles(
        db: Connection,
        played: List<Ranking.Played>,
        standings: Map<String, Ranking.Standing>,
        name: (String) -> String,
        avatar: (String) -> String,
    ): List<com.teera.core.TitleHolder> {
        val teeras = HashMap<String, Int>()
        val finishes = HashMap<String, Int>()
        db.prepareStatement(
            """SELECT s.player_id,
                      SUM(CASE WHEN g.end_kind = 'TEERA' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN g.end_kind = 'X' THEN 1 ELSE 0 END)
               FROM games g JOIN match_seats s ON s.match_id = g.match_id AND s.seat = g.winner_seat
               WHERE s.player_id IS NOT NULL
               GROUP BY s.player_id""",
        ).use {
            it.executeQuery().use { row ->
                while (row.next()) {
                    teeras[row.getString(1)] = row.getInt(2)
                    finishes[row.getString(1)] = row.getInt(3)
                }
            }
        }

        // Alerts are in the games' steps: credit whoever sat on the side that raised them.
        val alerts = HashMap<String, Int>()
        val alertGames = ArrayList<Pair<String, String>>()
        db.prepareStatement("SELECT match_id, steps FROM games WHERE steps LIKE ?").use {
            it.setString(1, "%\"alert\"%")
            it.executeQuery().use { row -> while (row.next()) alertGames += row.getString(1) to row.getString(2) }
        }
        if (alertGames.isNotEmpty()) {
            val seatsOf = HashMap<String, Array<String?>>()
            alertGames.map { it.first }.distinct().chunked(500).forEach { chunk ->
                val marks = chunk.joinToString(",") { "?" }
                db.prepareStatement("SELECT match_id, seat, player_id FROM match_seats WHERE match_id IN ($marks)").use {
                    chunk.forEachIndexed { i, id -> it.setString(i + 1, id) }
                    it.executeQuery().use { row ->
                        while (row.next()) {
                            val seat = row.getInt(2)
                            if (seat in 0 until 4) seatsOf.getOrPut(row.getString(1)) { arrayOfNulls(4) }[seat] = row.getString(3)
                        }
                    }
                }
            }
            for ((match, json) in alertGames) {
                val steps = runCatching { Protocol.json.decodeFromString(STEPS, json) }.getOrDefault(emptyList())
                for (upheld in steps.filterIsInstance<GameEvent.AlertUpheld>()) {
                    val raisers = (0 until 4).filter { teamOf(it) != upheld.againstTeam }
                    raisers.mapNotNull { seatsOf[match]?.getOrNull(it) }.forEach { alerts[it] = (alerts[it] ?: 0) + 1 }
                }
            }
        }

        val streak = streaks(played)
        fun holder(title: String, counts: Map<String, Int>, words: (Int) -> String): com.teera.core.TitleHolder? {
            val best = counts.entries.filter { it.value > 0 }.maxByOrNull { it.value } ?: return null
            return com.teera.core.TitleHolder(title, best.key, name(best.key), avatar(best.key), words(best.value))
        }
        return listOfNotNull(
            holder("ملك الطيرة", teeras) { "$it طيرة" },
            holder("ملك الاكس", finishes) { "$it اكس" },
            holder("بطل الخاوات", alerts) { "$it خاوة" },
            holder("الحديد", streak) { "$it فوز ورا بعض" },
            holder("الملازم", standings.mapValues { it.value.matches }) { "$it مباراة" },
        )
    }

    override suspend fun matchDetail(matchId: String): MatchDetail? = withContext(Dispatchers.IO) {
        try {
            withConnection { db -> readMatch(db, matchId) }
        } catch (e: Exception) {
            log.warn("could not read a match: {}", e.message)
            null
        }
    }

    private fun readMatch(db: Connection, matchId: String): MatchDetail? {
        class Head(val code: String, val started: Long, val target: Int, val losing: Int?, val scores: List<Int>)
        val head = db.prepareStatement(
            "SELECT room_code, started_at, target, losing_team, score0, score1 FROM matches WHERE id = ?",
        ).use {
            it.setString(1, matchId)
            it.executeQuery().use { row ->
                if (!row.next()) return null
                Head(row.getString(1), row.getLong(2), row.getInt(3), row.getInt(4).takeUnless { row.wasNull() }, listOf(row.getInt(5), row.getInt(6)))
            }
        }
        val names = Array(4) { "" }
        db.prepareStatement("SELECT seat, name, is_bot FROM match_seats WHERE match_id = ?").use {
            it.setString(1, matchId)
            it.executeQuery().use { row ->
                while (row.next()) {
                    val seat = row.getInt(1)
                    if (seat in 0 until 4) names[seat] = if (row.getBoolean(3)) "بوت" else row.getString(2)
                }
            }
        }
        val games = db.prepareStatement(
            """SELECT game_number, end_kind, winner_seat, scored0, scored1, score0, score1, steps
               FROM games WHERE match_id = ? ORDER BY game_number""",
        ).use {
            it.setString(1, matchId)
            it.executeQuery().use { row ->
                buildList {
                    while (row.next()) {
                        val end = runCatching { com.teera.core.GameEnd.valueOf(row.getString(2)) }.getOrNull() ?: continue
                        val winner = row.getInt(3).takeUnless { row.wasNull() }
                        val steps = runCatching { Protocol.json.decodeFromString(STEPS, row.getString(8)) }.getOrDefault(emptyList())
                        add(
                            PlayedGame(
                                gameNumber = row.getInt(1), end = end, winnerSeat = winner,
                                scored = listOf(row.getInt(4), row.getInt(5)),
                                scores = listOf(row.getInt(6), row.getInt(7)),
                                steps = steps,
                            ),
                        )
                    }
                }
            }
        }
        return MatchDetail(matchId, head.code, head.started, names.toList(), head.scores, head.target, head.losing, games)
    }

    companion object {
        /** The game's friends are in Iraq: days begin at midnight Baghdad time. */
        val ZONE: java.time.ZoneId = java.time.ZoneId.of("Asia/Baghdad")

        fun dayOf(epochMs: Long): String = java.time.Instant.ofEpochMilli(epochMs).atZone(ZONE).toLocalDate().toString()

        fun startOfDay(epochMs: Long): Long =
            java.time.Instant.ofEpochMilli(epochMs).atZone(ZONE).toLocalDate().atStartOfDay(ZONE).toInstant().toEpochMilli()

        private const val RECENT = 10
        private const val LEADERBOARD_SIZE = 50
        private val STEPS = ListSerializer(GameEvent.serializer())

        /** The tables, made if they are not there yet. Plain SQL that Postgres and H2 both read. */
        fun createTables(db: Connection) {
            db.createStatement().use { sql ->
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS accounts (
                        email VARCHAR(120) PRIMARY KEY,
                        player_id VARCHAR(64) NOT NULL,
                        secret VARCHAR(200) NOT NULL,
                        created_at BIGINT NOT NULL
                    )""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS players (
                        id VARCHAR(64) PRIMARY KEY,
                        name VARCHAR(48) NOT NULL,
                        avatar VARCHAR(16) NOT NULL DEFAULT '',
                        first_seen BIGINT NOT NULL,
                        last_seen BIGINT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS matches (
                        id VARCHAR(36) PRIMARY KEY,
                        room_code VARCHAR(8) NOT NULL,
                        started_at BIGINT NOT NULL,
                        ended_at BIGINT,
                        target INT NOT NULL,
                        losing_team INT,
                        score0 INT NOT NULL DEFAULT 0,
                        score1 INT NOT NULL DEFAULT 0,
                        games INT NOT NULL DEFAULT 0)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS match_seats (
                        match_id VARCHAR(36) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
                        seat INT NOT NULL,
                        player_id VARCHAR(64),
                        name VARCHAR(48) NOT NULL,
                        is_bot BOOLEAN NOT NULL,
                        PRIMARY KEY (match_id, seat))""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS games (
                        match_id VARCHAR(36) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
                        game_number INT NOT NULL,
                        ended_at BIGINT NOT NULL,
                        end_kind VARCHAR(8) NOT NULL,
                        winner_seat INT,
                        scored0 INT NOT NULL,
                        scored1 INT NOT NULL,
                        score0 INT NOT NULL,
                        score1 INT NOT NULL,
                        hand_pips VARCHAR(32) NOT NULL,
                        steps TEXT NOT NULL,
                        PRIMARY KEY (match_id, game_number))""",
                )
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS push_token VARCHAR(512)")
                // Several devices per player (a phone, an iPhone, a browser, a computer), one a line.
                runCatching { sql.execute("ALTER TABLE players ALTER COLUMN push_token SET DATA TYPE VARCHAR(4096)") }
                sql.execute("ALTER TABLE accounts ADD COLUMN IF NOT EXISTS profile VARCHAR(200)")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS app_version INT")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS reminders_off BOOLEAN")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS banned BOOLEAN")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS ban_reason VARCHAR(200)")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS device VARCHAR(80)")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS streak INT")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS best_streak INT")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS cups INT")
                sql.execute("ALTER TABLE players ADD COLUMN IF NOT EXISTS streak_day VARCHAR(10)")
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS feedback (
                        id VARCHAR(36) PRIMARY KEY,
                        player_id VARCHAR(64) NOT NULL,
                        name VARCHAR(48) NOT NULL,
                        kind VARCHAR(16) NOT NULL,
                        body TEXT NOT NULL,
                        app_version INT NOT NULL,
                        room_code VARCHAR(8),
                        at_ms BIGINT NOT NULL,
                        done BOOLEAN NOT NULL DEFAULT FALSE)""",
                )
                sql.execute("ALTER TABLE feedback ADD COLUMN IF NOT EXISTS image TEXT")
                sql.execute("ALTER TABLE feedback ADD COLUMN IF NOT EXISTS device VARCHAR(80)")
                sql.execute("ALTER TABLE feedback ADD COLUMN IF NOT EXISTS about VARCHAR(64)")
                sql.execute("ALTER TABLE feedback ADD COLUMN IF NOT EXISTS about_name VARCHAR(48)")
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS settings (
                        setting VARCHAR(40) PRIMARY KEY,
                        content TEXT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS visits (
                        player_id VARCHAR(64) NOT NULL,
                        on_day VARCHAR(10) NOT NULL,
                        PRIMARY KEY (player_id, on_day))""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS reminders (
                        player_id VARCHAR(64) NOT NULL,
                        on_day VARCHAR(10) NOT NULL,
                        slot INT NOT NULL,
                        line INT NOT NULL,
                        sent_at BIGINT NOT NULL,
                        PRIMARY KEY (player_id, on_day, slot))""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS signins (
                        at_ms BIGINT NOT NULL,
                        player_id VARCHAR(64) NOT NULL,
                        name VARCHAR(48) NOT NULL,
                        method VARCHAR(12) NOT NULL,
                        account VARCHAR(120) NOT NULL,
                        ok BOOLEAN NOT NULL,
                        platform VARCHAR(12) NOT NULL,
                        device VARCHAR(80) NOT NULL,
                        note VARCHAR(120) NOT NULL)""",
                )
                sql.execute("CREATE INDEX IF NOT EXISTS signins_at ON signins (at_ms)")
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS devices (
                        player_id VARCHAR(64) NOT NULL,
                        device VARCHAR(80) NOT NULL,
                        app_version INT NOT NULL,
                        first_seen BIGINT NOT NULL,
                        last_seen BIGINT NOT NULL,
                        PRIMARY KEY (player_id, device))""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS tournaments (
                        id VARCHAR(12) PRIMARY KEY,
                        data TEXT NOT NULL,
                        updated_at BIGINT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS ad_events (
                        at_ms BIGINT NOT NULL,
                        campaign VARCHAR(12) NOT NULL,
                        kind VARCHAR(12) NOT NULL,
                        visitor VARCHAR(32) NOT NULL,
                        device VARCHAR(12) NOT NULL,
                        player_id VARCHAR(64) NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS wallets (
                        player_id VARCHAR(64) PRIMARY KEY,
                        dinars INT NOT NULL,
                        opened TEXT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS invites (
                        invitee VARCHAR(64) PRIMARY KEY,
                        inviter VARCHAR(64) NOT NULL,
                        at_ms BIGINT NOT NULL,
                        rewarded BOOLEAN NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS likes (
                        on_day VARCHAR(10) NOT NULL,
                        liker VARCHAR(64) NOT NULL,
                        target VARCHAR(64) NOT NULL,
                        at_ms BIGINT NOT NULL,
                        PRIMARY KEY (on_day, liker, target))""",
                )
                sql.execute("CREATE INDEX IF NOT EXISTS likes_target ON likes (target)")
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS gifts (
                        on_day VARCHAR(10) NOT NULL,
                        giver VARCHAR(64) NOT NULL,
                        target VARCHAR(64) NOT NULL,
                        dinars INT NOT NULL,
                        at_ms BIGINT NOT NULL)""",
                )
                sql.execute("CREATE INDEX IF NOT EXISTS gifts_giver ON gifts (giver, on_day)")
                sql.execute("CREATE INDEX IF NOT EXISTS gifts_target ON gifts (target)")
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS tallies (
                        on_day VARCHAR(10) NOT NULL,
                        what VARCHAR(24) NOT NULL,
                        dim VARCHAR(40) NOT NULL,
                        player_id VARCHAR(64) NOT NULL,
                        times BIGINT NOT NULL,
                        PRIMARY KEY (on_day, what, dim, player_id))""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS blobs (
                        k VARCHAR(80) PRIMARY KEY,
                        content TEXT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS purchases (
                        token VARCHAR(400) PRIMARY KEY,
                        player_id VARCHAR(64) NOT NULL,
                        product VARCHAR(40) NOT NULL,
                        at_ms BIGINT NOT NULL)""",
                )
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS solo_runs (
                        player_id VARCHAR(64) NOT NULL,
                        name VARCHAR(48) NOT NULL,
                        app_version INT NOT NULL,
                        device VARCHAR(80) NOT NULL,
                        started_at BIGINT NOT NULL,
                        ended_at BIGINT NOT NULL)""",
                )
                for (column in listOf("games INT", "result VARCHAR(8)", "my_score INT", "their_score INT", "difficulty VARCHAR(8)", "target INT", "sent_at BIGINT")) {
                    sql.execute("ALTER TABLE solo_runs ADD COLUMN IF NOT EXISTS $column")
                }
                // One name, one player (Names.kt): k is the name as it reads (Names.key).
                sql.execute(
                    """CREATE TABLE IF NOT EXISTS names (
                        k VARCHAR(64) PRIMARY KEY,
                        player_id VARCHAR(64) NOT NULL,
                        name VARCHAR(48) NOT NULL,
                        was VARCHAR(48),
                        at_ms BIGINT NOT NULL)""",
                )
                sql.execute("ALTER TABLE names ADD COLUMN IF NOT EXISTS renamed_ms BIGINT DEFAULT 0")
                sql.execute("CREATE INDEX IF NOT EXISTS names_player ON names (player_id)")
                sql.execute("CREATE INDEX IF NOT EXISTS solo_runs_started ON solo_runs (started_at)")
                sql.execute("CREATE INDEX IF NOT EXISTS solo_runs_player ON solo_runs (player_id)")
                sql.execute("CREATE INDEX IF NOT EXISTS ad_events_visitor ON ad_events (visitor, at_ms)")
                sql.execute("CREATE INDEX IF NOT EXISTS match_seats_player ON match_seats (player_id)")
                sql.execute("CREATE INDEX IF NOT EXISTS matches_started ON matches (started_at)")
            }
        }

        /**
         * Opens the database named by a `postgres://user:password@host/db` address, the form
         * Neon, Render and most hosts hand out, or by a `jdbc:` one.
         */
        fun connect(address: String): SqlRecords {
            val config = HikariConfig().apply {
                applyAddress(this, address.trim())
                poolName = "records"
                maximumPoolSize = 3
                minimumIdle = 0
                // A free database sleeps when idle and drops its connections; never hold one long.
                idleTimeout = 60_000
                maxLifetime = 300_000
                connectionTimeout = 20_000
                // Start even when the database is asleep or down: the game does not need it.
                initializationFailTimeout = -1
            }
            return SqlRecords(HikariDataSource(config))
        }

        internal fun applyAddress(config: HikariConfig, address: String) {
            if (address.startsWith("jdbc:")) {
                config.jdbcUrl = address
                return
            }
            val uri = URI(address)
            require(uri.scheme == "postgres" || uri.scheme == "postgresql") { "Not a Postgres address" }
            uri.rawUserInfo?.split(":", limit = 2)?.let { parts ->
                config.username = URLDecoder.decode(parts[0], Charsets.UTF_8)
                if (parts.size > 1) config.password = URLDecoder.decode(parts[1], Charsets.UTF_8)
            }
            // Keep sslmode and the like; drop what the Java driver does not read.
            val query = uri.rawQuery?.split("&")
                ?.filter { it.isNotBlank() && !it.startsWith("channel_binding=") }
                ?.joinToString("&")
                .orEmpty()
            val port = if (uri.port > 0) ":${uri.port}" else ""
            config.jdbcUrl = "jdbc:postgresql://${uri.host}$port${uri.rawPath}" + if (query.isEmpty()) "" else "?$query"
        }
    }
}

/** A player counts as new, and can be somebody's invite, for a week after their first opening. */
const val INVITE_NEW_MS = 7 * 24 * 60 * 60_000L

/** How many days back the developer's page gets day by day. */
private const val STAT_DAYS = 90

/** Days running that win a cup (كاس). */
const val DAYS_FOR_A_CUP = 7
