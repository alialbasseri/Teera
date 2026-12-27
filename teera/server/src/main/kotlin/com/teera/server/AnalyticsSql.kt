package com.teera.server

import com.teera.core.GameEnd
import com.teera.core.GameEvent
import com.teera.core.GameResult
import com.teera.core.InsightCounts
import com.teera.core.Protocol
import com.teera.room.AnalyticsRaw
import com.teera.room.GameClock
import com.teera.room.InsightGame
import com.teera.room.RawPlayer
import com.teera.room.RawSolo
import com.teera.room.RawTally
import com.teera.room.Tallies
import kotlinx.serialization.builtins.ListSerializer
import java.sql.Connection
import java.time.LocalDate

/** The books' side of «التحليلات» and «تحليل لعبك» (Analytics.kt, Insights.kt). */
internal object AnalyticsSql {
    private val STEPS = ListSerializer(GameEvent.serializer())
    /** No page reads more than this many games at once. */
    const val MAX_GAMES = 60_000

    const val CREATE_SOLO_INSIGHTS = """CREATE TABLE IF NOT EXISTS solo_insights (
        player_id VARCHAR(64) NOT NULL,
        started_at BIGINT NOT NULL,
        on_day VARCHAR(10) NOT NULL,
        counts TEXT NOT NULL,
        PRIMARY KEY (player_id, started_at))"""

    fun startOf(day: String): Long = LocalDate.parse(day).atStartOfDay(GameClock.ZONE).toInstant().toEpochMilli()

    fun games(db: Connection, since: Long, until: Long = Long.MAX_VALUE, playerId: String? = null): List<InsightGame> {
        val seats = HashMap<String, Array<String?>>()
        val matchEnd = HashMap<String, Pair<Int?, Int>>()
        val who = if (playerId != null) " AND m.id IN (SELECT match_id FROM match_seats WHERE player_id = ?)" else ""
        db.prepareStatement(
            "SELECT s.match_id, s.seat, s.player_id, s.is_bot FROM match_seats s JOIN matches m ON m.id = s.match_id WHERE m.started_at >= ? AND m.started_at <= ?$who",
        ).use {
            it.setLong(1, since - 12 * 3600_000L); it.setLong(2, until); if (playerId != null) it.setString(3, playerId)
            it.executeQuery().use { r ->
                while (r.next()) {
                    val seat = r.getInt(2)
                    if (seat !in 0 until 4) continue
                    val id = if (r.getBoolean(4)) null else r.getString(3)
                    seats.getOrPut(r.getString(1)) { arrayOfNulls(4) }[seat] = id
                }
            }
        }
        db.prepareStatement(
            "SELECT m.id, m.losing_team, m.games FROM matches m WHERE m.started_at >= ? AND m.started_at <= ? AND m.ended_at IS NOT NULL$who",
        ).use {
            it.setLong(1, since - 12 * 3600_000L); it.setLong(2, until); if (playerId != null) it.setString(3, playerId)
            it.executeQuery().use { r -> while (r.next()) matchEnd[r.getString(1)] = (r.getInt(2).takeUnless { r.wasNull() }) to r.getInt(3) }
        }
        val out = ArrayList<InsightGame>()
        db.prepareStatement(
            """SELECT g.match_id, g.game_number, g.ended_at, g.end_kind, g.winner_seat, g.scored0, g.scored1, g.hand_pips, g.steps
               FROM games g JOIN matches m ON m.id = g.match_id
               WHERE g.ended_at >= ? AND g.ended_at <= ?$who ORDER BY g.ended_at""",
        ).use {
            it.setLong(1, since); it.setLong(2, until); if (playerId != null) it.setString(3, playerId)
            it.maxRows = MAX_GAMES
            it.executeQuery().use { r ->
                while (r.next()) {
                    val matchId = r.getString(1)
                    val end = runCatching { GameEnd.valueOf(r.getString(4)) }.getOrNull() ?: continue
                    val winner = r.getInt(5).takeUnless { r.wasNull() }
                    val pips = r.getString(8).split(",").mapNotNull { p -> p.trim().toIntOrNull() }
                    val steps = runCatching { Protocol.json.decodeFromString(STEPS, r.getString(9)) }.getOrDefault(emptyList())
                    val number = r.getInt(2)
                    val ended = matchEnd[matchId]
                    out += InsightGame(
                        matchId = matchId, gameNumber = number, endedAt = r.getLong(3),
                        seats = seats[matchId]?.toList() ?: List(4) { null },
                        result = GameResult(number, end, winner, pips, listOf(r.getInt(6), r.getInt(7)), 0),
                        steps = steps,
                        losingTeam = ended?.first, lastOfMatch = ended != null && ended.second == number,
                    )
                }
            }
        }
        return out
    }

