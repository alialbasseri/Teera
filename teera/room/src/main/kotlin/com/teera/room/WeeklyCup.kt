package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.CupPhase
import com.teera.core.CupView
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.Tournament
import com.teera.core.WeeklyCup
import java.time.Instant
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/*
 * «بطولة الأسبوع» (point 22): a knockout of pairs the server opens, draws and pays by itself,
 * on the day and hour the admin page sets, beside the tournaments players make themselves.
 * Its state is a blob in the books (one per week), so a restart loses nothing; the bracket
 * itself is an ordinary Tournament and its matches are played the way any tournament's are.
 */

/** One player signed up: [wants] is the friend they asked to play beside, if they gave a code. */
@Serializable
data class CupEntry(val playerId: String, val name: String, val at: Long, val wants: String = "", val wantsCode: String = "")

@Serializable
data class CupPair(val a: CupEntry, val b: CupEntry) {
    val ids: List<String> get() = listOf(a.playerId, b.playerId)
    // The bracket keeps a team's name to 30 letters; both names fit in most.
    val name: String get() = "${a.name} و ${b.name}"
}

@Serializable
data class CupState(
    val id: String,
    val name: String,
    val startsAt: Long,
    /** The day, size and prizes as they were when it was drawn (followed while it is open). */
    val rules: WeeklyCup = WeeklyCup(),
    val phase: String = CupPhase.OPEN,
    val pairs: List<CupPair> = emptyList(),
    val waiting: List<CupEntry> = emptyList(),
    /** The pairs in the bracket, by their place in the tournament's teams. */
    val drawn: List<CupPair> = emptyList(),
    val tournamentId: String? = null,
    val paid: Boolean = false,
    val champion: String = "",
) {
    val everyone: List<String> get() = pairs.flatMap { it.ids } + waiting.map { it.playerId }
    fun pairOf(playerId: String): CupPair? = pairs.firstOrNull { playerId in it.ids }
    fun entryOf(playerId: String): CupEntry? = waiting.firstOrNull { it.playerId == playerId }
}

/** When each week's cup is: all in Baghdad's time, as the players live it. */
object CupClock {
    private const val HOUR_MS = 3_600_000L

    /**
     * The start of the cup that is open or under way at [now]: the latest start whose sign-up
     * has opened. Between one cup's start and the next one's sign-up it is still the last one.
     */
    fun startOf(now: Long, cup: WeeklyCup): Long {
        val opensAt = now + cup.opensHours * HOUR_MS
        val zone = GameClock.ZONE
        val day = java.time.DayOfWeek.of(cup.day)
        val date = Instant.ofEpochMilli(opensAt).atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(day))
        var start = date.atTime(cup.hour, 0).atZone(zone)
        if (start.toInstant().toEpochMilli() > opensAt) start = start.minusWeeks(1)
        return start.toInstant().toEpochMilli()
    }

    /** "W20261225": the cup's id and its tournament's, which the app opens like any other code. */
    fun idOf(start: Long): String = "W" + Instant.ofEpochMilli(start).atZone(GameClock.ZONE).toLocalDate().toString().replace("-", "")

    fun isCupId(id: String): Boolean = id.length == 9 && id[0] == 'W' && id.drop(1).all(Char::isDigit)

    /** «بطولة الأسبوع 25/12» */
    fun nameOf(start: Long): String {
        val date = Instant.ofEpochMilli(start).atZone(GameClock.ZONE).toLocalDate()
        return "بطولة الأسبوع ${date.dayOfMonth}/${date.monthValue}"
    }
}

