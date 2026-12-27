package com.teera.room

import com.teera.core.PlayerRecord
import com.teera.core.Room

/**
 * Where the server keeps its books: who has played, every match, every game and its
 * steps. The cloud server writes them to a database; a phone hosting on the Wi-Fi keeps
 * none ([NONE]).
 *
 * Writes must return at once (they are made while a room is locked) and must never
 * throw: a database that is down loses a record, not a game.
 */
interface Records {
    /** Somebody opened the app and said hello, from app build [appVersion] (0 if too old to say). */
    fun playerSeen(playerId: String, name: String, avatar: String, appVersion: Int = 0, device: String = "") {}

    /**
     * The player opened the app today: their run of days and cups. Null if they already
     * came today, or there are no books to count in.
     */
    suspend fun dailyVisit(playerId: String, freezes: Int = 0): com.teera.core.ServerMessage.Daily? = null

    /** Keeps [playerId] under [email] with its password's [secret]; false if the email is somebody else's. */
    suspend fun saveAccount(email: String, playerId: String, secret: String): Boolean = false

    /** What the sign-in's provider said about the person kept under [email] (Identity.profile); must return at once. */
    fun saveProfile(email: String, profile: String) {}

    /** Somebody signed in, or tried to (the developer's sign-in page); must return at once. */
    fun signedIn(row: SignInRow) {}

    /** Sign-ins, newest first. */
    suspend fun signIns(limit: Int = 300): List<SignInRow> = emptyList()

    /** The player kept under [email] and its password's secret, and their name and picture. */
    suspend fun account(email: String): StoredAccount? = null

    /** The run of days as it stands, without counting a visit; null when no books are kept. */
    suspend fun dailyNow(playerId: String): com.teera.core.ServerMessage.Daily? = null

    /** Cups won by each of [playerIds] who has any. */
    suspend fun cupsOf(playerIds: Collection<String>): Map<String, Int> = emptyMap()

    /** The longest runs of days going now (came today or yesterday), longest first. */
    suspend fun topStreaks(limit: Int): List<com.teera.core.StreakRow> = emptyList()

    /** A player turned the evening reminders off, or back on. */
    fun setReminders(playerId: String, on: Boolean) {}

    /** A sitting at the bots on the player's own phone ended; must return at once. */
    fun soloPlayed(run: SoloRun) {}

    /** Sittings at the bots, newest first. */
    suspend fun soloRuns(limit: Int = 300): List<SoloRun> = emptyList()

    /** The developer's numbers; null when no books are kept. */
    suspend fun adminStats(): AdminStats? = null

    // -- the developer's page: problems and suggestions, players, settings --------------

    /** A problem or suggestion sent from the app, with its picture if any; must return at once. */
    fun saveFeedback(item: FeedbackItem, image: ByteArray? = null) {}

    /** The picture sent with a problem or suggestion, as JPEG; null if there is none. */
    suspend fun feedbackImage(id: String): ByteArray? = null

    suspend fun feedback(limit: Int = 200): List<FeedbackItem> = emptyList()

    fun setFeedbackDone(id: String, done: Boolean) {}

    fun deleteFeedback(id: String) {}

    /**
     * Deletes a player for good (the app's «حذف الحساب»): their account and sign-ins, their
     * row, days, devices, reminders, reports, games against the bots and ad visits. Their
     * seats in matches others played stay, without their id or name, so the others'
     * records still add up. True once it is done.
     */
    suspend fun deletePlayer(playerId: String): Boolean = true

    // -- one name, one player (Names.kt, NameBook.kt) -----------------------------------

    /** Whether these books keep who holds each name; without them names are not checked. */
    val keepsNames: Boolean get() = false

    /** The name [playerId] holds, if any. */
    suspend fun heldName(playerId: String): HeldName? = null

    /** Which of [keys] (Names.key) nobody holds. */
    suspend fun freeNames(keys: List<String>): Set<String> = keys.toSet()

    /**
     * Makes [name] [playerId]'s, letting go of any other name they held, and writes it on their
     * row; [was] is the name another player held first, while they have not chosen. False if
     * somebody else holds it. Taken in turn with every other write, so two cannot both win.
     * [renamedAt]: when the player changed their own name (null keeps what was there).
     */
    suspend fun holdName(playerId: String, name: String, was: String? = null, renamedAt: Long? = null): Boolean = true

