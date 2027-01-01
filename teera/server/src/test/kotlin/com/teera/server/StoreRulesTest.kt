package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.FeedbackItem
import com.teera.room.Records
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.h2.jdbcx.JdbcDataSource

private suspend inline fun <reified T : ServerMessage> WebSocketSession.next(): T = withTimeout(10_000) {
    while (true) {
        val frame = incoming.receive() as? Frame.Text ?: continue
        val message = Protocol.decodeServer(frame.readText())
        if (message is T) return@withTimeout message
    }
    error("unreachable")
}

/** What the stores ask of a game where people meet: deleting oneself, reporting others, Apple's sign-in. */
class StoreRulesTest {

    private fun h2(): SqlRecords = SqlRecords(
        JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") },
    )

    @Test
    fun `deleting a player takes their account, sign-ins, days and reports, and leaves others' matches nameless`() = runBlocking {
        val records = h2()
        val me = "ali-" + UUID.randomUUID()
        records.playerSeen(me, "Ali", "p:1", 34, "Pixel")
        assertTrue(records.saveAccount("ali@example.com", me, "social:google"))
        records.saveFeedback(FeedbackItem("f1", me, "Ali", "idea", "more cups", 34, atEpochMs = 1))
        records.saveFeedback(FeedbackItem("f2", "other", "Omar", "player", "سب", 34, atEpochMs = 2, about = me, aboutName = "Ali"))
        records.dailyVisit(me)
        records.flush()

        assertTrue(records.deletePlayer(me))

        assertNull(records.account("ali@example.com"))
        assertTrue(records.players().none { it.id == me })
        val left = records.feedback()
        assertEquals(listOf("f2"), left.map { it.id }, "their own reports go, others' about them stay")
        assertEquals("", left.single().about)
        assertEquals("", left.single().aboutName)
    }

    /** Feedback kept in memory, to see what a report turned into. */
    private class Kept : Records {
        val items = mutableListOf<FeedbackItem>()
        val deleted = mutableListOf<String>()
        override fun saveFeedback(item: FeedbackItem, image: ByteArray?) { items += item }
        override suspend fun deletePlayer(playerId: String): Boolean { deleted += playerId; return true }
    }

    @Test
    fun `a report reaches the developer's list naming who it is about, and deleting answers the phone`() = testApplication {
        val records = Kept()
        application { gameServer(records = records) }
        val ws = createClient { install(WebSockets) }
        val phone = ws.webSocketSession("/ws")
        phone.send(Protocol.encode(ClientMessage.Hello("Ali", appVersion = 99)))
        val me = phone.next<ServerMessage.Welcome>().playerId

        phone.send(Protocol.encode(ClientMessage.ReportPlayer("omar-1", "Omar", "abuse", "  يسب  ", "ABCD")))
        assertTrue(phone.next<ServerMessage.FeedbackReceived>().ok)
        val report = records.items.single()
        assertEquals("player", report.kind)
        assertEquals("omar-1", report.about)
        assertEquals("Omar", report.aboutName)
        assertEquals(me, report.playerId)
        assertTrue(report.text.startsWith("سب أو شتم") && report.text.endsWith("يسب"), report.text)

        // Nobody reports themselves.
        phone.send(Protocol.encode(ClientMessage.ReportPlayer(me, "Ali", "abuse")))
        assertEquals(false, phone.next<ServerMessage.FeedbackReceived>().ok)

        phone.send(Protocol.encode(ClientMessage.DeleteAccount))
        assertTrue(phone.next<ServerMessage.AccountDeleted>().ok)
        assertEquals(listOf(me), records.deleted)
    }

    @Test
    fun `an Apple token is taken only when Apple signed it for our app and it has not expired`() = runBlocking {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.genKeyPair()
        val pub = pair.public as RSAPublicKey
        fun b64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        fun unsigned(n: java.math.BigInteger) = n.toByteArray().let { if (it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        val jwks = """{"keys":[{"kty":"RSA","kid":"K1","alg":"RS256","n":"${b64(unsigned(pub.modulus))}","e":"${b64(unsigned(pub.publicExponent))}"}]}"""
        fun token(aud: String = APPLE_BUNDLE_ID, exp: Long = System.currentTimeMillis() / 1000 + 600, email: String? = "x@privaterelay.appleid.com", kid: String = "K1"): String {
            val head = b64("""{"alg":"RS256","kid":"$kid"}""".toByteArray())
            val mail = if (email == null) "" else ""","email":"$email","email_verified":"true""""
            val body = b64("""{"iss":"https://appleid.apple.com","aud":"$aud","exp":$exp,"sub":"001234.abc"$mail}""".toByteArray())
            val sig = Signature.getInstance("SHA256withRSA").apply { initSign(pair.private); update("$head.$body".toByteArray()) }.sign()
            return "$head.$body.${b64(sig)}"
        }
        val identities = SocialIdentities(facebookClientToken = null, fetch = { url -> if ("appleid.apple.com/auth/keys" in url) jwks else null })

        assertEquals("x@privaterelay.appleid.com", assertNotNull(identities.check("apple", token())).key)
        assertEquals("apple:001234.abc", assertNotNull(identities.check("apple", token(email = null))).key)
        assertNull(identities.check("apple", token(aud = "com.someone.else")))
        assertNull(identities.check("apple", token(exp = 1)))
        assertNull(identities.check("apple", token(kid = "nobody")))
        // Changed after Apple signed it.
        val good = token().split('.')
        val forged = good[0] + "." + b64("""{"iss":"https://appleid.apple.com","aud":"$APPLE_BUNDLE_ID","exp":9999999999,"sub":"someone"}""".toByteArray()) + "." + good[2]
        assertNull(identities.check("apple", forged))
    }
}
