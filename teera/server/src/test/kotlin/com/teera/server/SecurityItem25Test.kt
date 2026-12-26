package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.ErrorCode
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.Identities
import com.teera.room.Identity
import com.teera.room.MessageAllowance
import com.teera.room.PlayerKeys
import com.teera.room.Records
import com.teera.room.SignInGuard
import com.teera.room.StoredAccount
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private suspend fun WebSocketSession.say(message: ClientMessage) = send(Protocol.encode(message))

private suspend inline fun <reified T : ServerMessage> WebSocketSession.next(
    crossinline accept: (T) -> Boolean = { true },
): T = withTimeout(10_000) {
    while (true) {
        val frame = incoming.receive() as? Frame.Text ?: continue
        val message = Protocol.decodeServer(frame.readText())
        if (message is T && accept(message)) return@withTimeout message
    }
    error("unreachable")
}

/** Blobs and accounts kept in memory, as the books keep them. */
private class Books : Records {
    val blobs = mutableMapOf<String, String>()
    val accounts = mutableMapOf<String, Pair<String, String>>()
    override suspend fun loadBlob(key: String) = blobs[key]
    override fun saveBlob(key: String, value: String) { blobs[key] = value }
    override suspend fun saveAccount(email: String, playerId: String, secret: String): Boolean {
        val owner = accounts[email]?.first
        if (owner != null && owner != playerId) return false
        accounts[email] = playerId to secret
        return true
    }
    override suspend fun account(email: String) = accounts[email]?.let { StoredAccount(it.first, it.second, "Ali", "") }
}

private object Google : Identities {
    override val keys = ServerMessage.SignInKeys(googleClientId = "web-client")
    override suspend fun check(provider: String, token: String) =
        if (provider == "google" && token == "good-google-token-0123456789") Identity("ali@gmail.com", "Ali") else null
}

private const val PHONE_KEY = "phonekey0123456789abcdefghijklmnopqrstuv"
private const val THIEF_KEY = "thiefkey0123456789abcdefghijklmnopqrstuv"
private const val LAPTOP_KEY = "laptopkey0123456789abcdefghijklmnopqrstu"

class SecurityItem25Test {

    @Test
    fun `an id alone no longer opens a player, the first device's key keeps it`() = testApplication {
        val books = Books()
        application { gameServer(records = books) }
        val ws = createClient { install(WebSockets) }

        val phone = ws.webSocketSession("/ws")
        phone.say(ClientMessage.Hello("Ali", playerId = "ali-real-id", appVersion = 99, key = PHONE_KEY))
        assertEquals("ali-real-id", phone.next<ServerMessage.Welcome>().playerId)
        // Only the key's hash is kept, never the key.
        val kept = books.blobs["pkey:ali-real-id"].orEmpty()
        assertEquals(PlayerKeys.sha256(PHONE_KEY), kept)
        assertFalse(PHONE_KEY in books.blobs.values.joinToString())

        // The same phone again: still Ali.
        val again = ws.webSocketSession("/ws")
        again.say(ClientMessage.Hello("Ali", playerId = "ali-real-id", appVersion = 99, key = PHONE_KEY))
        assertEquals("ali-real-id", again.next<ServerMessage.Welcome>().playerId)

        // Somebody who read the id off a table, with a key of their own: a new guest, not Ali.
        val thief = ws.webSocketSession("/ws")
        thief.say(ClientMessage.Hello("Ali", playerId = "ali-real-id", appVersion = 99, key = THIEF_KEY))
        assertEquals(PlayerKeys.WRONG_KEY_WORDS, thief.next<ServerMessage.Failure>().message)
        val guest = thief.next<ServerMessage.Welcome>().playerId
        assertNotEquals("ali-real-id", guest)
        // Every connection of that device lands on the same guest.
        val thief2 = ws.webSocketSession("/ws")
        thief2.say(ClientMessage.Hello("Ali", playerId = "ali-real-id", appVersion = 99, key = THIEF_KEY))
        assertEquals(guest, thief2.next<ServerMessage.Welcome>().playerId)

        // An old app (no key) cannot be a claimed player either: it is told to update.
        val old = ws.webSocketSession("/ws")
        old.say(ClientMessage.Hello("Ali", playerId = "ali-real-id", appVersion = 99))
        val refused = old.next<ServerMessage.Failure>()
        assertEquals(ErrorCode.INTERNAL, refused.code)
        assertEquals(PlayerKeys.NEEDS_UPDATE_WORDS, refused.message)
    }