    fun saveSolo(db: Connection, playerId: String, startedAt: Long, day: String, counts: InsightCounts) {
        val known = db.prepareStatement("SELECT 1 FROM solo_insights WHERE player_id = ? AND started_at = ?").use {
            it.setString(1, playerId); it.setLong(2, startedAt)
            it.executeQuery().use { r -> r.next() }
        }
        if (known) return
        db.prepareStatement("INSERT INTO solo_insights (player_id, started_at, on_day, counts) VALUES (?, ?, ?, ?)").use {
            it.setString(1, playerId); it.setLong(2, startedAt); it.setString(3, day)
            it.setString(4, Protocol.json.encodeToString(InsightCounts.serializer(), counts))
            it.executeUpdate()
        }
    }

    fun solos(db: Connection, sinceDay: String, playerId: String?): Map<String, InsightCounts> {
        val out = HashMap<String, InsightCounts>()
        db.prepareStatement("SELECT player_id, counts FROM solo_insights WHERE on_day >= ?" + if (playerId != null) " AND player_id = ?" else "").use {
            it.setString(1, sinceDay); if (playerId != null) it.setString(2, playerId)
            it.executeQuery().use { r ->
                while (r.next()) {
                    val c = runCatching { Protocol.json.decodeFromString(InsightCounts.serializer(), r.getString(2)) }.getOrNull() ?: continue
                    out[r.getString(1)] = (out[r.getString(1)] ?: InsightCounts()) + c
                }
            }
        }
        return out
    }

    fun playerTallies(db: Connection, playerId: String, sinceDay: String): List<RawTally> =
        db.prepareStatement("SELECT on_day, what, dim, player_id, times FROM tallies WHERE player_id = ? AND on_day >= ? ORDER BY on_day").use {
            it.setString(1, playerId); it.setString(2, sinceDay)
            it.executeQuery().use { r -> buildList { while (r.next()) add(RawTally(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getLong(5))) } }
        }

    fun raw(db: Connection, fromDay: String, toDay: String, now: Long): AnalyticsRaw {
        val today = GameClock.day(now)
        val players = db.prepareStatement("SELECT id, name, first_seen, last_seen, app_version, device FROM players").use {
            it.executeQuery().use { r ->
                buildList { while (r.next()) add(RawPlayer(r.getString(1), r.getString(2), r.getLong(3), r.getLong(4), r.getInt(5), r.getString(6).orEmpty())) }
            }
        }
        val tallies = db.prepareStatement("SELECT on_day, what, dim, player_id, times FROM tallies WHERE on_day >= ? AND on_day <= ?").use {
            it.setString(1, fromDay); it.setString(2, toDay)
            it.executeQuery().use { r -> buildList { while (r.next()) add(RawTally(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getLong(5))) } }
        }
        val opensFrom = LocalDate.parse(today).minusDays(120).toString()
        val opens = db.prepareStatement("SELECT player_id, on_day FROM tallies WHERE what = ? AND on_day >= ?").use {
            it.setString(1, Tallies.OPEN); it.setString(2, opensFrom)
            it.executeQuery().use { r -> buildList { while (r.next()) add(r.getString(1) to r.getString(2)) } }
        }.distinct()
        val regions = HashMap<String, String>()
        db.prepareStatement("SELECT player_id, dim, on_day FROM tallies WHERE what = ? ORDER BY on_day").use {
            it.setString(1, Tallies.REGION)
            it.executeQuery().use { r -> while (r.next()) regions[r.getString(1)] = r.getString(2) }
        }
        val solos = db.prepareStatement("SELECT player_id, started_at, ended_at, games, result FROM solo_runs WHERE started_at >= ? AND started_at < ?").use {
            it.setLong(1, startOf(fromDay)); it.setLong(2, startOf(toDay) + 24 * 3600_000L)
            it.executeQuery().use { r ->
                buildList {
                    while (r.next()) add(RawSolo(r.getString(1), GameClock.day(r.getLong(2)), r.getInt(4), ((r.getLong(3) - r.getLong(2)) / 60_000).toInt(), r.getString(5).orEmpty()))
                }
            }
        }
        val wallets = db.prepareStatement("SELECT player_id, dinars FROM wallets").use {
            it.executeQuery().use { r -> buildMap { while (r.next()) put(r.getString(1), r.getInt(2)) } }
        }
        val games = games(db, startOf(fromDay), startOf(toDay) + 24 * 3600_000L - 1)
        return AnalyticsRaw(today, players, tallies, games, solos, opens, regions, wallets)
    }
}
