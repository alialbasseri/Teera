package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.Identities
import com.teera.room.Identity
import com.teera.room.Records
import com.teera.room.StoredAccount
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.websocket.webSocketSession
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private suspend inline fun <reified T : ServerMessage> WebSocketSession.next(): T = withTimeout(10_000) {
    while (true) {
        val frame = incoming.receive() as? Frame.Text ?: continue
        val message = Protocol.decodeServer(frame.readText())
        if (message is T) return@withTimeout message
    }
    error("unreachable")
}

/** Accounts kept in memory, as the books keep them. */
private class KeptAccounts : Records {
    val accounts = mutableMapOf<String, Pair<String, String>>()
    override suspend fun saveAccount(email: String, playerId: String, secret: String): Boolean {
        val owner = accounts[email]?.first
        if (owner != null && owner != playerId) return false
        accounts.entries.removeIf { it.value.first == playerId && it.key != email }
        accounts[email] = playerId to secret
        return true
    }
    override suspend fun account(email: String) = accounts[email]?.let { StoredAccount(it.first, it.second, "Ali", "") }
}

/** Google vouches for "good-google-token", nobody else. */
private object FakeGoogle : Identities {
    override val keys = ServerMessage.SignInKeys(googleClientId = "web-client")
    override suspend fun check(provider: String, token: String) =
        if (provider == "google" && token == "good-google-token-0123456789") Identity("ali@gmail.com", "Ali") else null
}

class SocialSignInTest {

    @Test
    fun `Google keeps the player the first time and brings them back on another phone`() = testApplication {
        val records = KeptAccounts()
        application { gameServer(records = records, identities = FakeGoogle) }
        val ws = createClient { install(WebSockets) }

        val phone = ws.webSocketSession("/ws")
        phone.send(Protocol.encode(ClientMessage.Hello("Ali", appVersion = 99)))
        val me = phone.next<ServerMessage.Welcome>().playerId
        assertEquals("web-client", phone.next<ServerMessage.SignInKeys>().googleClientId)

        phone.send(Protocol.encode(ClientMessage.SignInWith("google", "bad-token-0123456789-xyz")))
        assertFalse(phone.next<ServerMessage.AccountAnswer>().ok)

        phone.send(Protocol.encode(ClientMessage.SignInWith("google", "good-google-token-0123456789")))
        val saved = phone.next<ServerMessage.AccountAnswer>()
        assertTrue(saved.ok)
        assertNull(saved.playerId, "this phone is already that player")
        assertEquals(me, records.accounts["ali@gmail.com"]?.first)
        assertTrue(records.accounts["ali@gmail.com"]!!.second.startsWith("social:"), "no password opens it")

        val other = ws.webSocketSession("/ws")
        other.send(Protocol.encode(ClientMessage.Hello("Someone", appVersion = 99)))
        other.next<ServerMessage.Welcome>()
        other.send(Protocol.encode(ClientMessage.SignInWith("google", "good-google-token-0123456789")))
        assertEquals(me, other.next<ServerMessage.AccountAnswer>().playerId)
    }

    @Test
    fun `a Google token made for another app, or with an unconfirmed email, is refused`() = runBlocking {
        fun answer(aud: String, verified: String) =
            """{"aud":"$aud","iss":"https://accounts.google.com","exp":"${System.currentTimeMillis() / 1000 + 600}","email":"Ali@Gmail.com","email_verified":"$verified","name":"Ali"}"""
        var body = answer("ours", "true")
        val identities = SocialIdentities(googleClientId = "ours", facebookClientToken = null, fetch = { body })
        assertEquals("ali@gmail.com", assertNotNull(identities.check("google", "t")).key)
        body = answer("theirs", "true")
        assertNull(identities.check("google", "t"))
        body = answer("ours", "false")
        assertNull(identities.check("google", "t"))
        // Without Facebook's client token in Render, Facebook is neither offered nor taken.
        assertEquals("", identities.keys.facebookAppId)
        assertNull(identities.check("facebook", "t"))
    }

    @Test
    fun `Facebook is taken only for our app, under the email when it gives one`() = runBlocking {
        var app = """{"id":"$FACEBOOK_APP_ID"}"""
        var me = """{"id":"42","name":"Ali","email":"ali@example.com"}"""
        val identities = SocialIdentities(facebookClientToken = "client", fetch = { url -> if ("/app?" in url) app else me })
        assertEquals("ali@example.com", identities.check("facebook", "t")?.key)
        me = """{"id":"42","name":"Ali"}"""
        assertEquals("facebook:42", identities.check("facebook", "t")?.key)
        app = """{"id":"999"}"""
        assertNull(identities.check("facebook", "t"))
    }

