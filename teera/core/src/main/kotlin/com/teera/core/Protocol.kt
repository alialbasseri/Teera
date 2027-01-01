package com.teera.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What a phone and the room server say to each other.
 *
 * The server is the referee: a client asks to move, the server runs [Engine] and sends
 * back a [PlayerView]. Clients never see a [GameState], so a modified app cannot read
 * another hand or play a tile it does not hold.
 */
object Protocol {
    const val VERSION = 2

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "t"
    }

    fun encode(message: ClientMessage): String = json.encodeToString(ClientMessage.serializer(), message)
    fun encode(message: ServerMessage): String = json.encodeToString(ServerMessage.serializer(), message)
    fun decodeClient(text: String): ClientMessage = json.decodeFromString(ClientMessage.serializer(), text)
    fun decodeServer(text: String): ServerMessage = json.decodeFromString(ServerMessage.serializer(), text)
}

/** The room before the deal: who is sitting where, and what the table has agreed on. */
@Serializable
data class RoomInfo(
    val code: String,
    val hostId: String,
    val rules: Rules,
    val seats: List<Seat>,
    val ready: List<String> = emptyList(),
    val started: Boolean = false,
    /** People watching rather than playing; their seat numbers start at 4. */
    val spectators: List<Seat> = emptyList(),
    /** A player let the table show in the list of games being played, for anyone to watch. */
    val listed: Boolean = false,
    /** Only people invited from inside, or already here, may come in. */
    val locked: Boolean = false,
    /** A tournament match: the two teams' names, for seats 0 and 2 and for seats 1 and 3. */
    val teamNames: List<String> = emptyList(),
    /** Which tournament and round, as the lobby says it. */
    val tournament: String? = null,
    /** The room's name: the host's choice, or «طاولة» and the host's name. */
    val name: String = "",
    /** Filled by the server from «العب ويا ناس»: nobody hosts it, it starts by itself. */
    val matchmade: Boolean = false,
    /** People the host sent out, who can be let back in from the table (point 23). */
    val sentOut: List<SentOut> = emptyList(),
)

/** Somebody the host sent out of the room, by id and the name they had. */
@Serializable
data class SentOut(val playerId: String, val name: String)

/** A game being played that its players let anyone watch, as the list shows it. */
@Serializable
data class LiveGame(
    val code: String,
    /** Names by seat: 0 and 2 against 1 and 3. */
    val names: List<String>,
    val avatars: List<String> = emptyList(),
    val scores: List<Int>,
    val target: Int,
    val gameNumber: Int,
    val watchers: Int,
    /** Played to this many games rather than to [target]; 0 when to the target. */
    val games: Int = 0,
    /** The room's name. */
    val name: String = "",
    /** Anyone may walk in ([code] is set); otherwise they ask, by [ref], and somebody inside says yes. */
    val open: Boolean = true,
    /** Stands for the room in a request to join, without giving its code away. */
    val ref: String = "",
    /** Still in the lobby, gathering players; [freeChairs] are waiting for somebody. */
    val started: Boolean = true,
    val freeChairs: Int = 0,
)

/**
 * One player's view of the table: their own hand, everyone's tile counts, and the moves
 * the referee will actually accept from them right now.
 */
@Serializable
data class PlayerView(
    val roomCode: String,
    val rules: Rules,
    val seats: List<Seat>,
    val yourSeat: Int,
    val hand: List<Domino>,
    /** Tile counts for every seat, indexed by seat. */
    val handCounts: List<Int>,
    val board: Board,
    val turn: Int,
    /** Who the table is waiting on, which is not always whose turn it is. */
    val actingSeat: Int?,
    val phase: Phase,
    /** Indexed by team: seats 0 and 2 are team 0, seats 1 and 3 are team 1. */
    val scores: List<Int>,
    val alerts: List<Int>,
    val gameNumber: Int,
    /** Games that ended in a score, for a match played to a number of games. */
    val gamesPlayed: Int = 0,
    val mustOpenWith: Domino? = null,
    val stuckSeat: Int? = null,
    val rescuer: Int? = null,
    val teeraSeat: Int? = null,
    val legalMoves: List<Move> = emptyList(),
    val lastGame: GameResult? = null,
    val losingTeam: Int? = null,
    val events: List<GameEvent> = emptyList(),
    val turnDeadlineEpochMs: Long? = null,
    /**
     * How long the seat acting has left, as the server counted it when sending this view:
     * phones' clocks drift, so they count down from here rather than from [turnDeadlineEpochMs].
     */
    val turnMillisLeft: Long? = null,
    /** Every game of this match finished so far, oldest first: the score sheet. */
    val history: List<GameResult> = emptyList(),
    /** A "ناخذ خاوة" being voted on right now, if any. */
    val alertVote: AlertVote? = null,
    /**
     * Watching, not playing: [yourSeat] is then the seat being watched from, and [hand]
     * is that player's only if they chose to show it.
     */
    val spectating: Boolean = false,
    val spectators: List<Seat> = emptyList(),
    /** Seats whose players let the watchers see their tiles. */
    val showingHands: List<Int> = emptyList(),
    /**
     * For a watcher: every hand whose player lets it be seen, indexed by seat (empty for
     * the rest), so they see all of them round the table and not only the one in front.
     */
    val revealedHands: List<List<Domino>> = emptyList(),
    /** A change of target being voted on right now, if any. */
    val targetVote: TargetVote? = null,
    /** Whether the table shows in the list of games being played. */
    val listed: Boolean = false,
) {
    /** A hand a watcher may see, at [seat]; empty when it is not shown. */
    fun revealedAt(seat: Int): List<Domino> = revealedHands.getOrElse(seat) { emptyList() }

    val yourTeam: Int get() = teamOf(yourSeat)
    val isYourMove: Boolean get() = !spectating && actingSeat == yourSeat
    fun seatInfo(seat: Int): Seat? = seats.firstOrNull { it.seat == seat }

    /** The spots in your hand, which is what a teera is judged on. */
    val handPips: Int get() = hand.pipTotal()
}

/**
 * "ناخذ خاوة": one seat says the other team broke the rules (a signal, a hint over the
 * mic) and the table votes. Seats, not ids, so every phone can draw it.
 */
@Serializable
data class AlertVote(
    val raisedBy: Int,
    val againstTeam: Int,
    /**
     * Who gets a say: every chair. A bot votes as its team would (no when its team is
     * accused, yes when its partner raised it), so it takes somebody from the accused side
     * agreeing for it to pass.
     */
    val voters: List<Int>,
    val yes: List<Int>,
    val no: List<Int>,
    val deadlineEpochMs: Long,
) {
    /** Passes on more than half of the voters agreeing, so a team cannot carry it alone. */
    val needed: Int get() = voters.size / 2 + 1
}

/**
 * Changing what the match is played to, mid-match (201 to 251, say). Every person at the
 * table has to agree: it changes the game for all of them.
 */
@Serializable
data class TargetVote(
    val proposedBy: Int,
    val target: Int,
    val voters: List<Int>,
    val yes: List<Int>,
    val no: List<Int>,
    val deadlineEpochMs: Long,
)

/** Scores a match can be played to. */
val TARGET_CHOICES = listOf(101, 151, 201, 251, 301, 351, 401)

/**
 * Who the others see the table waiting on. While a hand of four doubles decides whether to
 * deal again, the wait shows beside whoever finished the last game (point 4), so nobody can
 * tell who holds the doubles; the one deciding sees their own question.
 */