/** The pure rules of signing up and pairing, kept apart so they are tested on their own. */
object CupRules {
    /**
     * Pairs whoever is waiting: first a player who gave a friend's code with that friend (when
     * the friend asked for nobody else), then those who came alone, in the order they came.
     * A player whose friend has not come yet keeps waiting for them until the draw.
     */
    fun settle(state: CupState, final: Boolean = false): CupState {
        val waiting = state.waiting.toMutableList()
        val pairs = state.pairs.toMutableList()
        var i = 0
        while (i < waiting.size) {
            val e = waiting[i]
            val friend = waiting.firstOrNull { it.playerId == e.wants && it !== e && (it.wants.isEmpty() || it.wants == e.playerId) }
            if (e.wants.isNotEmpty() && friend != null) {
                val (first, second) = if (waiting.indexOf(friend) < i) friend to e else e to friend
                pairs += CupPair(first, second)
                waiting.remove(e); waiting.remove(friend)
                i = 0
            } else {
                i++
            }
        }
        val alone = waiting.filter { final || it.wants.isEmpty() }
        alone.chunked(2).filter { it.size == 2 }.forEach { (a, b) ->
            pairs += CupPair(a, b)
            waiting.remove(a); waiting.remove(b)
        }
        return state.copy(pairs = pairs, waiting = waiting)
    }

    /** How many pairs the bracket takes from [pairs] signed up: the biggest size that fits; 0 when too few. */
    fun bracketSize(pairs: Int, teams: Int): Int =
        Tournament.CUP_SIZES.filter { it <= minOf(pairs, teams) }.maxOrNull() ?: 0
}

/**
 * Runs the week's cup. Everything goes through [lock], so two sign-ups (or a sign-up and the
 * draw) never see the same state at once; the books are written after each change.
 */
