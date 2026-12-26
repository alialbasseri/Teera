package com.teera.room

import com.teera.core.DayBlock
import com.teera.core.Economy
import com.teera.core.LEAGUE_TIERS
import com.teera.core.NotifyDefault
import com.teera.core.NotifyKind
import com.teera.core.NotifyPrefs
import com.teera.core.Protocol
import com.teera.core.ProgressView
import com.teera.core.ServerMessage
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Notifications the player has a say over (point 14): each kind can be switched off, nudges
 * come only in the hours they chose and no more than so many a day; and the smart ones,
 * about their own missions, run of days, league and the season.
 */

/** The kind a notification counts as, for the player's switches: a table's invite is an invitation. */
internal fun switchOf(kind: String): String = if (kind == "room") NotifyKind.INVITE else kind

/** The rules alone, so they can be tested without a clock or a phone. */
object NotifyRules {
    /** Whether a notification of [kind] may go now: switched on, and for a nudge, in hours and under the cap. */
    fun mayGo(prefs: NotifyPrefs, kind: String, hour: Int, sentToday: Int): Boolean {
        if (!prefs.allows(switchOf(kind))) return false
        if (kind !in NotifyKind.NUDGES) return true
        return DayBlock.of(hour) in prefs.blocks && sentToday < prefs.cap.coerceIn(0, 10)
    }

    fun clean(p: NotifyPrefs): NotifyPrefs = p.copy(
        off = p.off.filter { o -> NotifyKind.CHOICES.any { it.first == o } }.toSet(),
        blocks = p.blocks.filter { b -> DayBlock.ALL.any { it.first == b } }.toSet(),
        cap = p.cap.coerceIn(0, 10),
    )
}

/**
 * Stands in front of the real sender: every notification passes the player's choices first.
 * Choices are kept in memory and in the books ("n:ID"); a day's nudges are counted here.
 */
class NotifyGate(
    private val inner: Pusher,
    private val records: Records,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    /** The admin page's own words for the notifications (Words.kt), by key. */
    private val words: () -> Map<String, String> = { emptyMap() },
    /** The admin page's hours and cap for players who have not set their own. */
    private val defaults: () -> NotifyDefault = { NotifyDefault() },
) : Pusher {
    private val prefs = ConcurrentHashMap<String, NotifyPrefs>()
    private val sent = ConcurrentHashMap<String, Pair<String, Int>>()

    override fun remember(playerId: String, token: String) = inner.remember(playerId, token)

    override fun canReach(playerId: String): Boolean = inner.canReach(playerId)

    override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) {
        scope.launch {
            val kind = data["kind"].orEmpty()
            val now = clock()
            val day = GameClock.day(now)
            val hour = Instant.ofEpochMilli(now).atZone(GameClock.ZONE).hour
            val today = sent[playerId]?.takeIf { it.first == day }?.second ?: 0
            if (!NotifyRules.mayGo(hoursOf(playerId), kind, hour, today)) return@launch
            if (kind in NotifyKind.NUDGES) sent[playerId] = day to today + 1
            val (t, b) = say(title, body, data)
            inner.notify(playerId, t, b, data)
        }
    }

    /**
     * The page's words in place of the game's, where it set any for this notification's key
     * (data "say"), filled from the data's "w_" values.
     */
    internal fun say(title: String, body: String, data: Map<String, String>): Pair<String, String> {
        val key = data["say"] ?: return title to body
        val set = words()
        val values = data.filterKeys { it.startsWith("w_") }.mapKeys { it.key.removePrefix("w_") }
        val t = set["$key.title"]?.let { com.teera.core.Words.fill(it, values) } ?: title
        val b = set["$key.body"]?.let { com.teera.core.Words.fill(it, values) } ?: body
        return t to b
    }

    suspend fun prefsOf(playerId: String): NotifyPrefs = prefs[playerId]
        ?: (records.loadBlob("n:$playerId")?.let { runCatching { Protocol.json.decodeFromString(NotifyPrefs.serializer(), it) }.getOrNull() } ?: NotifyPrefs())
            .also { prefs[playerId] = it }

    /** What holds for this player now: their own hours and cap, or the page's default. */
    suspend fun hoursOf(playerId: String): NotifyPrefs = prefsOf(playerId).withDefault(defaults())

    /** Whether a nudge of [kind] would pass now, before it is made (the reminders ask first). */
    suspend fun wouldGo(playerId: String, kind: String): Boolean {
        val now = clock()
        val today = sent[playerId]?.takeIf { it.first == GameClock.day(now) }?.second ?: 0
        return NotifyRules.mayGo(hoursOf(playerId), kind, Instant.ofEpochMilli(now).atZone(GameClock.ZONE).hour, today)
    }

    fun set(playerId: String, choice: NotifyPrefs) {
        val clean = NotifyRules.clean(choice)
        prefs[playerId] = clean
        records.saveBlob("n:$playerId", Protocol.json.encodeToString(NotifyPrefs.serializer(), clean))
    }
}

