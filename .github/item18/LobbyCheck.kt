package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ComposeUIViewController
import com.teera.app.ui.LobbyScreen
import com.teera.app.ui.Talk
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.RoomInfo
import com.teera.core.Rules
import com.teera.core.Seat
import platform.UIKit.UIViewController

/**
 * Item 18 check only (copied in by .github/workflows/teera-item18-ios-lobby.yml, never shipped):
 * the friends room drawn exactly as TeeraApp draws it on the iPhone (same Scaffold, safe area
 * and wood behind), with Ali's room: host alone, three empty chairs; or a full room.
 */
fun lobbyCheckController(full: Boolean): UIViewController = ComposeUIViewController {
    val me = Seat(0, "me", "علي البصري")
    val room = if (full) RoomInfo(
        code = "KHAN", hostId = "me", rules = Rules.DEFAULT, name = "گعدة الجمعة",
        seats = listOf(me, Seat(1, "p1", "عبدالرحمن الكبيسي"), Seat(2, "bot-2", "Bot", isBot = true), Seat(3, "p3", "زهراء")),
        spectators = listOf(Seat(4, "p4", "مصطفى")),
    ) else RoomInfo(
        code = "YJW4", hostId = "me", rules = Rules.DEFAULT, name = "طاولة Ali test",
        seats = listOf(me, Seat(1, "", ""), Seat(2, "", ""), Seat(3, "", "")),
    )
    TeeraTheme(dark = true) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier.background(Brush.verticalGradient(listOf(Felt.RailTop, Felt.Rail, Felt.RailFoot))),
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                LobbyScreen(
                    room = room, myId = "me", isHost = true, offline = false,
                    onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
                    onShare = {}, talk = Talk(),
                    onKick = {}, onLock = {}, onSwap = { _, _ -> }, onRename = {},
                )
            }
        }
    }
}
