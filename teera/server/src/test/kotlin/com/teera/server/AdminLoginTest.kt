package com.teera.server

import com.teera.room.AdminAuth
import com.teera.room.Identities
import com.teera.room.Identity
import com.teera.room.PasswordHash
import com.teera.room.gameServer
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The developer's door: Google or a username, a session cookie, never a password in the address. */
class AdminLoginTest {
    private val hash = PasswordHash.make("correct horse battery", iterations = 20_000)

    private fun ApplicationTestBuilder.noRedirects() = createClient { followRedirects = false }

    private fun HttpResponse.session(): String? =
        headers.getAll(HttpHeaders.SetCookie).orEmpty().firstOrNull { it.startsWith("${AdminAuth.COOKIE}=") }
            ?.substringAfter("=")?.substringBefore(";")?.takeIf { it.isNotEmpty() }

    @Test
    fun `a password hash checks only its own password`() {
        assertTrue(PasswordHash.verify("correct horse battery", hash))
        assertFalse(PasswordHash.verify("correct horse batter", hash))
        assertFalse(PasswordHash.isHash("plain-text"))
        assertFalse("correct horse" in hash)
    }

    @Test
    fun `a username and password open a session in a secure cookie`() = testApplication {
        application { gameServer(adminKey = "oldkey123", adminAuth = AdminAuth(user = "ali", passwordHash = hash, legacyKey = "oldkey123")) }
        val client = noRedirects()
        val door = client.get("/admin").bodyAsText()
        assertTrue("name=\"user\"" in door && "name=\"key\"" !in door && "فاتحين اللعبة" !in door)
        // The old key no longer opens anything once a username is set.
        assertTrue("فاتحين اللعبة" !in client.get("/admin?key=oldkey123").bodyAsText())
        assertEquals(403, client.get("/admin/api/overview") { header("X-Admin-Key", "oldkey123") }.status.value)

        val wrong = client.submitForm("/admin/login", parameters { append("user", "ali"); append("password", "nope") })
        assertEquals(403, wrong.status.value)
        val ok = client.submitForm("/admin/login", parameters { append("user", "ali"); append("password", "correct horse battery") })
        assertEquals(302, ok.status.value)
        val cookie = ok.headers[HttpHeaders.SetCookie]!!
        assertTrue("HttpOnly" in cookie && "Secure" in cookie && "SameSite=Strict" in cookie && "Max-Age=2592000" in cookie)
        val token = assertNotNull(ok.session())

        val page = client.get("/admin") { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }.bodyAsText()
        assertTrue("فاتحين اللعبة" in page && "keywarn" !in page.substringAfter("<main>"))
        assertEquals(200, client.get("/admin/api/overview") { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }.status.value)
        val log = client.get("/admin/api/logins") { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }.bodyAsText()
        assertTrue("\"ok\":true" in log && "\"ok\":false" in log && "\"password\"" in log && "correct horse" !in log)

        val out = client.submitForm("/admin/logout", parameters {}) { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }
        assertTrue("Max-Age=0" in out.headers[HttpHeaders.SetCookie]!!)
        assertEquals(403, client.get("/admin/api/overview") { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }.status.value)
    }

    @Test
    fun `five wrong tries lock the door for a while`() = testApplication {
        application { gameServer(adminAuth = AdminAuth(user = "ali", passwordHash = hash)) }
        val client = noRedirects()
        repeat(5) { client.submitForm("/admin/login", parameters { append("user", "ali"); append("password", "guess$it") }) }
        val locked = client.submitForm("/admin/login", parameters { append("user", "ali"); append("password", "correct horse battery") })
        assertEquals(429, locked.status.value)
        assertEquals(null, locked.session())
        assertTrue("انتظر" in locked.bodyAsText())
    }

    @Test
    fun `Google opens the door only for the listed emails`() = testApplication {
        val google = object : Identities {
            override val keys = com.teera.core.ServerMessage.SignInKeys(googleClientId = "client-id")
            override suspend fun check(provider: String, token: String) =
                if (provider == "google") Identity(key = token.substringBefore('|')) else null
        }
        application { gameServer(identities = google, adminAuth = AdminAuth(emails = "Ali@Example.com, other@example.com")) }
        val client = noRedirects()
        assertTrue("g_id_signin" in client.get("/admin").bodyAsText())
        val stranger = client.submitForm("/admin/login/google", parameters { append("credential", "someone@example.com|xxxxxxxxxxxxxxxxxxxx") })
        assertEquals(403, stranger.status.value)
        val ali = client.submitForm("/admin/login/google", parameters { append("credential", "ali@example.com|xxxxxxxxxxxxxxxxxxxx") })
        assertEquals(302, ali.status.value)
        assertNotNull(ali.session())
    }

    @Test
    fun `with nothing set up the old key still works, leaves a session and warns in red`() = testApplication {
        application { gameServer(adminKey = "secret123") }
        val client = noRedirects()
        val page = client.get("/admin?key=secret123")
        assertTrue("فاتحين اللعبة" in page.bodyAsText() && "ADMIN_EMAILS" in page.bodyAsText())
        val token = assertNotNull(page.session())
        assertEquals(200, client.get("/admin/api/overview") { header(HttpHeaders.Cookie, "${AdminAuth.COOKIE}=$token") }.status.value)
        // The door's own form posts the key instead of putting it in the address.
        assertEquals(302, client.submitForm("/admin/login", parameters { append("key", "secret123") }).status.value)
    }
}