/**
 * The smart nudges, looked at every few minutes: missions left before the evening's end, a
 * run of days about to break, a league place about to drop, the season about to end. Each
 * kind once a day at most for a player, and only to players not in the app.
 */
class SmartNudges(
    private val book: ProgressBook,
    private val records: Records,
    private val pusher: Pusher,
    private val registry: RoomRegistry,
    private val economy: () -> Economy,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Whether the stars road and the season ticket are switched on (the admin page's). */
    private val prizes: () -> Pair<Boolean, Boolean> = { true to true },
) {
    private val done = ConcurrentHashMap<String, String>()
    /** The prizes each player was already told about, so one prize is told once. */
    private val toldPrizes = ConcurrentHashMap<String, Set<String>>()

    /** One look: who is due which nudge now; the number sent. */
    suspend fun round(): Int {
        val now = clock()
        val time = Instant.ofEpochMilli(now).atZone(GameClock.ZONE)
        val hour = time.hour
        val day = GameClock.day(now)
        val yesterday = time.toLocalDate().minusDays(1).toString()
        val e = economy()
        var count = 0
        for (id in records.pushable()) {
            if (registry.online.containsKey(id)) continue
            val seen = book.seenDay(id)
            if (seen.isEmpty()) continue
            val v = book.view(id, e)
            fun once(type: String, title: String, body: String, values: Map<String, String> = emptyMap()): Boolean {
                val key = "$id|$type"
                if (done[key] == day) return false
                done[key] = day
                pusher.notify(id, title, body, mapOf("kind" to NotifyKind.MISSIONS, "nudge" to type, "say" to type) + values.mapKeys { "w_" + it.key })
                count++
                return true
            }
            val unclaimed = v.missions.count { it.done && !it.claimed }
            val claimed = v.missions.count { it.claimed }
            val left = v.missions.count { !it.done }
            when {
                // Came today and left things half done: before the day ends.
                seen == day && hour in 18..22 && unclaimed > 0 ->
                    once("claim", "دنانيرك تنطرك 🪙", "خلصت ${if (unclaimed == 1) "مهمة" else "$unclaimed مهام"} وما أخذت جائزتها", mapOf("n" to if (unclaimed == 1) "مهمة" else "$unclaimed مهام"))
                seen == day && hour in 18..22 && claimed > 0 && left > 0 ->
                    once("rest", "باقيلك ${if (left == 1) "مهمة وحدة" else "$left مهام"}", "خلصتها اليوم وتقرب للصندوق 🎁", mapOf("n" to if (left == 1) "مهمة وحدة" else "$left مهام"))
                // Came yesterday, not today: the run of days breaks at midnight.
                seen == yesterday && hour in 19..22 -> {
                    val streak = records.dailyNow(id)?.streak ?: 0
                    if (streak >= 2) once("streak", "سلسلتك ($streak يوم) بخطر 🔥", if (v.freezes > 0) "عندك تجميد، بس لا تخليه يروح" else "ادخل قبل نص الليل حتى ما تنقطع", mapOf("n" to "$streak"))
                }
            }
            // The league's last day: in the bottom places.
            val league = v.league
            val size = league.rows.size
            if (league.rank > 0 && league.endsAt - now in 1..24 * 3600_000L && league.tier > 0 &&
                size > league.up + league.down && league.rank > size - league.down && hour in 12..22
            ) once("league", "راح تنزل من دوري ${LEAGUE_TIERS[league.tier]}", "مركزك ${league.rank}، جيمين ويا ناس يصعدوك", mapOf("tier" to LEAGUE_TIERS[league.tier], "rank" to "${league.rank}"))
            // A stars-road or ticket prize reached and not taken yet: told once per prize.
            val ready = readyPrizes(v, now)
            val fresh = ready - toldPrizes[id].orEmpty()
            if (fresh.isNotEmpty() && hour in 12..22) {
                val n = if (ready.size == 1) "جائزة وحدة" else "${ready.size} جوائز"
                if (once("prize", "وصلت لجائزة 🎁", "عندك $n بانتظارك، تعال خذها", mapOf("n" to n))) toldPrizes[id] = ready
            } else if (fresh.isEmpty()) toldPrizes[id] = ready
            // The season's last three days, for whoever came this week.
            if (v.seasonEnds - now in 1..3 * 24 * 3600_000L && seen >= time.toLocalDate().minusDays(7).toString() && hour in 17..21) {
                once("season", "موسم ${v.season} يخلص قريب ⏳", "خذ جوائز التذكرة قبل ما تخلص", mapOf("season" to v.season))
            }
        }
        return count
    }

    private fun readyPrizes(v: ProgressView, now: Long): Set<String> = prizes().let { (road, pass) -> readyPrizes(v, now, road, pass) }
}

/** The prizes [v] has reached and not taken: stars road ones, and the ticket's while its season runs. */
fun readyPrizes(v: ProgressView, now: Long, road: Boolean = true, pass: Boolean = true): Set<String> {
    val r = if (road) v.road.filter { !it.claimed && it.reached }.map { "r:" + it.key } else emptyList()
    val p = if (pass && v.seasonEnds > now) v.pass.filter { !it.claimed && it.reached }.map { "p:" + it.key } else emptyList()
    return (r + p).toSet()
}

/** Says to the people who have [playerId] among their friends, with the app closed, that they came. */
class FriendWatch(private val pusher: Pusher, private val registry: RoomRegistry, private val clock: () -> Long = System::currentTimeMillis) {
    /** Friend id -> the players who keep them as a friend (as their apps said). */
    private val watchers = ConcurrentHashMap<String, MutableSet<String>>()
    private val told = ConcurrentHashMap<String, String>()

    fun listed(by: String, friends: List<String>) {
        for (f in friends.take(200)) watchers.getOrPut(f) { ConcurrentHashMap.newKeySet() }.add(by)
    }

    fun arrived(playerId: String, name: String) {
        val day = GameClock.day(clock())
        for (w in watchers[playerId].orEmpty()) {
            if (registry.online.containsKey(w)) continue
            val key = "$w|$playerId"
            if (told[key] == day) continue
            told[key] = day
            pusher.notify(w, "$name هسه أونلاين 🟢", "تعال العبوا سوا", mapOf("kind" to NotifyKind.FRIEND, "say" to "friend", "w_name" to name))
        }
    }
}

/**
 * «جرّب إشعار» in the player's notification settings: a test notification to their own device
 * a few seconds later, so they can close the app and see it come, or the reason none can.
 * One a minute for a player.
 */
class PushChecks(
    private val pusher: Pusher,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val wait: Long = WAIT_MS,
) {
    private val last = ConcurrentHashMap<String, Long>()

    /** The answer the player sees at once; the notification follows after [wait]. */
    fun ask(playerId: String): ServerMessage {
        val now = clock()
        if ((last[playerId] ?: Long.MIN_VALUE / 2) > now - 60_000) return ServerMessage.TableNote("جرّبت قبل شوية، انطر دقيقة وجرّب مرة ثانية")
        if (!pusher.canReach(playerId)) return ServerMessage.TableNote(UNREACHED)
        last[playerId] = now
        scope.launch {
            delay(wait)
            pusher.notify(playerId, "إشعار تجربة 🔔", "الإشعارات توصلك، كلشي تمام", mapOf("kind" to KIND))
        }
        return ServerMessage.TableNote("سدّ طيرة هسه، يوصلك إشعار تجربة بعد ١٠ ثواني")
    }

    /** [ask], answered on the player's own line. */
    fun answer(playerId: String, session: io.ktor.websocket.WebSocketSession) {
        val said = ask(playerId)
        session.launch { session.trySend(said) }
    }

    companion object {
        const val KIND = "test"

        /** The app's event (ClientMessage.AppEvent) for «جرّب إشعار». */
        const val EVENT = "push_check"

        private val each = ConcurrentHashMap<Pusher, PushChecks>()

        /** The server's one for its sender: the test outlives the player's line (they close the app). */
        fun of(pusher: Pusher): PushChecks = each.getOrPut(pusher) {
            PushChecks(pusher, CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default), System::currentTimeMillis)
        }
        const val WAIT_MS = 10_000L

        /** Said when the server holds no address for this device's notifications. */
        const val UNREACHED = "ما وصلنا عنوان هذا الجهاز للإشعارات بعد. الإشعارات هسه توصل لتطبيق أندرويد بس: افتحه وانطيه إذن الإشعارات"
    }
}