class CupDesk(
    private val records: Records,
    private val tournaments: Tournaments,
    private val config: () -> AppConfig,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Tells a player who has the app open; [push] reaches one who has not. */
    private val tell: suspend (String, ServerMessage) -> Unit = { _, _ -> },
    private val push: (String, String, String) -> Unit = { _, _, _ -> },
) {
    /** The app's settings as the page last saved them (the widget's reward rides on the cup's line, item 28). */
    fun settings(): AppConfig = config()

    private val lock = Mutex()
    private val known = HashMap<String, CupState>()

    private fun key(id: String) = "cup:$id"

    private suspend fun load(id: String): CupState? = known[id] ?: records.loadBlob(key(id))
        ?.let { runCatching { Protocol.json.decodeFromString(CupState.serializer(), it) }.getOrNull() }
        ?.also { known[id] = it }

    private fun save(state: CupState) {
        known[state.id] = state
        records.saveBlob(key(state.id), Protocol.json.encodeToString(CupState.serializer(), state))
    }

    private val on: Boolean get() = config().features.weeklyCup && records !== Records.NONE

    /** This week's cup, opened if its sign-up has begun and drawn if its hour has come. */
    suspend fun current(): CupState? {
        if (!on) return null
        val told = mutableListOf<Pair<String, ServerMessage>>()
        val state = lock.withLock {
            val rules = config().weeklyCup.clean()
            val start = CupClock.startOf(clock(), rules)
            val id = CupClock.idOf(start)
            var state = load(id) ?: CupState(id, CupClock.nameOf(start), start, rules).also(::save)
            if (state.phase == CupPhase.OPEN && state.rules != rules) state = state.copy(rules = rules).also(::save)
            if (state.phase == CupPhase.OPEN && clock() >= state.startsAt) state = draw(state, told)
            state
        }
        for ((who, message) in told) tell(who, message)
        return state
    }

    /** At the start: the bracket from the pairs signed up, or the cup called off. */
    private fun draw(open: CupState, told: MutableList<Pair<String, ServerMessage>>): CupState {
        val settled = CupRules.settle(open, final = true)
        val size = CupRules.bracketSize(settled.pairs.size, settled.rules.teams)
        val everyone = open.everyone
        if (size < 2) {
            val cancelled = settled.copy(phase = CupPhase.CANCELLED)
            save(cancelled)
            val words = "انلغت ${open.name}: ما تجمّعت فرق كافية. نشوفك الأسبوع الجاي 🏆"
            for (who in everyone) {
                told += who to ServerMessage.Cup(view(cancelled, who), words)
                push(who, "بطولة الأسبوع", words)
            }
            return cancelled
        }
        // The first pairs to sign up play; the late ones, past the bracket's size, are told.
        val drawn = settled.pairs.take(size)
        val bracket = Tournament.create(open.id, open.name, CUP_ORGANISER, drawn.map { it.name }, clock(), Tournament.CUP_SIZES)!!
        tournaments.put(bracket)
        val running = settled.copy(phase = CupPhase.RUNNING, drawn = drawn, tournamentId = bracket.id)
        save(running)
        for (pair in settled.pairs) for (who in pair.ids) {
            val words = if (pair in drawn) "انسحبت قرعة ${open.name}! افتح الجدول وروح لمباراتك 🏆"
            else "${open.name} امتلت قبل ما يجي دوركم. سجّل من وكت الأسبوع الجاي"
            told += who to ServerMessage.Cup(view(running, who), words)
            push(who, "بطولة الأسبوع", words)
        }
        return running
    }

    /** The cup as [playerId] sees it; null when there is none. */
    suspend fun viewFor(playerId: String): CupView? = current()?.let { view(it, playerId) }

    /**
     * Item 22: when [roomCode] is this cup's final, every player who was in the cup (they
     * follow the final in their status bar); otherwise nobody.
     */
    suspend fun followersOfFinal(roomCode: String, tournaments: Tournaments): List<String> {
        val state = current() ?: return emptyList()
        val final = tournaments.get(state.id)?.rounds?.lastOrNull()?.singleOrNull() ?: return emptyList()
        if (final.roomCode != roomCode) return emptyList()
        return state.drawn.flatMap { it.ids }.distinct()
    }

    fun view(state: CupState, playerId: String): CupView {
        val pair = state.pairOf(playerId)
        val entry = state.entryOf(playerId)
        return CupView(
            id = state.id,
            name = state.name,
            phase = state.phase,
            startsAt = state.startsAt,
            pairs = if (state.phase == CupPhase.OPEN) state.pairs.size else state.drawn.size,
            waiting = state.waiting.size,
            teams = state.rules.teams,
            winnerDinars = state.rules.winnerDinars,
            runnerUpDinars = state.rules.runnerUpDinars,
            mine = pair != null || entry != null,
            partner = pair?.let { if (it.a.playerId == playerId) it.b.name else it.a.name }.orEmpty(),
            waitingFor = entry?.wantsCode.orEmpty(),
            tournamentId = state.tournamentId,
            champion = state.champion,
        )
    }

    /**
     * Signs [playerId] up, alone or beside the friend whose code is [partnerCode]. Answers the
     * cup as they now see it, and a word when it did not go.
     */
    suspend fun signUp(playerId: String, name: String, partnerCode: String, partner: suspend (String) -> Pair<String, String>?): ServerMessage.Cup {
        val code = partnerCode.trim().uppercase().filter(Char::isLetterOrDigit).take(6)
        // Looked up before the lock: it may go to the books.
        val friend = if (code.isEmpty()) null else partner(code)
        val id = current()?.id ?: return ServerMessage.Cup(null, "بطولة الأسبوع متوقفة هسه")
        val told = mutableListOf<Pair<String, ServerMessage>>()
        val answer = lock.withLock {
            val state = known.getValue(id)
            val refusal = when {
                state.phase != CupPhase.OPEN -> "التسجيل مسكّر هسه"
                playerId in state.everyone -> "إنت مسجّل من قبل"
                code.isNotEmpty() && friend == null -> "ما لگينا لاعب بهالكود"
                friend?.first == playerId -> "هذا كودك إنت، اكتب كود صاحبك"
                friend != null && state.pairOf(friend.first) != null -> "${friend.second} عنده شريك بالبطولة"
                state.everyone.size >= state.rules.teams * 2 -> "البطولة امتلت، نشوفك الأسبوع الجاي"
                else -> null
            }
            if (refusal != null) return@withLock ServerMessage.Cup(view(state, playerId), refusal)
            val entry = CupEntry(playerId, name.take(24), clock(), friend?.first.orEmpty(), if (friend != null) code else "")
            val next = CupRules.settle(state.copy(waiting = state.waiting + entry))
            save(next)
            val pair = next.pairOf(playerId)
            // The partner hears of it at once: they were waiting for somebody.
            pair?.ids?.firstOrNull { it != playerId }?.let { other ->
                told += other to ServerMessage.Cup(view(next, other), "صار شريكك ببطولة الأسبوع: ${name.take(24)} 🤝")
            }
            ServerMessage.Cup(
                view(next, playerId),
                when {
                    pair != null -> "انسجلت ويا ${if (pair.a.playerId == playerId) pair.b.name else pair.a.name} 🤝"
                    friend != null -> "انسجلت. ننتظر ${friend.second} يسجّل بكودك"
                    else -> "انسجلت! ننتظر لاعب ثاني نخليه شريكك"
                },
            )
        }
        for ((who, message) in told) tell(who, message)
        return answer
    }

    /** Out before the draw; a partner left behind waits for somebody new. */
    suspend fun leave(playerId: String): ServerMessage.Cup {
        val id = current()?.id ?: return ServerMessage.Cup(null)
        val told = mutableListOf<Pair<String, ServerMessage>>()
        val answer = lock.withLock {
            val state = known.getValue(id)
            if (state.phase != CupPhase.OPEN) return@withLock ServerMessage.Cup(view(state, playerId), "ما تكدر تنسحب بعد القرعة")
            val pair = state.pairOf(playerId)
            val left = pair?.let { if (it.a.playerId == playerId) it.b else it.a }
            val next = CupRules.settle(
                state.copy(
                    pairs = state.pairs - listOfNotNull(pair).toSet(),
                    waiting = state.waiting.filter { it.playerId != playerId } + listOfNotNull(left?.copy(wants = "", wantsCode = "")),
                ),
            )
            save(next)
            left?.let { told += it.playerId to ServerMessage.Cup(view(next, it.playerId), "شريكك انسحب من بطولة الأسبوع. ننتظر لاعب ثاني") }
            ServerMessage.Cup(view(next, playerId), if (state.entryOf(playerId) != null || pair != null) "انسحبت من البطولة" else "")
        }
        for ((who, message) in told) tell(who, message)
        return answer
    }

    /**
     * A cup's bracket changed; once it has a champion the winning and the runner-up pairs get
     * their dinars, once only (the books keep that it was paid).
     */
    suspend fun bracketChanged(t: Tournament) {
        if (!CupClock.isCupId(t.id)) return
        val champion = t.champion ?: return
        val final = t.rounds.last().single()
        val runnerUp = if (final.a == champion) final.b else final.a
        val paid = lock.withLock {
            val state = load(t.id) ?: return
            if (state.paid || state.drawn.isEmpty()) return
            val winners = state.drawn.getOrNull(champion) ?: return
            val next = state.copy(phase = CupPhase.DONE, paid = true, champion = winners.name)
            save(next)
            Triple(next, winners, runnerUp?.let { state.drawn.getOrNull(it) })
        }
        val (state, winners, second) = paid
        val prizes = listOf(winners to state.rules.winnerDinars, second to state.rules.runnerUpDinars)
        for ((pair, dinars) in prizes) {
            if (pair == null) continue
            for (who in pair.ids) {
                val words = if (pair === winners) "فزتوا بـ${state.name}! 🏆 وصلك $dinars دينار" else "طلعتوا ثانيين بـ${state.name} 🥈 وصلك $dinars دينار"
                if (dinars > 0) {
                    records.addDinars(who, dinars)
                    records.track(Tallies.EARNED, "cup", who, dinars.toLong())
                    records.wallet(who)?.let { (have, opened) -> tell(who, ServerMessage.Wallet(have, opened)) }
                }
                tell(who, ServerMessage.Cup(view(state, who), words))
                push(who, "بطولة الأسبوع", words)
            }
        }
    }

    companion object {
        /** The bracket's organiser: no player has this id, so nobody can settle a match by hand. */
        const val CUP_ORGANISER = "teera"
    }
}
