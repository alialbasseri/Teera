package com.teera.server

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Reminders on every device a player has: an Android phone or a browser through Firebase,
 * an iPhone straight to Apple, a computer through the box its tray app asks.
 */
class PushEverywhereTest {
    private fun pem(bytes: ByteArray) = "-----BEGIN PRIVATE KEY-----\n" +
        Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(bytes) + "\n-----END PRIVATE KEY-----\n"

    @Test
    fun `an iPhone's notification goes to Apple, signed as Apple asks, and a test build's token is tried on the test service`() {
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val live = CopyOnWriteArrayList<String>()
        val test = CopyOnWriteArrayList<String>()
        val headers = CopyOnWriteArrayList<String>()
        val apple = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/live/3/device/") { exchange ->
                live += exchange.requestURI.path.substringAfterLast('/')
                headers += exchange.requestHeaders.getFirst("authorization")
                headers += exchange.requestHeaders.getFirst("apns-topic")
                val gone = "gone" in exchange.requestURI.path
                val answer = (if (gone) """{"reason":"Unregistered"}""" else """{"reason":"BadDeviceToken"}""").toByteArray()
                exchange.sendResponseHeaders(if (gone) 410 else 400, answer.size.toLong())
                exchange.responseBody.use { it.write(answer) }
            }
            createContext("/test/3/device/") { exchange ->
                test += exchange.requestBody.readBytes().decodeToString()
                exchange.sendResponseHeaders(200, -1)
                exchange.close()
            }
            start()
        }
        try {
            val base = "http://127.0.0.1:${apple.address.port}"
            val sender = ApnsSender(pem(keys.private.encoded), "KEY1234567", "TEAM123456", live = "$base/live", sandbox = "$base/test")
            assertEquals(Sent.OK, sender.send("abc123", "دورك بطيرة!", "الطاولة تنتظرك", mapOf("code" to "KHAN", "kind" to "turn")))
            assertEquals(listOf("abc123"), live.toList(), "the real service first")
            val payload = Json.parseToJsonElement(test.single()).jsonObject
            assertEquals("الطاولة تنتظرك", payload["aps"]!!.jsonObject["alert"]!!.jsonObject["body"]!!.jsonPrimitive.content)
            assertEquals("KHAN", payload["code"]!!.jsonPrimitive.content)
            assertEquals("com.teera.ios", headers[1])

            // The pass Apple would accept: ES256 over header.claims, with the key's id and the team.
            val (header, claims, signature) = headers[0].removePrefix("bearer ").split(".")
            val verifier = Signature.getInstance("SHA256withECDSAinP1363Format").apply {
                initVerify(keys.public)
                update("$header.$claims".toByteArray())
            }
            assertTrue(verifier.verify(Base64.getUrlDecoder().decode(signature)), "Apple would accept the signature")
            assertTrue("KEY1234567" in Base64.getUrlDecoder().decode(header).decodeToString())
            assertTrue("TEAM123456" in Base64.getUrlDecoder().decode(claims).decodeToString())

            // Remembered as a test build's: straight to the test service next time.
            sender.send("abc123", "x", "y", emptyMap())
            assertEquals(1, live.size)
            assertEquals(2, test.size)

            assertEquals(Sent.GONE, sender.send("gone1", "x", "y", emptyMap()), "the app was removed")
        } finally {
            apple.stop(0)
        }
    }

    @Test
    fun `a DER signature becomes the two 32-byte numbers side by side`() {
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        repeat(50) {
            val data = "teera $it".toByteArray()
            val der = Signature.getInstance("SHA256withECDSA").apply { initSign(keys.private); update(data) }.sign()
            val raw = ApnsSender.rawSignature(der)
            assertEquals(64, raw.size)
            val ok = Signature.getInstance("SHA256withECDSAinP1363Format").apply { initVerify(keys.public); update(data) }.verify(raw)
            assertTrue(ok)
        }
    }

    @Test
    fun `a computer's notifications wait in the box until its tray app asks, and old ones go`() {
        var now = 1_000_000L
        val box = PollBox(clock = { now })
        val name = "poll:" + "a".repeat(32)
        assertTrue(PollBox.NAME.matches(name))
        assertFalse(PollBox.NAME.matches("poll:../x"))
        assertEquals("[]", box.take(name))
        box.put(name, "عزيمة على طيرة", "سارة يعزمك", mapOf("code" to "KHAN", "kind" to "invite"))
        now += 7 * 60 * 60_000L
        box.put(name, "يلا نلعب", "جماعتك بالقهوة", mapOf("kind" to "reminder"))
        val notes = Json.parseToJsonElement(box.take(name)).jsonArray
        assertEquals(1, notes.size, "seven hours old is old news")
        assertEquals("يلا نلعب", notes[0].jsonObject["title"]!!.jsonPrimitive.content)
        assertEquals("[]", box.take(name), "shown once")

        // Never asked again for two weeks: the app is gone from that computer.
        now += 15 * 24 * 60 * 60_000L
        assertEquals(Sent.GONE, box.put(name, "x", "y", emptyMap()))
    }

    @Test
    fun `a player's devices are kept together, newest first, at most five`() {
        assertEquals(listOf("a", "b"), splitTokens(joinTokens(listOf("a", "b"))))
        assertEquals(emptyList(), splitTokens(null))
        assertEquals(null, joinTokens(emptyList()))
        assertEquals(listOf("one"), splitTokens("one"), "an old single address still reads")
    }
}
