package com.teera.room

import com.teera.core.ServerMessage
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Google and Facebook sign-in where the game has no sign-in of its own: Windows, the web game
 * and the iPhone. The app makes a long random key, opens `/signin?p=google&k=KEY` in the
 * browser, and tells the server over its connection that it waits on KEY. The page signs in
 * with Google's or Facebook's own button and hands the token here with the key; the waiting
 * connection checks it exactly as a phone's (SocialIdentities). The key is only ever known to
 * the app and the page it opened.
 */
object BrowserSignIn {
    private class Wait(val at: Long, val handed: CompletableDeferred<Pair<String, String>> = CompletableDeferred())

    private val waits = ConcurrentHashMap<String, Wait>()

    /** How long a page has to hand its token over after the app opened it. */
    const val WAIT_MS = 5 * 60_000L

    fun validKey(key: String) = key.length in 24..64 && key.all { it.isLetterOrDigit() }

    private fun waitFor(key: String): Wait {
        val now = System.currentTimeMillis()
        waits.entries.removeIf { now - it.value.at > 2 * WAIT_MS }
        return waits.computeIfAbsent(key) { Wait(now) }
    }

    /**
     * The provider and token handed over under [key], or null after [timeoutMs]. A connection
     * that dropped and came back can wait on the same key again.
     */
    suspend fun await(key: String, timeoutMs: Long = WAIT_MS): Pair<String, String>? {
        val wait = waitFor(key)
        // Kept once handed (until swept), so the same key cannot be handed a second token.
        return withTimeoutOrNull(timeoutMs) { wait.handed.await() }
    }

    /** The page's token for [key]; false when the key or what came with it is not one. */
    fun hand(key: String, provider: String, token: String): Boolean {
        if (!validKey(key) || provider !in setOf("google", "facebook") || token.length !in 20..8192) return false
        return waitFor(key).handed.complete(provider to token)
    }
}

/** The page the browser opens, and where it hands the token. */
fun Route.browserSignIn(keys: () -> ServerMessage.SignInKeys?) {
    get("/signin") {
        val key = call.request.queryParameters["k"].orEmpty()
        val provider = call.request.queryParameters["p"].orEmpty()
        val signIn = keys()
        val page = when {
            !BrowserSignIn.validKey(key) || signIn == null -> signInPage(null, "", "الرابط ناقص. ارجع للعبة ودوس الزر مرة ثانية")
            provider == "google" && signIn.googleClientId.isNotBlank() -> signInPage(provider, key, null, signIn)
            provider == "facebook" && signIn.facebookAppId.isNotBlank() -> signInPage(provider, key, null, signIn)
            else -> signInPage(null, "", "هذا الدخول مو متوفر هسه")
        }
        call.response.headers.append("Cache-Control", "no-store")
        call.response.headers.append("Referrer-Policy", "no-referrer")
        call.respondText(page, ContentType.Text.Html)
    }
    post("/signin/hand") {
        val form = call.receiveParameters()
        val ok = BrowserSignIn.hand(form["k"].orEmpty(), form["p"].orEmpty(), form["t"].orEmpty())
        call.respondText(if (ok) "ok" else "no", status = if (ok) HttpStatusCode.OK else HttpStatusCode.BadRequest)
    }
}

private fun js(text: String) = text.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\x3c")

private fun signInPage(provider: String?, key: String, problem: String?, keys: ServerMessage.SignInKeys? = null): String {
    val body = when {
        problem != null -> "<p class=\"note\">$problem</p>"
        provider == "google" -> """
<p>اختار حساب Google مالتك:</p>
<div id="g_id_onload" data-client_id="${keys!!.googleClientId}" data-callback="onGoogle" data-auto_prompt="false" data-ux_mode="popup"></div>
<div class="g_id_signin" data-type="standard" data-size="large" data-theme="filled_black" data-text="signin_with" data-shape="pill" data-locale="ar"></div>
<script src="https://accounts.google.com/gsi/client" async></script>
<script>function onGoogle(r){ if (r && r.credential) hand('google', r.credential); }</script>"""
        else -> {
            val scope = (listOf("public_profile", "email") + keys!!.facebookPermissions).distinct().joinToString(",")
            """
<p>ادخل بحساب Facebook مالتك:</p>
<button id="fb" class="fb" disabled>ادخل بـ Facebook</button>
<script>
window.fbAsyncInit = function () {
  FB.init({ appId: '${js(keys.facebookAppId)}', cookie: false, xfbml: false, version: 'v19.0' });
  var b = document.getElementById('fb'); b.disabled = false;
  b.onclick = function () {
    FB.login(function (r) {
      if (r && r.authResponse && r.authResponse.accessToken) hand('facebook', r.authResponse.accessToken);
      else say('ما كمّلت الدخول. دوس الزر مرة ثانية');
    }, { scope: '${js(scope)}' });
  };
};
</script>
<script async defer crossorigin="anonymous" src="https://connect.facebook.net/ar_AR/sdk.js"></script>"""
        }
    }
    return """<!doctype html>
<html lang="ar" dir="rtl"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex">
<title>طيرة · الدخول</title>
<style>
 body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:14px;
  background:linear-gradient(#5a3a1c,#2b1c10);color:#fbf7ef;font-family:system-ui,-apple-system,"Segoe UI",Tahoma,sans-serif;padding:20px;text-align:center}
 h1{color:#d9b166;font-size:40px;margin:0}
 p{font-size:18px;line-height:1.7;margin:0}
 .note{color:#ffd9a0}
 .fb{font-size:18px;padding:12px 28px;border-radius:999px;border:0;background:#1877F2;color:#fff;font-weight:bold;cursor:pointer}
 .fb:disabled{opacity:.5}
 #done{display:none;color:#9be39b;font-size:22px}
</style></head><body>
<h1>طيرة</h1>
$body
<p id="done">تم ✓ ارجع للعبة، دخلت.</p>
<p id="say" class="note"></p>
<script>
function say(t){ document.getElementById('say').textContent = t; }
function hand(p, t){
  say('لحظة…');
  var f = new URLSearchParams(); f.append('k', '${js(key)}'); f.append('p', p); f.append('t', t);
  fetch('/signin/hand', { method: 'POST', body: f }).then(function (r) {
    if (r.ok) { say(''); document.getElementById('done').style.display = 'block'; setTimeout(function(){ window.close(); }, 1500); }
    else say('انتهى وقت الرابط. ارجع للعبة ودوس الزر مرة ثانية');
  }).catch(function(){ say('ما وصل، تأكد من النت وحاول مرة ثانية'); });
}
</script>
</body></html>"""
}