internal fun GameState.shownActing(seat: Int): Int? {
    val real = actingSeat
    if (phase != Phase.REDEAL_OFFER || real == null || real == seat) return real
    val decoy = lastGame?.winnerSeat ?: lastGame?.nextOpener ?: opener
    return decoy.takeIf { it != seat }
}

/** Builds the redacted view a seat is allowed to see. */
fun GameState.viewFor(seat: Int, roomCode: String, turnDeadlineEpochMs: Long? = null) = PlayerView(
    roomCode = roomCode,
    rules = rules,
    seats = seats,
    yourSeat = seat,
    hand = handOf(seat),
    handCounts = (0 until Pack.PLAYERS).map { handOf(it).size },
    board = board,
    turn = turn,
    actingSeat = shownActing(seat),
    phase = phase,
    scores = scores,
    alerts = alerts,
    gameNumber = gameNumber,
    gamesPlayed = gamesPlayed,
    mustOpenWith = mustOpenWith,
    stuckSeat = stuckSeat,
    rescuer = rescuer,
    teeraSeat = teeraSeat,
    legalMoves = Engine.legalMoves(this, seat),
    lastGame = lastGame,
    losingTeam = losingTeam,
    events = events,
    turnDeadlineEpochMs = turnDeadlineEpochMs,
)

@Serializable
sealed interface ClientMessage {
    @Serializable @SerialName("hello")
    data class Hello(
        val name: String,
        val playerId: String? = null,
        val version: Int = Protocol.VERSION,
        /** See [Seat.avatar]. */
        val avatar: String = "",
        /** The player's own picture, a small JPEG in base64, when [avatar] is "photo". */
        val photo: String? = null,
        /** The app's own build number, so the server can say when a newer one is out. 0 from apps before 1.4.1. */
        val appVersion: Int = 0,
        /** "android", "ios" or "windows": build numbers and updates are each platform's own. */
        val platform: String = "android",
        /** The make and system of the device ("Samsung SM-A546E · Android 14"), for the developer's numbers. */
        val device: String = "",
        /** The country the phone is set to (two letters, from its language settings), for coarse numbers only. */
        val region: String = "",
        /**
         * This device's own secret, made once on the device and never shown to anybody: [playerId]
         * is seen by everyone, so the server lets a device be that player only with a key it
         * already knows for them (PlayerKeys). Empty from apps before 3.0.
         */
        val key: String = "",
    ) : ClientMessage

    @Serializable @SerialName("createRoom")
    data class CreateRoom(val rules: Rules = Rules.DEFAULT) : ClientMessage

    @Serializable @SerialName("joinRoom")
    data class JoinRoom(
        val code: String,
        /**
         * Coming back to a room this player was in, or arriving by its link: if the server
         * has lost it (a restart), it is opened again under the same code, so everyone
         * following the same link still ends up at the same table.
         */
        val rejoin: Boolean = false,
    ) : ClientMessage

    @Serializable @SerialName("leaveRoom")
    data object LeaveRoom : ClientMessage

    /** Players arrange the teams themselves by choosing where to sit (rule 4). */
    @Serializable @SerialName("takeSeat")
    data class TakeSeat(val seat: Int) : ClientMessage

    /** Host only, and only before the deal. */
    @Serializable @SerialName("setRules")
    data class SetRules(val rules: Rules) : ClientMessage

    @Serializable @SerialName("setBot")
    data class SetBot(val seat: Int, val enabled: Boolean, val difficulty: Difficulty = Difficulty.NORMAL) : ClientMessage

    @Serializable @SerialName("ready")
    data class Ready(val ready: Boolean) : ClientMessage

    @Serializable @SerialName("startMatch")
    data object StartMatch : ClientMessage

    @Serializable @SerialName("move")
    data class MakeMove(val move: Move) : ClientMessage

    /** Deal the next game once everyone has seen the score. */
    @Serializable @SerialName("nextGame")
    data object NextGame : ClientMessage

    @Serializable @SerialName("chat")
    data class Chat(val text: String) : ClientMessage

    @Serializable @SerialName("ping")
    data object Ping : ClientMessage

    /** A button on the soundboard, heard by everybody at the table. */
    @Serializable @SerialName("emote")
    data class SendEmote(val emote: Emote) : ClientMessage

    /** A player lets the watchers see their tiles, or stops. */
    @Serializable @SerialName("showHand")
    data class ShowHand(val shown: Boolean) : ClientMessage

    /** A watcher moves to another player's shoulder. */
    @Serializable @SerialName("watch")
    data class Watch(val seat: Int) : ClientMessage

    /** "ناخذ خاوة" on the other team. */
    @Serializable @SerialName("raiseAlert")
    data object RaiseAlert : ClientMessage

    /** This player's microphone went on or off. */
    @Serializable @SerialName("mic")
    data class MicState(val on: Boolean) : ClientMessage

    /** The host names the room. */
    @Serializable @SerialName("renameRoom")
    data class RenameRoom(val name: String) : ClientMessage

    /** Asks to come into a room from the list that is not open to all ([LiveGame.ref]). */
    @Serializable @SerialName("askToJoin")
    data class AskToJoin(val ref: String) : ClientMessage

    /** Somebody inside answers a request to come in. */
    @Serializable @SerialName("answerJoin")
    data class AnswerJoin(val playerId: String, val yes: Boolean) : ClientMessage

    /** The match is over: everyone goes back to the room's lobby, ready for another. */
    @Serializable @SerialName("backToLobby")
    data object BackToLobby : ClientMessage

    /** A problem ("problem") or a suggestion ("idea") sent to the developer. */
    @Serializable @SerialName("feedback")
    data class Feedback(
        val kind: String,
        val text: String,
        val roomCode: String? = null,
        /** A picture (the screen, or one from the phone): a JPEG in base64. */
        val image: String? = null,
    ) : ClientMessage

    /**
     * A player reported to the developer for how they behave (the stores' rules for games
     * where people talk): [reason] is one of [REPORT_REASONS]' keys, [text] anything else.
     */
    @Serializable @SerialName("reportPlayer")
    data class ReportPlayer(
        val playerId: String,
        val name: String,
        val reason: String,
        val text: String = "",
        val roomCode: String? = null,
    ) : ClientMessage

    /**
     * Deletes this player for good: their account, sign-ins, record, days and everything
     * kept under them. Answered by [ServerMessage.AccountDeleted].
     */
    @Serializable @SerialName("deleteAccount")
    data object DeleteAccount : ClientMessage

    /** The host swaps a player (or the bot in a chair, "bot-N") with a watcher. */
    @Serializable @SerialName("swap")
    data class Swap(val seated: String, val watcher: String) : ClientMessage

    @Serializable @SerialName("voteAlert")
    data class VoteAlert(val yes: Boolean) : ClientMessage

    /** Which of these players have the app open right now. */
    @Serializable @SerialName("whoIsOnline")
    data class WhoIsOnline(val playerIds: List<String>) : ClientMessage

    /** Looks a player up by the short code on their profile, to add them to your people. */
    @Serializable @SerialName("findPlayer")
    data class FindPlayer(val shortCode: String) : ClientMessage

    /** Asks a player, wherever they are in the app, to come to a room. */
    @Serializable @SerialName("invite")
    data class Invite(val playerId: String, val code: String) : ClientMessage