    /** Every player kept, with what decides who keeps a name two of them have (NamePlan). */
    suspend fun namedPlayers(): List<NamedPlayer> = emptyList()

    /** Players, most recently seen first; [query] matches a name or a player's short code. */
    suspend fun players(query: String = "", limit: Int = 100): List<PlayerRow> = emptyList()

    /** Bars a player from playing online, or lifts it; must return at once. */
    fun setBanned(playerId: String, banned: Boolean, reason: String = "") {}

    /** Everyone barred, read once when the server starts. */
    suspend fun bannedPlayers(): Map<String, String> = emptyMap()

    /** Settings the developer changed on the page, kept across restarts. */
    suspend fun loadSettings(): Map<String, String> = emptyMap()

    fun saveSetting(key: String, value: String) {}

    /** Which account each player id signed in to or is kept under: (player id, account). */
    suspend fun accountLinks(): List<Pair<String, String>> = emptyList()

    /** Every device each player id was seen on. */
    suspend fun devicesSeen(): List<DeviceSeen> = emptyList()

    /** Everyone whose phone can be sent a notification. */
    suspend fun pushable(): List<String> = emptyList()

    // -- ads: from a click on /a/CODE to a new player (Ads.kt) ----------------------------

    /** Somebody ([visitor], a hash of their address) clicked ad [campaign] on a [device]; must return at once. */
    fun adEvent(kind: String, campaign: String, visitor: String, device: String, playerId: String = "") {}

    /**
     * A download ([kind] "download") or a new player's first opening ("install", with
     * [playerId]) from [visitor]: counted for the ad they clicked within Ads.WINDOW_MS on a
     * matching device, if any. Must return at once.
     */
    fun adFollow(kind: String, visitor: String, platform: String, playerId: String = "") {}

    /** People who clicked, downloaded, installed and played, by ad. */
    suspend fun adCounts(): List<AdCount> = emptyList()

    // -- dinars, what they opened, and friends invited (Wallet.kt) ----------------------

    /** The player's dinars and what they opened with them; null when no books are kept. */
    suspend fun wallet(playerId: String): Pair<Int, List<String>>? = null

    /** Adds dinars (a friend played, a pack bought); the new count, or null if it did not go. */
    suspend fun addDinars(playerId: String, dinars: Int): Int? = null

    /** Takes [dinars] if there are that many, at once; the dinars left, or null if too few or no books. */
    suspend fun spendDinars(playerId: String, dinars: Int): Int? = null

    /** Opens [item] for [price] dinars; the wallet after, or null if they have too few (or no books). */
        suspend fun buyWithDinars(playerId: String, item: String, price: Int): Pair<Int, List<String>>? = null

    /**
     * Gives [item] for nothing to every player the books know, kept among what they opened: the
     * store's locks coming on give everybody there now the old things (Store.VETERAN). How many got it.
     */
    suspend fun grantEveryone(item: String): Int = 0

    /** [price] dinars from [from], [item] to [to]'s opened things, in one go; [from]'s wallet after, or null (too few). */
    suspend fun giftItem(from: String, to: String, item: String, price: Int): Pair<Int, List<String>>? = null

    /** Whether the store's [token] was already counted, and counts it now if not. */
    suspend fun firstUseOfPurchase(token: String, playerId: String, product: String): Boolean = false

    /**
     * New player [invitee] came by [inviter]'s code; false if they were already invited, are
     * not new, or asked themselves.
     */
    suspend fun saveInvite(invitee: String, inviter: String): Boolean = false

    /**
     * Of [playerIds] (who just finished a game), those invited and not yet rewarded, each with
     * who invited them; they count as rewarded from now on.
     */
    suspend fun invitesToReward(playerIds: Collection<String>): List<Pair<String, String>> = emptyList()

    /** The player id whose short code is [code], among everyone the books know. */
    suspend fun playerByCode(code: String): String? = null

    /**
     * A new player whose phone opened a friend's invite link (/i/CODE) from the same address
     * within a day: kept as that friend's invite. True if it was.
     */
    suspend fun inviteByVisit(visitor: String, invitee: String): Boolean = false