    @Test
    fun `an old app still plays as an id nobody has claimed`() = testApplication {
        application { gameServer(records = Books()) }
        val ws = createClient { install(WebSockets) }
        val old = ws.webSocketSession("/ws")
        old.say(ClientMessage.Hello("Sara", playerId = "sara-old", appVersion = 99))
        assertEquals("sara-old", old.next<ServerMessage.Welcome>().playerId)
    }

    @Test
    fun `signing in adds the device, so a second device becomes the same player`() = testApplication {
        val books = Books()
        application { gameServer(records = books, identities = Google) }
        val ws = createClient { install(WebSockets) }

        val phone = ws.webSocketSession("/ws")
        phone.say(ClientMessage.Hello("Ali", playerId = "ali-acct", appVersion = 99, key = PHONE_KEY))
        phone.next<ServerMessage.Welcome>()
        phone.say(ClientMessage.SignInWith("google", "good-google-token-0123456789"))
        assertTrue(phone.next<ServerMessage.AccountAnswer>().ok)

        // The laptop starts as its own guest, signs in, and is given Ali's id ...
        val laptop = ws.webSocketSession("/ws")
        laptop.say(ClientMessage.Hello("Ali", playerId = "laptop-guest", appVersion = 99, key = LAPTOP_KEY))
        laptop.next<ServerMessage.Welcome>()
        laptop.say(ClientMessage.SignInWith("google", "good-google-token-0123456789"))
        assertEquals("ali-acct", laptop.next<ServerMessage.AccountAnswer>().playerId)

        // ... which its key now opens, next to the phone's.
        val back = ws.webSocketSession("/ws")
        back.say(ClientMessage.Hello("Ali", playerId = "ali-acct", appVersion = 99, key = LAPTOP_KEY))
        assertEquals("ali-acct", back.next<ServerMessage.Welcome>().playerId)
        val phoneAgain = ws.webSocketSession("/ws")
        phoneAgain.say(ClientMessage.Hello("Ali", playerId = "ali-acct", appVersion = 99, key = PHONE_KEY))
        assertEquals("ali-acct", phoneAgain.next<ServerMessage.Welcome>().playerId)
    }

    @Test
    fun `the cloud lists no rooms, a phone's Wi-Fi table still does`() = testApplication {
        application { gameServer(listRooms = false) }
        val ws = createClient { install(WebSockets) }
        val host = ws.webSocketSession("/ws")
        host.say(ClientMessage.Hello("Ali", appVersion = 99))
        host.next<ServerMessage.Welcome>()
        host.say(ClientMessage.CreateRoom())
        host.next<ServerMessage.RoomUpdate>()
        assertEquals("[]", client.get("/rooms").bodyAsText())
    }

    @Test
    fun `a flood of messages is dropped and then closed`() {
        var t = 0L
        val allowance = MessageAllowance(perSecond = 10.0, burst = 20.0, dropsBeforeClose = 5, now = { t })
        repeat(20) { assertTrue(allowance.take()) }
        repeat(5) { assertFalse(allowance.take()) }
        assertTrue(allowance.flooding)
        // A normal pace never runs out.
        val calm = MessageAllowance(perSecond = 10.0, burst = 20.0, now = { t })
        repeat(1_000) { t += 200_000_000L; assertTrue(calm.take()) }
    }

    @Test
    fun `an e-mail waits after too many wrong passwords from any connection`() {
        var now = 0L
        val guard = SignInGuard(maxWrong = 3, windowMs = 1_000, now = { now })
        repeat(3) { guard.wrong("Ali@Mail.com") }
        assertTrue(guard.locked("ali@mail.com"))
        now = 2_000
        assertFalse(guard.locked("ali@mail.com"))
    }

    @Test
    fun `ids and keys are checked for shape`() = runBlocking {
        assertEquals(null, PlayerKeys.cleanId("x".repeat(65)))
        assertEquals(null, PlayerKeys.cleanId("a b"))
        assertEquals("3f2a-id_1", PlayerKeys.cleanId(" 3f2a-id_1 "))
        assertFalse(PlayerKeys.isKey("short"))
        assertTrue(PlayerKeys.isKey(PHONE_KEY))
        val keys = PlayerKeys()
        assertEquals(PlayerKeys.Verdict.CLAIMED, keys.admit("p", PHONE_KEY))
        keys.forget("p")
        assertEquals(PlayerKeys.Verdict.CLAIMED, keys.admit("p", THIEF_KEY))
    }
}