    /** Asks the table to play the match to [target] instead. */
    @Serializable @SerialName("proposeTarget")
    data class ProposeTarget(val target: Int) : ClientMessage

    @Serializable @SerialName("voteTarget")
    data class VoteTarget(val yes: Boolean) : ClientMessage

    /** This phone just took a screenshot of the table; everyone else is told. */
    @Serializable @SerialName("screenCaptured")
    data object ScreenCaptured : ClientMessage

    /** A watcher plays a dropped player's (or a bot's) chair; null gives it back. */
    @Serializable @SerialName("standIn")
    data class StandIn(val seat: Int?) : ClientMessage

    /** The host sends somebody out of the room, for good. */
    @Serializable @SerialName("kick")
    data class Kick(val playerId: String) : ClientMessage

    /** The host lets somebody they sent out come back in (point 23), mid-game too. */
    @Serializable @SerialName("letBack")
    data class LetBack(val playerId: String) : ClientMessage

    /** The host closes the room to everybody not invited from inside it, or opens it again. */
    @Serializable @SerialName("setLocked")
    data class SetLocked(val locked: Boolean) : ClientMessage

    /** Lets anyone watch this table from the list of games being played, or stops it. */
    @Serializable @SerialName("setListed")
    data class SetListed(val listed: Boolean) : ClientMessage

    /** This phone's address for notifications with the app closed. */
    @Serializable @SerialName("pushToken")
    data class PushToken(val token: String) : ClientMessage

    /** The evening reminders on or off for this player. */
    /** Keep this player under an email and password, to come back to on any device. */
    @Serializable @SerialName("saveAccount")
    data class SaveAccount(val email: String, val password: String) : ClientMessage

    /** Come back to the player kept under this email, on this device. */
    @Serializable @SerialName("signIn")
    data class SignIn(val email: String, val password: String) : ClientMessage

    /**
     * Come back to (or keep) this player under a Google or Facebook account: [provider] is
     * "google" or "facebook", [token] what that sign-in handed the phone. The server checks
     * the token with Google or Facebook itself.
     */
    @Serializable @SerialName("signInWith")
    data class SignInWith(val provider: String, val token: String) : ClientMessage

    @Serializable @SerialName("reminders")
    data class Reminders(val on: Boolean) : ClientMessage

    /**
     * This player has sat down to a game with the bots on their own phone, or got up from it.
     * [keeps]: this app keeps its own books of those games and sends them ([SoloGames]), so
     * the server only counts who is playing now.
     */
    @Serializable @SerialName("solo")
    data class PlayingSolo(val on: Boolean, val keeps: Boolean = false) : ClientMessage

    /**
     * Matches against the bots played on this phone, kept on it (with or without internet)
     * until the server says it has them ([ServerMessage.SoloSaved]). Sending one twice is safe.
     */
    @Serializable @SerialName("soloGames")
    data class SoloGames(val games: List<SoloGame>) : ClientMessage

    /**
     * The ad between games: [step] is "seen" when it starts, "full" when it played to its
     * end, "click" when its link was opened. For the developer's ads page.
     */
    @Serializable @SerialName("adSeen")
    data class AdSeen(val step: String) : ClientMessage

    /**
     * Something the player saw or tapped, for the developer's numbers: [what] is the thing
     * ("tester", "store", "house:ID", "notify:KIND", "share", "widget"...), [step] what happened
     * ("seen", "click", "close", "full"). Nothing personal travels with it.
     */
    @Serializable @SerialName("tapped")
    data class Tapped(val what: String, val step: String) : ClientMessage

    /** The picture of one of the game's own ads, by its id ([HouseAd.id]). */
    @Serializable @SerialName("askHouseAd")
    data class AskHouseAd(val id: String) : ClientMessage

    /** Is [name] free to be this player's? Answered with [ServerMessage.NameCheck] (Names.kt). */
    @Serializable @SerialName("checkName")
    data class CheckName(val name: String) : ClientMessage

    /** Make [name] this player's from now on; answered with [ServerMessage.NameSet]. */
    @Serializable @SerialName("claimName")
    data class ClaimName(val name: String) : ClientMessage

    /** Open a player's public profile (point 5); [playerId] empty for one's own. */
    @Serializable @SerialName("askProfile")
    data class AskProfile(val playerId: String = "") : ClientMessage

    /** Like a player, once a day per player liked. */
    @Serializable @SerialName("like")
    data class Like(val playerId: String) : ClientMessage

    /** Give a player some of one's own dinars, from the amounts the admin allows (GiftRules). */
    @Serializable @SerialName("gift")
    data class Gift(val playerId: String, val dinars: Int) : ClientMessage

    /**
     * Buy [item] of the store for another player, as a gift: paid from one's own dinars at today's
     * price, if the store allows gifts and they do not own it already. Answered by
     * [ServerMessage.ProfileAnswer] ("giftItem"), the wallet, and a note to them.
     */
    @Serializable @SerialName("giftItem")
    data class GiftItem(val playerId: String, val item: String) : ClientMessage

    /** Wear one of one's own frames, or none with an empty [frame]. Buying one goes through [BuyFrame]. */
    @Serializable @SerialName("setFrame")
    data class SetFrame(val frame: String) : ClientMessage

    /** Buy a dinar frame and wear it. */
    @Serializable @SerialName("buyFrame")
    data class BuyFrame(val frame: String) : ClientMessage

    /** «تحليل لعبك»: the month's card, and the analysis once it is opened ([INSIGHT_ITEM]); answered by [ServerMessage.Insight]. */
    @Serializable @SerialName("askInsight")
    data object AskInsight : ClientMessage

    /** Opens [item] (a look: "WINTER") with dinars, at the price the developer set; answered by [ServerMessage.Wallet]. */
    @Serializable @SerialName("unlock")
    data class Unlock(val item: String) : ClientMessage

    /** A friend's code typed in (or the link they sent): they asked this new player to play. */
    @Serializable @SerialName("useInvite")
    data class UseInvite(val code: String) : ClientMessage

    /** «العب ويا ناس»: sit this player at a table the server is filling with people. */
    @Serializable @SerialName("findMatch")
    data object FindMatch : ClientMessage

    /** «العب ويا ناس» after a rewarded ad: this match free, counted among the day's ads. */
    @Serializable @SerialName("matchAfterAd")
    data object MatchAfterAd : ClientMessage

    /** «العب ويا ناس» once the day's free games are used: this one paid with dinars, as the player chose. */
    @Serializable @SerialName("payMatch")
    data object PayMatch : ClientMessage

    /**
     * Something the developer's page counts that only the app sees: a notification opened
     * (push_opened:KIND), the rating window asked for (review_asked), the invite card in
     * the house ads tapped (invite_ad), an invite link shared (invite_shared), «جرّب إشعار»
     * pressed (push_check: the server sends a test notification, PushChecks).
     */
    @Serializable @SerialName("appEvent")
    data class AppEvent(val name: String) : ClientMessage

    /**
     * The home-screen widget was added on this phone (item 28): the server gives the widget's
     * dinars once per player ([WidgetRules.reward]) and answers with the wallet.
     */
    @Serializable @SerialName("widgetAdded")
    data class WidgetAdded(val platform: String = "") : ClientMessage

    /**
     * Bought in the store ([product], with the store's [token] to check it by). Nothing is
     * given until the server has checked it with the store.
     */
    @Serializable @SerialName("purchased")
    data class Purchased(val product: String, val token: String, val platform: String) : ClientMessage