    @Test
    fun `Facebook's gender, age range and home town are kept for the admin when given, and nothing breaks without them`() = runBlocking {
        var me = """{"id":"42","name":"Ali","email":"ali@example.com","gender":"male","age_range":{"min":21},"hometown":{"id":"1","name":"Baghdad, Iraq"}}"""
        var extraRefused = false
        val identities = SocialIdentities(
            facebookClientToken = "client",
            facebookPermissions = "user_age_range, user_gender,user_hometown,BAD;one",
            fetch = { url ->
                when {
                    "/app?" in url -> """{"id":"$FACEBOOK_APP_ID"}"""
                    extraRefused && "gender" in url -> null
                    else -> me
                }
            },
        )
        assertEquals(listOf("user_age_range", "user_gender", "user_hometown"), identities.keys.facebookPermissions)
        assertEquals("ذكر · 21+ · Baghdad, Iraq", identities.check("facebook", "t")?.profile)

        me = """{"id":"42","name":"Ali","email":"ali@example.com","age_range":{"min":18,"max":20}}"""
        assertEquals("18–20", identities.check("facebook", "t")?.profile)

        // Not allowed, or Meta took the permissions away: the sign-in still works, with nothing more.
        me = """{"id":"42","name":"Ali","email":"ali@example.com"}"""
        extraRefused = true
        val plain = identities.check("facebook", "t")
        assertEquals("ali@example.com", plain?.key)
        assertEquals("", plain?.profile)
        assertEquals(emptyList(), SocialIdentities(facebookClientToken = "client").keys.facebookPermissions)
    }

    @Test
    fun `what Facebook said is kept on the account at each sign-in`() = testApplication {
        val records = object : Records {
            val profiles = mutableMapOf<String, String>()
            val kept = KeptAccounts()
            override suspend fun saveAccount(email: String, playerId: String, secret: String) = kept.saveAccount(email, playerId, secret)
            override suspend fun account(email: String) = kept.account(email)
            override fun saveProfile(email: String, profile: String) { profiles[email] = profile }
        }
        val facebook = object : Identities {
            override val keys = ServerMessage.SignInKeys(facebookAppId = "1", facebookClientToken = "c")
            override suspend fun check(provider: String, token: String) = Identity("ali@example.com", "Ali", profile = "ذكر · 21+")
        }
        application { gameServer(records = records, identities = facebook) }
        val phone = createClient { install(WebSockets) }.webSocketSession("/ws")
        phone.send(Protocol.encode(ClientMessage.Hello("Ali", appVersion = 99)))
        phone.next<ServerMessage.Welcome>()
        phone.send(Protocol.encode(ClientMessage.SignInWith("facebook", "good-facebook-token-0123456789")))
        assertTrue(phone.next<ServerMessage.AccountAnswer>().ok)
        assertEquals("ذكر · 21+", records.profiles["ali@example.com"])
    }

    @Test
    fun `Windows, the web and the iPhone sign in on the server's page and the app is told`() = testApplication {
        val records = object : Records {
            val kept = KeptAccounts()
            val log = java.util.concurrent.CopyOnWriteArrayList<com.teera.room.SignInRow>()
            override suspend fun saveAccount(email: String, playerId: String, secret: String) = kept.saveAccount(email, playerId, secret)
            override suspend fun account(email: String) = kept.account(email)
            override fun signedIn(row: com.teera.room.SignInRow) { log += row }
        }
        application { gameServer(records = records, identities = FakeGoogle) }
        val ws = createClient { install(WebSockets) }
        val key = "Kq8" + "x".repeat(30) + "Z7"

        // The page: Google's button with our client, and nothing without a proper key.
        val page = client.get("/signin?p=google&k=$key").bodyAsText()
        assertTrue("web-client" in page && "accounts.google.com/gsi/client" in page)
        assertFalse("accounts.google.com" in client.get("/signin?p=google&k=short").bodyAsText())

        val pc = ws.webSocketSession("/ws")
        pc.send(Protocol.encode(ClientMessage.Hello("Ali", appVersion = 99, platform = "windows")))
        pc.next<ServerMessage.Welcome>()
        pc.send(Protocol.encode(ClientMessage.SignInWith("browser", key)))

        val handed = client.post("/signin/hand") {
            setBody(io.ktor.http.content.TextContent("k=$key&p=google&t=good-google-token-0123456789", io.ktor.http.ContentType.Application.FormUrlEncoded))
        }
        assertEquals(io.ktor.http.HttpStatusCode.OK, handed.status)
        assertTrue(pc.next<ServerMessage.AccountAnswer>().ok)
        assertTrue(records.kept.accounts.containsKey("ali@gmail.com"))
        // On the developer's sign-in page: Google, from Windows, worked.
        val row = records.log.single()
        assertEquals("google", row.method); assertEquals("windows", row.platform); assertTrue(row.ok)

        // The same key cannot be used twice.
        val again = client.post("/signin/hand") {
            setBody(io.ktor.http.content.TextContent("k=$key&p=google&t=good-google-token-0123456789", io.ktor.http.ContentType.Application.FormUrlEncoded))
        }
        assertEquals(io.ktor.http.HttpStatusCode.BadRequest, again.status)
    }
}
