package com.teera.app.net

import com.teera.core.ClientMessage
import com.teera.core.Emote
import com.teera.core.GameEvent
import com.teera.core.teamOf
import com.teera.core.Room
import com.teera.core.Rules
import com.teera.core.ServerMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * A table hosted inside the app, for playing bots on a plane or with no signal.
 *
 * It drives the same [Room] the server does, so a rule that holds online holds offline.
 */
class LocalGameClient(
    private val scope: CoroutineScope,
    private val playerId: String,
    private val playerName: String,
    rules: Rules = Rules.DEFAULT,
    private val botThinkMillis: Long = 1_500L,
    private val avatar: String = "",
) : GameClient {

    private val room = Room(code = "SOLO", hostId = playerId, rules = rules)

    /** «تحليل لعبك»: what the player does at this table, counted here and sent with the match. */
    private val insight = com.teera.core.InsightTracker(playerId) { com.teera.app.nowMillis() }

    /** The counts since the last call; the view model adds them to the match it keeps. */
    fun drainInsight(): com.teera.core.InsightCounts { insight.take(room.takeHappenings()); return insight.drain() }

    // Replays, because the first messages are emitted while the screen is still
    // subscribing and a dropped deal would leave the table blank.
    private val events = MutableSharedFlow<ServerMessage>(
        replay = 32,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val incoming: Flow<ServerMessage> = events.asSharedFlow()

    private var ticker: Job? = null

    init {
        events.tryEmit(ServerMessage.Welcome(playerId))
        publish(room.join(playerId, playerName, avatar))
        ticker = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                if (room.awaitingBot()) {
                    // A little longer some turns than others, the way a person thinks.
                    delay(if (botThinkMillis > 0) botThinkMillis + kotlin.random.Random.nextLong(700) else 0)
                    publish(room.stepBot())
                    banter()
                } else {
                    publish(room.expireTurnIfDue())
                }
            }
        }
    }

    override fun send(message: ClientMessage) {
        val output = when (message) {
            is ClientMessage.SetRules -> room.setRules(playerId, message.rules)
            is ClientMessage.SetBot -> room.setBot(playerId, message.seat, message.enabled, message.difficulty)
            is ClientMessage.Ready -> room.setReady(playerId, message.ready)
            is ClientMessage.TakeSeat -> room.takeSeat(playerId, message.seat)
            ClientMessage.StartMatch -> room.start(playerId)
            is ClientMessage.MakeMove -> room.move(playerId, message.move)
            ClientMessage.NextGame -> room.nextGame(playerId)
            is ClientMessage.Chat -> room.chat(playerId, message.text)
                ?.let { Room.Output(direct = listOf(playerId to it)) } ?: Room.Output.NOTHING
            ClientMessage.LeaveRoom -> room.leave(playerId)
            ClientMessage.Ping -> Room.Output(direct = listOf(playerId to ServerMessage.Pong))
            is ClientMessage.SendEmote -> room.emote(playerId, message.emote).also { if (it != Room.Output.NOTHING) insight.emote(message.emote.name) }
            ClientMessage.RaiseAlert -> room.raiseAlert(playerId)
            is ClientMessage.ShowHand -> room.showHand(playerId, message.shown)
            is ClientMessage.Watch -> room.watch(playerId, message.seat)
            is ClientMessage.VoteAlert -> room.voteAlert(playerId, message.yes)
            is ClientMessage.StandIn -> room.standIn(playerId, message.seat)
            is ClientMessage.ProposeTarget -> room.proposeTarget(playerId, message.target)
            ClientMessage.ScreenCaptured -> Room.Output.NOTHING
            is ClientMessage.VoteTarget -> room.voteTarget(playerId, message.yes)
            is ClientMessage.Hello, is ClientMessage.CreateRoom, is ClientMessage.JoinRoom -> Room.Output.ROOM
            is ClientMessage.SetListed -> room.setListed(playerId, message.listed)
            is ClientMessage.Away -> Room.Output.NOTHING
            is ClientMessage.Kick -> room.kick(playerId, message.playerId)
            is ClientMessage.LetBack -> room.letBack(playerId, message.playerId)
            is ClientMessage.Swap -> room.swap(playerId, message.seated, message.watcher)
            ClientMessage.BackToLobby -> room.backToLobby(playerId)
            is ClientMessage.RenameRoom -> room.rename(playerId, message.name)
            is ClientMessage.MicState -> room.setMic(playerId, message.on)
            is ClientMessage.SetLocked -> room.setLocked(playerId, message.locked)
            // Friends and invitations live on the internet server, not at a table of bots.
            is ClientMessage.WhoIsOnline, is ClientMessage.FindPlayer, is ClientMessage.Invite,
            ClientMessage.MyRecord, ClientMessage.AskDaily, ClientMessage.ListLiveGames, ClientMessage.AskLeaderboard,
            is ClientMessage.AskMatch, is ClientMessage.PushToken, is ClientMessage.Reminders, is ClientMessage.PlayingSolo, is ClientMessage.SoloGames, is ClientMessage.AdSeen, is ClientMessage.Tapped, is ClientMessage.AskHouseAd, is ClientMessage.AskProfile, is ClientMessage.CheckName, is ClientMessage.ClaimName, is ClientMessage.Like, is ClientMessage.Gift, is ClientMessage.GiftItem, is ClientMessage.SetFrame, is ClientMessage.BuyFrame, is ClientMessage.Unlock, is ClientMessage.UseInvite, is ClientMessage.Purchased, ClientMessage.FindMatch, ClientMessage.MatchAfterAd, ClientMessage.PayMatch, is ClientMessage.AppEvent, is ClientMessage.SaveAccount, is ClientMessage.SignIn, is ClientMessage.SignInWith, is ClientMessage.CreateTournament,
            is ClientMessage.AskTournament, is ClientMessage.PlayTournamentMatch, is ClientMessage.SetTournamentWinner,
            is ClientMessage.Feedback, is ClientMessage.AskToJoin, is ClientMessage.AnswerJoin,
            is ClientMessage.ReportPlayer, ClientMessage.DeleteAccount, ClientMessage.AskProgress, is ClientMessage.ClaimMission,
            ClientMessage.ClaimChest, ClientMessage.BuyFreeze, is ClientMessage.ClaimStep, ClientMessage.AdWatched, ClientMessage.DoubleWin, is ClientMessage.SetNotify,
            ClientMessage.AskCup, is ClientMessage.CupSignUp, ClientMessage.CupLeave, ClientMessage.AskInsight, is ClientMessage.WidgetAdded -> Room.Output.NOTHING
        }
        publish(output)
    }

    /** Bots talk too (Room.botBanter), the same here as in a room on the server. */
    private fun banter() = publish(room.botBanter())

    override fun close() {
        ticker?.cancel()
        ticker = null
    }

    private fun publish(output: Room.Output) {
        if (output == Room.Output.NOTHING) return
        output.direct.forEach { (_, message) -> events.tryEmit(message) }
        if (output.roomChanged) events.tryEmit(ServerMessage.RoomUpdate(room.info()))
        if (output.viewChanged) {
            room.viewFor(playerId)?.let { events.tryEmit(ServerMessage.GameUpdate(it)) }
        }
    }

    private companion object {
        const val TICK_MS = 120L
    }
}