    /** The app went out of sight (or came back), so the table may need to call them back. */
    @Serializable @SerialName("away")
    data class Away(val away: Boolean) : ClientMessage

    /** A knockout of [teams] (4, 8 or 16 pairs, by name), drawn in the order given. */
    @Serializable @SerialName("createTournament")
    data class CreateTournament(val name: String, val teams: List<String>) : ClientMessage

    @Serializable @SerialName("tournament")
    data class AskTournament(val id: String) : ClientMessage

    /** Opens (or joins) the room a tournament match is played in. */
    @Serializable @SerialName("playTournamentMatch")
    data class PlayTournamentMatch(val id: String, val round: Int, val index: Int) : ClientMessage

    /** The organiser settles a match by hand. */
    @Serializable @SerialName("tournamentWinner")
    data class SetTournamentWinner(val id: String, val round: Int, val index: Int, val team: Int) : ClientMessage

    /** The ranking. */
    @Serializable @SerialName("leaderboard")
    data object AskLeaderboard : ClientMessage

    /** One match from the books, game by game. */
    @Serializable @SerialName("match")
    data class AskMatch(val matchId: String) : ClientMessage

    /** The games being played that anyone may watch. */
    @Serializable @SerialName("liveGames")
    data object ListLiveGames : ClientMessage

    /** This player's record from the server's books: totals and their latest matches. */
    @Serializable @SerialName("myRecord")
    data object MyRecord : ClientMessage

    /** The day's page again, any time: the run of days as it stands, answered with [ServerMessage.Daily]. */
    @Serializable @SerialName("askDaily")
    data object AskDaily : ClientMessage

    /** Missions, chest, league, road and pass as they stand, answered with [ServerMessage.Progress]. */
    @Serializable @SerialName("askProgress")
    data object AskProgress : ClientMessage

    /** Takes a finished mission's dinars. */
    @Serializable @SerialName("claimMission")
    data class ClaimMission(val id: String) : ClientMessage

    /** Opens the week's chest once enough missions are done. */
    @Serializable @SerialName("claimChest")
    data object ClaimChest : ClientMessage

    /** Buys a freeze for the run of days with dinars. */
    @Serializable @SerialName("buyFreeze")
    data object BuyFreeze : ClientMessage

    /** Takes a reached step on the road of stars ([pass] false) or the season's pass. */
    @Serializable @SerialName("claimStep")
    data class ClaimStep(val at: Int, val pass: Boolean = false, val goal: String = "") : ClientMessage

    /** The player's choices for notifications: kinds, hours, a day's cap. */
    @Serializable @SerialName("notifyPrefs")
    data class SetNotify(val prefs: NotifyPrefs) : ClientMessage

    /** A rewarded ad (Google's or the game's own) was watched to its end: the dinars for it. */
    @Serializable @SerialName("adWatched")
    data object AdWatched : ClientMessage

    /** «ضاعف ربحك»: a rewarded ad watched to its end after a won match; the match's dinars again. */
    @Serializable @SerialName("doubleWin")
    data object DoubleWin : ClientMessage

    /** «بطولة الأسبوع» as it stands for this player, answered with [ServerMessage.Cup]. */
    @Serializable @SerialName("askCup")
    data object AskCup : ClientMessage

    /**
     * Signs up for the week's cup: alone (the server pairs players in the order they came), or
     * with a friend's short code ([shortCodeOf]) to play beside them.
     */
    @Serializable @SerialName("cupSignUp")
    data class CupSignUp(val partnerCode: String = "") : ClientMessage

    /** Out of the week's cup before it is drawn. */
    @Serializable @SerialName("cupLeave")
    data object CupLeave : ClientMessage
}

/** A player's short code: what friends type to add them. Six letters and digits of their id. */
fun shortCodeOf(playerId: String): String =
    playerId.uppercase().filter { it.isLetterOrDigit() }.take(6)

/**
 * The soundboard. Each one is a sound and, where it has one, a line said with it —
 * "ابلع" being what you tell somebody as you push a tile onto them.
 */
@Serializable
enum class Emote {
    GULP, DRUMROLL, SAD,
    /** "خذ": retired from the board, kept so an older phone's press still plays. */
    SLAP,
    /** "بالله ما طيغ!" */
    NO_WAY,
    /** "يلا شباب خلي نسولف" */
    CHAT,
    /** "شيل" */
    SHEEL,
    /** "سبلوش!" */
    SPLOOSH,
    /** "والله دنيييكم": retired from the board and never passed on, kept so an older phone's press is read. */
    WALLAH,
    /** "غشعنا على وجه الخير" */
    GHASHANA,
    /** "خاتلة" */
    KHATLA,
    /** "مليان مليان" */
    MALYAN,
    /** "بس قليييل" */
    BAS_QALEEL,
    /** "مخرج جيبلي النعال" */
    MUKHRIJ,
    /** "لو اطيق اقوم دقوم" */
    LAW_ATEEQ,
    /** "عفية" */
    AFYA,
    /** "وحّد المقامات" */
    MAQAMAT,

    // Faces: a picture over the seat rather than a sound. Older phones cannot read these
    // and pass over them.
    FACE_JOY, FACE_ROFL, FACE_SMIRK, FACE_COOL, FACE_THINK, FACE_EYES,
    FACE_SCREAM, FACE_CRY, FACE_STEAM, FACE_CLAP, FACE_MUSCLE, FACE_FIRE,

    // The winter stickers: a drawing over the seat with its own sound. Older phones pass over them.
    /** «طيرة ثلج»: a snowball thrown. */
    STK_SNOWBALL,
    /** «چاي حار»: tea poured. */
    STK_TEA,
    /** «بردا!»: teeth chattering. */
    STK_COLD,
    /** «سنة حلوة»: fireworks. */
    STK_FIREWORKS,
    /** «رجل الثلج»: a laugh. */
    STK_SNOWMAN,
    /** «هدية»: a present opened. */
    STK_GIFT,

    /** «فيما بعد»: on the soundboard, said in the table's voice. Older phones pass over it. */
    FEEMA_BAAD,

    // The café stickers, all year (point 25): a drawing with its own sound. Older phones pass over them.
    /** «طاخ!»: a tile slammed down. */
    STK_SLAM,
    /** «ملك الطاولة»: a crown. */
    STK_CROWN,
    /** «طارت!»: a rocket away. */
    STK_ROCKET,
    /** «حبيبي»: a heart. */
    STK_HEART,
    /** «هسّ!»: hush. */
    STK_SHH,
    /** «دنانير»: coins. */
    STK_COINS,

    // From the store (Ali, 23 Dec): new voices in the table's voice, and new café stickers. Older phones pass over them.
    /** «يا سلام!» */
    YA_SALAM,
    /** «سكّرها» */
    SAKKIRHA,
    /** «خلّي نشوف» */
    KHALLI_NSHOOF,
    /** «هاي منو لعبها؟» */
    MINU_LIABHA,
    /** «ولك شنو هذا!» */
    WALAK_SHNU,
    /** «على كيفك» */
    ALA_KEIFAK,
    /** «يلا خلّصني» */
    YALLA_KHALLISNI,
    /** «دگّيت» */
    DAGGEIT,
    /** «كعك السيد» */
    STK_KAAK,
    /** «نومي بصرة» */
    STK_NOOMI,
    /** «فنجان قهوة» */
    STK_GAHWA,
    /** «محبس» */
    STK_MIHBAS,
    /** «دگّة»: a fist on the table. */
    STK_KNOCK,
    /** «زعلان» */
    STK_ZAALAN,
    ;