    /** Friends who came by [inviter]'s code, and how many of them played. */
    suspend fun invitesOf(inviter: String): Pair<Int, Int> = 0 to 0

    /** Something happened at a table; [matchId] is the same for one match from start to end. */
    fun happened(matchId: String, roomCode: String, happening: Room.Happening) {}

    /** What the books say about a player; null when none are kept. */
    suspend fun recordOf(playerId: String): PlayerRecord? = null

    /** The ranking; null when no books are kept. */
    suspend fun leaderboard(): com.teera.core.Leaderboard? = null

    /** Keeps a tournament as it now stands; must return at once. */
    fun saveTournament(tournament: com.teera.core.Tournament) {}

    suspend fun loadTournament(id: String): com.teera.core.Tournament? = null

    /** One match, game by game; null when there is no such match or no books. */
    suspend fun matchDetail(matchId: String): com.teera.core.MatchDetail? = null

    /**
     * Counts something for the developer's numbers (Tallies.kt): [name] (what), [dim] (which
     * one: a platform, a kind, an ad), once per person a day, [amount] added to its times
     * (minutes for a sitting's length). First-party and by player id only. Must return at once.
     */
    fun track(name: String, dim: String, playerId: String, amount: Long = 1) {}

    /** The tallies of the last [days] days, by day, name and dim: people and times. */
    suspend fun tallies(days: Int = 30): List<Tally> = emptyList()

    /** A kept piece of JSON by key: a player's progress ("p:ID"), a league week ("league:2026-W51"). */
    /** A like from [liker] to [target] on [day]; false when they already liked them that day. */
    suspend fun like(liker: String, target: String, day: String): Boolean = false

    /** Likes a player has had in all, and whether [asker] liked them on [day]. */
    suspend fun likesOf(target: String, asker: String = "", day: String = ""): Pair<Int, Boolean> = 0 to false

    /**
     * Moves [dinars] from [from] to [to], at most [perDay] given by [from] on [day]: null when it
     * went, else why not ("limit", "dinars").
     */
    suspend fun giveDinars(from: String, to: String, dinars: Int, day: String, perDay: Int): String? = "dinars"

    /** Dinars a player was given by other players, in all. */
    suspend fun giftsTo(target: String): Int = 0

    /** Matches won against the bots, by level (EASY, NORMAL, HARD). */
    suspend fun trainingWins(playerId: String): Map<String, Int> = emptyMap()

    /**
     * «التحليلات» and «تحليل لعبك»: the finished games since [since] (epoch ms) with who sat
     * where, all of them or only [playerId]'s; newest last.
     */
    suspend fun insightGames(since: Long, playerId: String? = null): List<InsightGame> = emptyList()

    /** What the phone counted at one match against the bots (kept once by [startedAt]), on its [day]. */
    fun saveSoloInsight(playerId: String, startedAt: Long, day: String, counts: com.teera.core.InsightCounts) {}

    /** The phones' counts since [sinceDay], summed by player (all, or only [playerId]). */
    suspend fun soloInsights(sinceDay: String, playerId: String? = null): Map<String, com.teera.core.InsightCounts> = emptyMap()

    /** One player's tallies since [sinceDay], every row (for their page and their sounds). */
    suspend fun playerTallies(playerId: String, sinceDay: String): List<RawTally> = emptyList()

    /** Everything the analytics page reads for a period, in one go; null where there are no books. */
    suspend fun analyticsRaw(fromDay: String, toDay: String): AnalyticsRaw? = null

    suspend fun loadBlob(key: String): String? = null

    fun saveBlob(key: String, value: String) {}

    companion object {
        val NONE = object : Records {}
    }
}

/** A player kept under an email (Accounts). */
/** A name a player holds; [was] the one they had, when another player held it first and they have not chosen yet. */
data class HeldName(
    val name: String,
    val was: String? = null,
    /** When the player last changed their own name (0: never; NameRules.renameDays). */
    val renamedAt: Long = 0,
)

/** A player as putting the names in order sees them. */
data class NamedPlayer(val id: String, val name: String, val firstSeen: Long, val lastSeen: Long, val matches: Int, val email: String = "")

data class StoredAccount(val playerId: String, val secret: String, val name: String, val avatar: String)
