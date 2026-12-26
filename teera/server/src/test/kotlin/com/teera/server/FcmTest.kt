package com.teera.server

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The notification sender against a stand-in for Google: it must sign in with a token
 * Google would accept (signed with the service account's key), then send the message the
 * phone expects, and drop an address Google says is gone.
 */
class FcmTest {
    @Test
    fun `signs in with the service account and sends the notification to the phone`() {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val pem = "-----BEGIN PRIVATE KEY-----\n" +
            Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(keys.private.encoded) +
            "\n-----END PRIVATE KEY-----\n"

        val assertions = CopyOnWriteArrayList<String>()
        val sent = CopyOnWriteArrayList<String>()
        val auth = CopyOnWriteArrayList<String>()
        var gone = false
        val google = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/token") { exchange ->
                val form = exchange.requestBody.readBytes().decodeToString()
                assertions += URLDecoder.decode(form.substringAfter("assertion="), Charsets.UTF_8)
                val answer = """{"access_token":"pass-123","expires_in":3600}""".toByteArray()
                exchange.sendResponseHeaders(200, answer.size.toLong())
                exchange.responseBody.use { it.write(answer) }
            }
            createContext("/v1/projects/teera-test/messages:send") { exchange ->
                auth += exchange.requestHeaders.getFirst("Authorization")
                sent += exchange.requestBody.readBytes().decodeToString()
                val answer = (if (gone) """{"error":{"status":"NOT_FOUND","details":[{"errorCode":"UNREGISTERED"}]}}""" else "{}").toByteArray()
                exchange.sendResponseHeaders(if (gone) 404 else 200, answer.size.toLong())
                exchange.responseBody.use { it.write(answer) }
            }
            start()
        }
        try {
            val base = "http://127.0.0.1:${google.address.port}"
            val account = Json.encodeToString(
                kotlinx.serialization.json.JsonObject.serializer(),
                kotlinx.serialization.json.buildJsonObject {
                    put("type", kotlinx.serialization.json.JsonPrimitive("service_account"))
                    put("project_id", kotlinx.serialization.json.JsonPrimitive("teera-test"))
                    put("client_email", kotlinx.serialization.json.JsonPrimitive("push@teera-test.iam.gserviceaccount.com"))
                    put("private_key", kotlinx.serialization.json.JsonPrimitive(pem))
                    put("token_uri", kotlinx.serialization.json.JsonPrimitive("$base/token"))
                },
            )
            val saved = HashMap<String, String?>()
            val pusher = FcmPusher(account, object : TokenStore {
                override fun save(playerId: String, token: String?) { saved[playerId] = token }
            }, fcmBase = base)

            assertFalse(pusher.canReach("ali"))
            pusher.remember("ali", "phone-token-1")
            assertTrue(pusher.canReach("ali"))
            pusher.notify("ali", "عزيمة على طيرة", "سارة يعزمك على طاولته", mapOf("code" to "KHAN"))
            pusher.notify("ali", "دورك بطيرة!", "الطاولة تنتظرك", mapOf("code" to "KHAN"))
            pusher.flush()

            // One sign-in for both: the pass is kept until near its end.
            assertEquals(1, assertions.size)
            val (header, claims, signature) = assertions.single().split(".")
            val verifier = Signature.getInstance("SHA256withRSA").apply {
                initVerify(keys.public)
                update("$header.$claims".toByteArray())
            }
            assertTrue(verifier.verify(Base64.getUrlDecoder().decode(signature)), "Google would accept the signature")
            val claimed = Json.parseToJsonElement(Base64.getUrlDecoder().decode(claims).decodeToString()).jsonObject
            assertEquals("push@teera-test.iam.gserviceaccount.com", claimed["iss"]!!.jsonPrimitive.content)
            assertEquals("https://www.googleapis.com/auth/firebase.messaging", claimed["scope"]!!.jsonPrimitive.content)

            assertEquals(listOf("Bearer pass-123", "Bearer pass-123"), auth.toList())
            val message = Json.parseToJsonElement(sent.first()).jsonObject["message"]!!.jsonObject
            assertEquals("phone-token-1", message["token"]!!.jsonPrimitive.content)
            assertEquals("سارة يعزمك على طاولته", message["notification"]!!.jsonObject["body"]!!.jsonPrimitive.content)
            assertEquals("KHAN", message["data"]!!.jsonObject["code"]!!.jsonPrimitive.content)
            assertEquals("teera", message["android"]!!.jsonObject["notification"]!!.jsonObject["channel_id"]!!.jsonPrimitive.content)
            assertEquals("phone-token-1", saved["ali"], "kept for after a restart")

            // The app was removed: Google says so, and the address is dropped.
            gone = true
            pusher.notify("ali", "x", "y")
            pusher.flush()
            assertFalse(pusher.canReach("ali"))
            assertEquals(null, saved["ali"])

            // Several devices: a phone and a computer in the tray both hear; the iPhone waits for the Apple key.
            gone = false
            val box = PollBox()
            val everywhere = FcmPusher(account, object : TokenStore {
                override fun save(playerId: String, token: String?) { saved[playerId] = token }
            }, fcmBase = base, box = box)
            val computer = "poll:" + "b".repeat(32)
            everywhere.remember("sara", "apns:" + "c".repeat(64))
            assertFalse(everywhere.canReach("sara"), "no Apple key yet")
            everywhere.remember("sara", computer)
            everywhere.remember("sara", "phone-token-2")
            assertTrue(everywhere.canReach("sara"))
            val before = sent.size
            everywhere.notify("sara", "يلا نلعب", "جماعتك بالقهوة", mapOf("kind" to "reminder"))
            everywhere.flush()
            assertEquals(before + 1, sent.size, "one to Google, for the phone")
            assertTrue("جماعتك بالقهوة" in box.take(computer))
            assertEquals(listOf("phone-token-2", computer, "apns:" + "c".repeat(64)), splitTokens(saved["sara"]))
            val web = Json.parseToJsonElement(sent.last()).jsonObject["message"]!!.jsonObject["webpush"]!!.jsonObject
            assertEquals(WEB_PAGE, web["fcm_options"]!!.jsonObject["link"]!!.jsonPrimitive.content)

            // Item 22: the table's state goes quietly to Android phones only, never to a browser.
            val noor = FcmPusher(account, object : TokenStore {
                override fun save(playerId: String, token: String?) { saved[playerId] = token }
            }, fcmBase = base)
            noor.remember("noor", "browser-token-1")
            noor.remember("noor", "android:phone-token-3")
            noor.remember("noor", "phone-token-3")
            noor.remember("noor", "android:phone-token-3")
            noor.flush()
            assertEquals(listOf("android:phone-token-3", "browser-token-1"), splitTokens(saved["noor"]), "the same phone once")
            val beforeLive = sent.size
            noor.live("noor", com.teera.core.LiveState(com.teera.core.LiveState.MINE, us = 10, them = 4, target = 151, room = "KHAN").toMap())
            noor.flush()
            assertEquals(beforeLive + 1, sent.size, "the phone only")
            val quiet = Json.parseToJsonElement(sent.last()).jsonObject["message"]!!.jsonObject
            assertEquals("phone-token-3", quiet["token"]!!.jsonPrimitive.content, "Google gets the bare address")
            assertEquals(null, quiet["notification"], "nothing shown by the push itself")
            assertEquals("mine", quiet["data"]!!.jsonObject["live"]!!.jsonPrimitive.content)
            assertEquals("live", quiet["android"]!!.jsonObject["collapse_key"]!!.jsonPrimitive.content)
            // An ordinary notification still reaches the marked phone, by its bare address.
            noor.notify("noor", "دورك بطيرة!", "الطاولة تنتظرك", mapOf("code" to "KHAN"))
            noor.flush()
            val tokensSent = sent.takeLast(2).map { Json.parseToJsonElement(it).jsonObject["message"]!!.jsonObject["token"]!!.jsonPrimitive.content }
            assertEquals(setOf("phone-token-3", "browser-token-1"), tokensSent.toSet())
            // An iPhone's Live Activity address takes no notification.
            noor.remember("noor", "apnsla:" + "d".repeat(64))
            noor.flush()
            assertEquals("apnsla:" + "d".repeat(64), splitTokens(saved["noor"]).last())
            val beforeIos = sent.size
            noor.notify("noor", "x", "y")
            noor.flush()
            assertEquals(beforeIos + 2, sent.size, "the phone and the browser, not the Live Activity")
            // The run of days drawn as the status bar's countdown: the marked phone gets no second notification.
            val beforeStreak = sent.size
            noor.notify("noor", "سلسلتك بخطر", "ادخل قبل نص الليل", mapOf("nudge" to "streak", "liveToo" to "1"))
            noor.flush()
            assertEquals(beforeStreak + 1, sent.size, "the browser only")
        } finally {
            google.stop(0)
        }
    }
}