    val isFace: Boolean get() = this in FACES

    val isSticker: Boolean get() = this in STICKERS || this in CAFE_STICKERS

    companion object {
        /** What the soundboard offers, in order. */
        val BOARD = listOf(GULP, NO_WAY, SHEEL, SPLOOSH, GHASHANA, KHATLA, MALYAN, BAS_QALEEL, MUKHRIJ, LAW_ATEEQ, AFYA, MAQAMAT, FEEMA_BAAD, CHAT, DRUMROLL, SAD) + NEW_VOICES

        /** The store's new voices (bought, never free). */
        val NEW_VOICES: List<Emote> get() = listOf(YA_SALAM, SAKKIRHA, KHALLI_NSHOOF, MINU_LIABHA, WALAK_SHNU, ALA_KEIFAK, YALLA_KHALLISNI, DAGGEIT)

        /** The store's new café stickers (bought, never free). */
        val NEW_STICKERS: List<Emote> get() = listOf(STK_KAAK, STK_NOOMI, STK_GAHWA, STK_MIHBAS, STK_KNOCK, STK_ZAALAN)

        /** The faces tray, in order. */
        val FACES = listOf(
            FACE_JOY, FACE_ROFL, FACE_SMIRK, FACE_COOL, FACE_THINK, FACE_EYES,
            FACE_SCREAM, FACE_CRY, FACE_STEAM, FACE_CLAP, FACE_MUSCLE, FACE_FIRE,
        )

        /** The winter stickers, in the order the tray shows them. */
        val STICKERS = listOf(STK_SNOWBALL, STK_TEA, STK_COLD, STK_FIREWORKS, STK_SNOWMAN, STK_GIFT)

        /** The café stickers, for everybody all year (point 25). */
        val CAFE_STICKERS = listOf(STK_SLAM, STK_CROWN, STK_ROCKET, STK_HEART, STK_SHH, STK_COINS) + NEW_STICKERS
    }
}

@Serializable
enum class ErrorCode {
    ROOM_NOT_FOUND, ROOM_FULL, ROOM_ALREADY_STARTED, NOT_HOST, NOT_IN_ROOM,
    SEAT_TAKEN, INVALID_RULES, NOT_ENOUGH_PLAYERS, VERSION_MISMATCH, BAD_MESSAGE, INTERNAL,
    /** The room is locked to people invited from inside it. */
    ROOM_LOCKED,
    /** The host sent this player out of the room. */
    KICKED,
    /**
     * A well-formed message this server cannot follow: the app is newer than the server (a
     * message type, or a value such as a new sound, it does not know yet). Apps that know
     * this code keep quiet about it; older ones cannot read it and pass over it.
     */
    UNSUPPORTED,
}

@Serializable
sealed interface ServerMessage {
    @Serializable @SerialName("welcome")
    data class Welcome(val playerId: String, val version: Int = Protocol.VERSION) : ServerMessage

    @Serializable @SerialName("room")
    data class RoomUpdate(val room: RoomInfo) : ServerMessage

    @Serializable @SerialName("view")
    data class GameUpdate(val view: PlayerView) : ServerMessage

    @Serializable @SerialName("rejected")
    data class MoveRejected(val reason: Rejection, val view: PlayerView) : ServerMessage

    @Serializable @SerialName("error")
    data class Failure(val code: ErrorCode, val message: String) : ServerMessage

    /** Somebody from the list asks to come into this room; anyone inside may answer. */
    @Serializable @SerialName("joinAsked")
    data class JoinAsked(val playerId: String, val name: String, val avatar: String) : ServerMessage

    /** The answer to a request to come in: on yes, [code] is the room to join. */
    @Serializable @SerialName("joinAnswer")
    data class JoinAnswer(val yes: Boolean, val code: String?, val roomName: String, val by: String = "") : ServerMessage

    /** The developer got the problem or suggestion. */
    @Serializable @SerialName("feedbackReceived")
    data class FeedbackReceived(val ok: Boolean) : ServerMessage

    /** [ClientMessage.DeleteAccount] done (or not, when the records could not be reached). */
    @Serializable @SerialName("accountDeleted")
    data class AccountDeleted(val ok: Boolean) : ServerMessage

    /** A word from the developer to everyone with the app open. */
    @Serializable @SerialName("announcement")
    data class Announcement(val text: String) : ServerMessage

    @Serializable @SerialName("chat")
    data class ChatMessage(val seat: Int, val name: String, val text: String, val atEpochMs: Long) : ServerMessage

    @Serializable @SerialName("pong")
    data object Pong : ServerMessage

    @Serializable @SerialName("emote")
    data class EmoteShown(
        val seat: Int,
        val emote: Emote,
        /** A watcher's name when one of them sent it; [seat] is then [WATCHER_SEAT]. */
        val from: String? = null,
    ) : ServerMessage {
        companion object {
            const val WATCHER_SEAT = -1
        }
    }

    /** The players asked about in [ClientMessage.WhoIsOnline] who have the app open. */
    @Serializable @SerialName("online")
    data class Online(val playerIds: List<String>) : ServerMessage

    /** Who a short code belongs to; null [playerId] if nobody with it is online. */
    @Serializable @SerialName("found")
    data class PlayerFound(val shortCode: String, val playerId: String? = null, val name: String = "", val avatar: String = "") : ServerMessage

    /** Somebody wants you at their table. */
    @Serializable @SerialName("invited")
    data class Invited(val fromId: String, val fromName: String, val fromAvatar: String, val code: String) : ServerMessage

    /** How a "ناخذ خاوة" vote ended. [count] is the team's total after it. */
    @Serializable @SerialName("alertResult")
    data class AlertResult(val againstTeam: Int, val upheld: Boolean, val yes: Int, val needed: Int, val count: Int, val penalty: Int) : ServerMessage

    /** Whether an invite reached anyone: false when they do not have the app open. */
    @Serializable @SerialName("inviteSent")
    data class InviteSent(val playerId: String, val delivered: Boolean, val pushed: Boolean = false) : ServerMessage

    /** Somebody's own picture, sent once when either of you joins rather than with every view. */
    @Serializable @SerialName("avatar")
    data class Avatar(val playerId: String, val photo: String) : ServerMessage

    /** Somebody at the table took a screenshot: [seat] as their voice and chat carry it. */
    @Serializable @SerialName("screenshot")
    data class ScreenshotTaken(val seat: Int, val name: String) : ServerMessage

    /** A line the whole table sees for a moment, such as «علي دخل بدل البوت». */
    @Serializable @SerialName("tableNote")
    data class TableNote(val text: String) : ServerMessage

    /**
     * A newer app is out: [url] downloads it. [required] when this one is too old to keep
     * playing with the rest.
     */
    @Serializable @SerialName("update")
    data class UpdateAvailable(val versionCode: Int, val versionName: String, val url: String, val required: Boolean = false) : ServerMessage

    /**
     * The first time today this player opened the app: how many days running they have
     * come, the cups won so far (one for every seven days running), and whether this
     * visit won one.
     */
    /** The server has these matches against the bots (by [SoloGame.startedAt]); the phone can forget them. */
    @Serializable @SerialName("soloSaved")
    data class SoloSaved(val startedAt: List<Long>) : ServerMessage

    /** The developer's switches for this app: ads, how things open, asking for a rating. */
    /** The picture of one of the game's own ads: JPEG or PNG in base64; empty when there is none. */
    @Serializable @SerialName("houseAdPicture")
    data class HouseAdPicture(val id: String, val picture: String) : ServerMessage

    /** A player's public profile; null where there is no such player or no books. */
    /**
     * «العب ويا ناس» is not free now and the dinars do not cover [price]: the app offers an ad
     * ([ClientMessage.MatchAfterAd]) while [adsLeft] lasts, or a way to earn dinars.
     */
    @Serializable @SerialName("matchPrice")
    data class MatchPrice(val price: Int, val dinars: Int, val adsLeft: Int, val freePerDay: Int = 1, val ticketPrice: Int = 0) : ServerMessage

    @Serializable @SerialName("profile")
    data class Profile(val profile: PublicProfile?) : ServerMessage

    /**
     * Whether [name] is free: [problem] says why it cannot be anybody's ("" if it can), and
     * [suggestions] are free names close to it when it is taken.
     */
    @Serializable @SerialName("nameCheck")
    data class NameCheck(val name: String, val free: Boolean, val problem: String = "", val suggestions: List<String> = emptyList()) : ServerMessage

    /** The answer to [ClientMessage.ClaimName]: [ok] when [name] is this player's now; else [name] stays theirs. */
    @Serializable @SerialName("nameSet")
    data class NameSet(val ok: Boolean, val name: String, val words: String = "", val suggestions: List<String> = emptyList()) : ServerMessage

    /**
     * Another player held [was] first, so this player is [now] (everything else of theirs stays);
     * the app asks them once to keep [now] or pick another. Sent after hello until they choose.
     */
    @Serializable @SerialName("nameTaken")
    data class NameTaken(val was: String, val now: String, val suggestions: List<String> = emptyList()) : ServerMessage

    /**
     * How a like, a gift or a frame went: [what] is "like", "gift" or "frame", [ok] whether it
     * went, [why] a short reason in words when it did not ("today", "limit", "dinars", "locked").
     */
    @Serializable @SerialName("profileAnswer")
    data class ProfileAnswer(val what: String, val ok: Boolean, val why: String = "", val playerId: String = "") : ServerMessage

    @Serializable @SerialName("insight")
    data class Insight(val answer: InsightAnswer) : ServerMessage

    @Serializable @SerialName("config")
    data class Config(val config: AppConfig) : ServerMessage

    /**
     * The player's dinars, and what they have opened with them; with [opened] new when it
     * answers an Unlock, and [note] when there is something to say (a friend played, too few dinars).
     */
    @Serializable @SerialName("wallet")
    data class Wallet(val dinars: Int, val opened: List<String> = emptyList(), val note: String = "") : ServerMessage

    /** The answer to [ClientMessage.UseInvite]: whose code it was, or why it did not go. */
    @Serializable @SerialName("inviteAnswer")
    data class InviteAnswer(val ok: Boolean, val words: String) : ServerMessage

    @Serializable @SerialName("daily")
    data class Daily(
        val streak: Int,
        val cups: Int,
        val newCup: Boolean = false,
        /** The longest run this player ever had. */
        val best: Int = 0,
        /** The players with the longest runs going now, for the day's page (Streaks). */
        val top: List<StreakRow> = emptyList(),
        /** Dinars given for today's visit (0 when already taken or only looked at again). */
        val dinars: Int = 0,
        /** Freezes used up to keep the run over missed days, and the ones left. */
        val froze: Int = 0,
        val freezes: Int = 0,
        /** Tomorrow's dinars, to come back for. */
        val tomorrow: Int = 0,
    ) : ServerMessage

    /** Where this player stands: missions, chest, freezes, league, road and pass; [note] said once. */
    @Serializable @SerialName("progress")
    data class Progress(val view: ProgressView, val note: String = "") : ServerMessage

    /**
     * The answer to [ClientMessage.SaveAccount] or [ClientMessage.SignIn]: whether it went,
     * the words to show, and on signing in, the player to be from now on.
     */
    @Serializable @SerialName("account")
    data class AccountAnswer(
        val ok: Boolean,
        val words: String,
        val email: String = "",
        val playerId: String? = null,
        val name: String? = null,
        val avatar: String? = null,
    ) : ServerMessage

    /**
     * What a phone needs to offer signing in with Google and Facebook, sent after [Welcome]
     * when the server can check them. Public values: the apps' ids and Facebook's client token.
     */
    @Serializable @SerialName("signInKeys")
    data class SignInKeys(
        val googleClientId: String = "",
        val facebookAppId: String = "",
        val facebookClientToken: String = "",
        /**
         * What Facebook's login asks for besides public_profile and email (such as
         * user_age_range), set on the server so a permission Meta has not granted the
         * app can be dropped without a new app.
         */
        val facebookPermissions: List<String> = emptyList(),
    ) : ServerMessage

    /** A sound of the café around the table, heard by everybody in the room at once (CafeScript). */
    @Serializable @SerialName("cafe")
    data class CafeSound(val name: String) : ServerMessage

    @Serializable @SerialName("liveGames")
    data class LiveGames(
        val games: List<LiveGame>,
        /** Tables being played that their players keep out of the list: only how many. */
        val hidden: Int = 0,
    ) : ServerMessage

    /** A tournament as it stands; null if there is no such tournament. */
    @Serializable @SerialName("tournament")
    data class TournamentIs(val id: String, val tournament: Tournament?) : ServerMessage

    /** The ranking; null where the server keeps no books. */
    @Serializable @SerialName("leaderboard")
    data class LeaderboardIs(val board: Leaderboard?) : ServerMessage

    /** A match from the books; null if there is no such match or no books. */
    @Serializable @SerialName("match")
    data class MatchIs(val matchId: String, val detail: MatchDetail?) : ServerMessage

    /** How a vote to change the target went. */
    @Serializable @SerialName("targetResult")
    data class TargetResult(val target: Int, val passed: Boolean) : ServerMessage

    /** The answer to [ClientMessage.MyRecord]; null where the server keeps no books. */
    @Serializable @SerialName("record")
    data class Record(val record: PlayerRecord?) : ServerMessage

    /**
     * The week's cup for this player; null when there is none (switched off, or no books).
     * [note] is said once: why a sign-up did not go, the cup cancelled, a prize won.
     */
    @Serializable @SerialName("cup")
    data class Cup(val cup: CupView?, val note: String = "", val place: Int = 0, val dinars: Int = 0) : ServerMessage
}

/** What the server's books say about one player. */
@Serializable
data class PlayerRecord(
    /** Matches played to the end, and how they went. */
    val matches: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    /** Games finished in all, and how many this player ended themselves. */
    val games: Int = 0,
    val finishes: Int = 0,
    val teeras: Int = 0,
    val firstSeenEpochMs: Long? = null,
    /** Their latest matches, newest first. */
    val recent: List<MatchSummary> = emptyList(),
    /** Their place in the ranking, once they have a ranked match. */
    val rating: Int? = null,
    val rank: Int? = null,
    /** Badges earned (first win, five teeras…), and titles held (ملك الطيرة…). */
    val badges: List<String> = emptyList(),
    val titles: List<String> = emptyList(),
)

/**
 * The ranking. A player's rating starts at [Ranking.START] and moves after each match
 * with people on both sides: more for beating a stronger pair, less for a weaker one.
 */
@Serializable
data class Leaderboard(
    val players: List<RankedPlayer>,
    val pairs: List<RankedPair>,
    val titles: List<TitleHolder> = emptyList(),
)

@Serializable
data class RankedPlayer(
    val playerId: String,
    val name: String,
    val avatar: String,
    val rating: Int,
    val matches: Int,
    val wins: Int,
)

/** Two partners and how they have done together. */
@Serializable
data class RankedPair(
    val names: List<String>,
    val avatars: List<String>,
    val matches: Int,
    val wins: Int,
)

/** One match from the books, game by game, each with its steps. */
@Serializable
data class MatchDetail(
    val id: String,
    val roomCode: String,
    val startedAtEpochMs: Long,
    /** By seat: 0 and 2 against 1 and 3. */
    val names: List<String>,
    val scores: List<Int>,
    val target: Int,
    /** Null while it is being played, or if it was left unfinished. */
    val losingTeam: Int?,
    val games: List<PlayedGame>,
)

@Serializable
data class PlayedGame(
    val gameNumber: Int,
    val end: GameEnd,
    val winnerSeat: Int?,
    /** What each team took from this game, and where the match stood after it. */
    val scored: List<Int>,
    val scores: List<Int>,
    val steps: List<GameEvent>,
)

/** One match as this player saw it. */
@Serializable
data class MatchSummary(
    val startedAtEpochMs: Long,
    val roomCode: String,
    /** Null while it is still being played, or if it was left unfinished. */
    val won: Boolean?,
    val partner: String,
    val opponents: List<String>,
    val ourScore: Int,
    val theirScore: Int,
    val games: Int,
    /** For opening it game by game. */
    val id: String = "",
    /** Which chair this player had in it. */
    val seat: Int = 0,
)

/** A player on the day's page: how many days running they have come. */
@Serializable
data class StreakRow(val playerId: String, val name: String, val avatar: String, val streak: Int)

/**
 * One sitting at the bots on a player's own phone, for the developer's books: when, how
 * long, how many games, and how it ended ([result]: "won", "lost", or "left" before the end).
 * Scores are [myScore] for the player's team and [theirScore] for the bots across the table.
 */
@Serializable
data class SoloGame(
    val startedAt: Long,
    val endedAt: Long,
    val games: Int = 0,
    val result: String = "left",
    val myScore: Int = 0,
    val theirScore: Int = 0,
    val difficulty: String = "",
    val target: Int = 0,
    /** What the player did at those games, counted on the phone («تحليل لعبك»); newer apps send it. */
    val insight: InsightCounts? = null,
)

/** Why a player can be reported, by key, with what the app shows. */
val REPORT_REASONS: List<Pair<String, String>> = listOf(
    "abuse" to "سب أو شتم أو تهديد",
    "cheat" to "غش أو تلاعب باللعب",
    "name" to "اسم أو صورة مسيئة",
    "spam" to "إزعاج أو إعلانات",
    "other" to "شي ثاني",
)

/** How a thing in the game opens: by watching an ad, or with dinars. */
object UnlockMode {
    const val AD = "ad"
    const val DINAR = "dinar"
}

/**
 * What the developer set for every app, from the admin page: sent on hello. Ads are off until
 * they are switched on; the ad units are Google's test units until real ones are typed in.
 */
@Serializable
data class AppConfig(
    /** AdMob at all: off, the game shows only its own ads. */
    val adsOn: Boolean = false,
    /** The game's own ads (another app of the developer's, inviting friends) between games. */
    val houseAdsOn: Boolean = true,
    val androidRewarded: String = TestAds.ANDROID_REWARDED,
    val androidInterstitial: String = TestAds.ANDROID_INTERSTITIAL,
    val iosRewarded: String = TestAds.IOS_REWARDED,
    val iosInterstitial: String = TestAds.IOS_INTERSTITIAL,
    /** How each thing opens ([UnlockMode]), by name ("WINTER"); missing is by ad. */
    val unlock: Map<String, String> = emptyMap(),
    /** Its price in dinars, when it opens with dinars. */
    val price: Map<String, Int> = emptyMap(),
    /** Ask for a rating after every this many matches played to the end; 0 never asks. */
    val reviewEvery: Int = 3,
    /** The store: dinar packs and «بلا إعلانات». Off until the stores are set up. */
    val purchasesOn: Boolean = false,
    /** Send Android updates to Google Play, not the download page. */
    val forcePlay: Boolean = false,
    /** Dinars for the one who invited, once the friend has played a game. */
    val inviteReward: Int = 200,
    /** «العب ويا ناس»: how long a table waits for people before bots take the empty chairs. */
    val matchWaitSeconds: Int = 20,
    /** «العب ويا ناس» seats people of a like level (by cups) together; off: everyone together. */
    val matchByLevel: Boolean = false,
    /** The day's dinars, missions, chest, freezes, league, road and pass. */
    val economy: Economy = Economy(),
    /** The call to become a store tester, and the move to the store's own version (Remote.kt). */
    val testers: TesterCall = TesterCall(),
    val storeMove: StoreMove = StoreMove(),
    /** The game's own ads and how all ads are placed (points 15 to 17). */
    val houseAds: List<HouseAd> = DEFAULT_HOUSE_ADS,
    /** Which of the game's own designs [houseAds] already has ([HOUSE_ADS_VERSION]); 0 on lists saved before item 26. */
    val houseAdsVersion: Int = 0,
    val adRules: AdRules = AdRules(),
    /** This version's additions, each of which the page can switch off. */
    val features: Features = Features(),
    val minBuilds: MinBuilds = MinBuilds(),
    val gifts: GiftRules = GiftRules(),
    /** «بطولة الأسبوع»: its day, hour, size and prizes (Remote.kt); on and off is [Features.weeklyCup]. */
    val weeklyCup: WeeklyCup = WeeklyCup(),
    /** The cup ceremony after a match (item 29). */
    val celebration: Celebration = Celebration(),
    /** How the table shows the players and the bones until a player picks their own (TableViews). */
    val tableView: String = TableViews.ROW,
    /**
     * The view a tablet or a computer starts with (a screen 600 dp or more on its short side);
     * empty: the same as [tableView]. A player's own pick still wins (item 23).
     */
    val tableViewBig: String = "",
    /**
     * The old table (D) runs straight until a bone would be smaller than the table's short side
     * over this many, then its rows bend round as in the other views, so a long game stays
     * readable on a phone. 0: it never bends, the old table exactly as it was (item 23).
     */
    val oldBendUnits: Int = TableViews.OLD_BEND_UNITS,
    /** The words of the notifications and calls, by key (Words.kt); missing keys keep the game's own. */
    val words: Map<String, String> = emptyMap(),
    /** The hours and the day's cap for players who have not set their own (Engagement.kt). */
    val notifyDefault: NotifyDefault = NotifyDefault(),
    /** One name, one player (Names.kt). */
    val names: NameRules = NameRules(),
    /** The store: prices, what a newcomer starts with, the locks (Store.kt). */
    val store: StoreRules = StoreRules(),
    /**
     * The developer's own phones, by player id or the six-letter code on the profile page: they
     * always get Google's test ads, even once the real units are in, so tapping them never
     * breaks AdMob's rules (Ali, 25 Dec).
     */
    val adTesters: List<String> = emptyList(),
    /** What the new version brought, shown once after an update, page by page (item 7). */
    val updateTour: UpdateTour = UpdateTour(),
    /** The home-screen widget and the icon (item 28): its looks, hours, reward and extras. */
    val widget: WidgetRules = WidgetRules(),
    /** Teera's own social media pages on the profile page (Social.kt, item 30). */
    val social: Social = Social(),
) {
    /** Whether [playerId] is one of [adTesters]. */
    fun isAdTester(playerId: String): Boolean {
        if (playerId.isBlank() || adTesters.isEmpty()) return false
        val code = shortCodeOf(playerId)
        return adTesters.any { it.equals(playerId, ignoreCase = true) || it.equals(code, ignoreCase = true) }
    }

    /** These switches with Google's test units in place of the real ones (for [adTesters]). */
    fun withTestUnits(): AppConfig = copy(
        androidRewarded = TestAds.ANDROID_REWARDED,
        androidInterstitial = TestAds.ANDROID_INTERSTITIAL,
        iosRewarded = TestAds.IOS_REWARDED,
        iosInterstitial = TestAds.IOS_INTERSTITIAL,
    )

    // Looks are bought with dinars (earned by ads, missions and the day's visit); one may be
    // set to open with a single ad from the admin page instead.
    fun unlockOf(item: String): String = unlock[item] ?: UnlockMode.DINAR
    fun priceOf(item: String): Int = price[item] ?: DEFAULT_LOOK_PRICE
}

/** A look's price when the developer set none: about two and a half rewarded ads. */
const val DEFAULT_LOOK_PRICE = 250

/**
 * Google's own test ad units, which show sample ads and never pay (developers.google.com/admob):
 * safe to tap while the game is being built.
 */
object TestAds {
    const val ANDROID_APP = "ca-app-pub-3940256099942544~3347511713"
    const val ANDROID_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    const val ANDROID_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val IOS_APP = "ca-app-pub-3940256099942544~1458002511"
    const val IOS_REWARDED = "ca-app-pub-3940256099942544/1712485313"
    const val IOS_INTERSTITIAL = "ca-app-pub-3940256099942544/4411468910"

    /** Google's test publisher: a unit or app id with it shows sample ads that never pay. */
    const val PUBLISHER = "3940256099942544"

    fun isTest(id: String): Boolean = PUBLISHER in id
}

/**
 * The developer's own AdMob ids (Ali, 20 Dec 2026; the order banner, between games, reward
 * confirmed by him). The app ids go into the store builds (app/build.gradle.kts for Android,
 * the Release setting ADMOB_APP_ID in ios/Teera.xcodeproj for the iPhone), because AdMob reads
 * them from the app, never from the server. The units are typed on the admin page («حط الأرقام
 * الحقيقية» on the ads page fills them in) only at the store release; until then Google's test
 * units. No banner place in the game yet, so the banner units wait. AdsIdsTest keeps these,
 * the Android build and the admin page the same.
 */
object RealAds {
    const val ANDROID_APP = "ca-app-pub-8409808508228842~9043856588"
    const val ANDROID_BANNER = "ca-app-pub-8409808508228842/6034549864"
    const val ANDROID_INTERSTITIAL = "ca-app-pub-8409808508228842/3272655158"
    const val ANDROID_REWARDED = "ca-app-pub-8409808508228842/3081083468"
    const val IOS_APP = "ca-app-pub-8409808508228842~4711051879"
    const val IOS_BANNER = "ca-app-pub-8409808508228842/6338315540"
    const val IOS_INTERSTITIAL = "ca-app-pub-8409808508228842/8458725190"
    const val IOS_REWARDED = "ca-app-pub-8409808508228842/8030671167"

    /** For app-ads.txt: the publisher id without its ca-app- part. */
    const val PUBLISHER = "pub-8409808508228842"
}

/** What the store sells; the same names in Google Play and App Store Connect. */
object Products {
    const val DINARS_SMALL = "dinars_1000"
    const val DINARS_BIG = "dinars_5000"
    const val NO_ADS = "no_ads"
    val ALL = listOf(DINARS_SMALL, DINARS_BIG, NO_ADS)

    /** Dinars a pack gives; 0 for what is not a pack. */
    fun dinarsOf(product: String): Int = when (product) {
        DINARS_SMALL -> 1000
        DINARS_BIG -> 5000
        else -> 0
    }
}

/** Item 28: the home-screen widget and the launcher icon, all set from the admin page. */
@Serializable
data class WidgetRules(
    /** The look a new widget starts in (the player can change it): cafe, felt or medallion. */
    val look: String = WidgetLooks.CAFE,
    /** Dinars given once for putting the widget on the home screen (0: nothing). */
    val reward: Int = 100,
    /** Ask on first open to add the widget; again after [askAgainDays] if they said later (0: never again). */
    val ask: Boolean = true,
    val askAgainDays: Int = 7,
    /** From this hour (Baghdad, 0-23) the run of days shows as at risk if today has no visit. */
    val eveningHour: Int = 18,
    /** The last minutes before midnight shown as «آخر ساعة» with the countdown. */
    val lastMinutes: Int = 60,
    /** How long a win, or a cup, stays on the widget (hours). */
    val winHours: Int = 3,
    /** How long a friend seen online stays on the widget (minutes). */
    val friendsMinutes: Int = 15,
    /** Which faces the widget may show (the others fall back to the plain ones). */
    val giftFace: Boolean = true,
    val friendsFace: Boolean = true,
    val winFace: Boolean = true,
    /** Extras (Ali, 26 Dec: all of them). */
    val countdown: Boolean = true,
    val badge: Boolean = true,
    val shortcuts: Boolean = true,
    val friendWidget: Boolean = true,
    val lockScreen: Boolean = true,
    /** Android only: the icon itself turns red-felt while the run of days is at risk (risky on some launchers). */
    val stateIcon: Boolean = false,
    /** The icon's seasons, latest match wins; dates as MM-DD in Baghdad time. */
    val seasons: List<IconSeason> = DEFAULT_ICON_SEASONS,
)

/** One season of the launcher icon: [icon] is one the app carries (winter, ramadan), between two dates. */
@Serializable
data class IconSeason(val icon: String, val from: String, val to: String)

object WidgetLooks {
    const val CAFE = "cafe"
    const val FELT = "felt"
    const val MEDALLION = "medallion"
    val ALL = listOf(CAFE, FELT, MEDALLION)
}

/** The icons the app carries for seasons (Android activity-alias names end with these). */
object SeasonIcons {
    const val WINTER = "winter"
    const val RAMADAN = "ramadan"
    val ALL = listOf(WINTER, RAMADAN)
}

val DEFAULT_ICON_SEASONS = listOf(
    IconSeason(SeasonIcons.WINTER, "12-01", "02-28"),
    // Ramadan 1448 and Eid al-Fitr, around 8 Feb - 12 Mar 2027 (the admin page moves it each year).
    IconSeason(SeasonIcons.RAMADAN, "02-08", "03-12"),
)

/** Which season icon is due on a Baghdad date given as MM-DD, or null for the usual icon. */
fun seasonIconOn(monthDay: String, seasons: List<IconSeason>): String? =
    seasons.lastOrNull { s ->
        s.icon in SeasonIcons.ALL && if (s.from <= s.to) monthDay in s.from..s.to else monthDay >= s.from || monthDay <= s.to
    }?.icon
