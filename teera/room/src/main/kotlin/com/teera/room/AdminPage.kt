package com.teera.room

/** What is happening on the server right now, for the top of the developer's page. */
@kotlinx.serialization.Serializable
data class LiveNow(val online: Int, val rooms: Int, val playing: Int, val watchers: Int, val peakToday: Int, val solo: Int = 0)

private fun esc(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private val adminTemplate: String by lazy {
    val page = LiveNow::class.java.getResourceAsStream("/admin/index.html")!!.use { it.readBytes().decodeToString() }
    // The on-demand guide (review item 3) and the players' cards before saving are their own files,
    // put in before the page's last </body>, so index.html, which many changes touch, is left as it is.
    val extra = listOf("/admin/guide.html", "/admin/cards.html").joinToString("\n") { path ->
        LiveNow::class.java.getResourceAsStream(path)?.use { it.readBytes().decodeToString() }.orEmpty()
    }
    // «التحليلات» lives in its own file, put in where the page leaves room for it (item 2).
    val analytics = LiveNow::class.java.getResourceAsStream("/admin/analytics.html")?.use { it.readBytes().decodeToString() }.orEmpty()
    val withAnalytics = page.replace("<!--ANALYTICS-->", analytics)
    val end = withAnalytics.lastIndexOf("</body>")
    if (extra.isBlank() || end < 0) withAnalytics else withAnalytics.substring(0, end) + extra + "\n" + withAnalytics.substring(end)
}

/**
 * The developer's page: the dashboard, the live rooms, the players, the problems and
 * suggestions sent in, and the server's controls. Drawn in the browser from [overview],
 * then kept fresh from /admin/api.
 */
fun adminPage(overview: AdminOverview, banner: String = ""): String {
    // Inside a <script>: a "</" in a name must not end it.
    val data = com.teera.core.Protocol.json.encodeToString(AdminOverview.serializer(), overview)
        .replace("</", "<\\/")
    return adminTemplate
        .replace("/*INIT*/null", data)
        .replace("{{LATEST}}", LatestApp.code.toString())
        .replace("/*UPDATES*/null", updatesData())
        .replace("<!--BANNER-->", banner)
}

/**
 * For the page's «التحديثات» (item 7): what the website shows now, the last versions' notes,
 * and the tour the game carries (to go back to). Inside a <script>, so no "</" in it.
 */
internal fun updatesData(): String {
    val json = com.teera.core.Protocol.json
    val site = kotlinx.serialization.json.buildJsonObject {
        put("version", kotlinx.serialization.json.JsonPrimitive(LatestApp.name))
        put("notes", kotlinx.serialization.json.JsonArray(siteNotes().map { kotlinx.serialization.json.JsonPrimitive(it) }))
        put("releases", json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(com.teera.core.Release.serializer()), com.teera.core.CHANGELOG.take(4)))
        put("tour", json.encodeToJsonElement(com.teera.core.UpdateTour.serializer(), com.teera.core.UpdateTour()))
    }
    return site.toString().replace("</", "<\\/")
}

/** Why the developer's page is not shown yet. */
enum class AdminGate { ASK, WRONG, NOT_SET, TOO_SHORT, LOCKED, NOT_ALLOWED }

/** The red line on top while the page still opens with the old ADMIN_KEY. */
fun adminKeyBanner(auth: AdminAuth): String = if (!auth.keyMode) "" else
    "<div class=\"keywarn\">⚠️ اللوحة بعدها تنفتح بـ ADMIN_KEY. بـ Render ← Environment ضيف <b>ADMIN_EMAILS</b> (إيميلك بـ Google) " +
        "و/أو <b>ADMIN_USER</b> و <b>ADMIN_PASSWORD_HASH</b>، وسوي Save and deploy. بعدها الـ key يبطل.</div>"

/**
 * The door to the developer's page: Sign in with Google for the emails in ADMIN_EMAILS, a
 * username and password, or (until either is set up) the old ADMIN_KEY. Each form posts, so
 * nothing secret is ever put in the address. It never shows a password, only whether one is set.
 */
fun adminGatePage(gate: AdminGate, auth: AdminAuth = AdminAuth(), googleClientId: String = "", waitSeconds: Long = 0): String {
    val noneSet = auth.keyMode && auth.key.isEmpty()
    val note = when (gate) {
        AdminGate.ASK -> ""
        AdminGate.WRONG -> "<p class=\"bad\">الباسورد غلط. انتبه للحروف الكبيرة والصغيرة والمسافات.</p>"
        AdminGate.NOT_SET -> "<p class=\"bad\">السيرفر ما لگى طريقة دخول. بـ Render ← Environment ضيف <b>ADMIN_EMAILS</b> " +
            "أو <b>ADMIN_USER</b> و <b>ADMIN_PASSWORD_HASH</b> (أو مؤقتاً <b>ADMIN_KEY</b>)، وبعدين اختار <b>Save and deploy</b> (مو Save only)، وانتظر لين يخلص النشر.</p>"
        AdminGate.TOO_SHORT -> "<p class=\"bad\">الباسورد اللي بـ Render أقصر من 6 حروف. طوّله وسوي Save and deploy.</p>"
        AdminGate.LOCKED -> "<p class=\"bad\">محاولات غلط هواية. انتظر ${(waitSeconds + 59) / 60} دقيقة وجرب مرة ثانية.</p>"
        AdminGate.NOT_ALLOWED -> "<p class=\"bad\">هذا الحساب مو مسموحله يفتح اللوحة.</p>"
    }
    val closed = gate == AdminGate.NOT_SET || gate == AdminGate.TOO_SHORT || noneSet
    val google = if (closed || auth.emails.isEmpty() || googleClientId.isBlank()) "" else """
<div id="g_id_onload" data-client_id="${esc(googleClientId)}" data-callback="onGoogle" data-auto_prompt="false" data-ux_mode="popup"></div>
<div class="g_id_signin" data-type="standard" data-size="large" data-theme="filled_black" data-text="signin_with" data-shape="pill" data-locale="ar"></div>
<form id="gform" method="post" action="/admin/login/google" hidden><input type="hidden" name="credential" id="gcred"></form>
<script src="https://accounts.google.com/gsi/client" async></script>
<script>function onGoogle(r){ if (r && r.credential) { document.getElementById('gcred').value = r.credential; document.getElementById('gform').submit(); } }</script>"""
    val password = if (closed || !auth.passwordReady) "" else """
<form method="post" action="/admin/login">
 <input type="text" name="user" placeholder="اسم المستخدم" autocomplete="username" dir="ltr" required>
 <input type="password" name="password" placeholder="الباسورد" autocomplete="current-password" dir="ltr" required>
 <button type="submit">ادخل</button>
</form>"""
    val key = if (closed || !auth.keyMode) "" else """
<form method="post" action="/admin/login">
 <input type="password" name="key" placeholder="الباسورد" autocomplete="current-password" autofocus>
 <button type="submit">ادخل</button>
</form>"""
    val or = if (google.isNotEmpty() && password.isNotEmpty()) "<p class=\"or\">أو</p>" else ""
    return """<!doctype html>
<html lang="ar" dir="rtl"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex">
<meta name="referrer" content="no-referrer">
<title>طيرة · لوحة التحكم · الدخول</title>
<style>
 body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:radial-gradient(circle at 50% 25%,#4a3020,#1e1309 70%);color:#fbf7ef;font-family:system-ui,-apple-system,"Segoe UI",Tahoma,sans-serif;padding:16px}
 .box{width:100%;max-width:380px;background:#2b1c10;border:1px solid #5a4422;border-radius:18px;padding:24px 22px;display:flex;flex-direction:column;gap:14px;align-items:stretch}
 .brand{display:flex;align-items:center;gap:12px}
 .brand img{width:46px;height:46px;border-radius:12px}
 h1{color:#d9b166;margin:0;font-size:22px}
 small{color:#b9a585}
 form{display:flex;flex-direction:column;gap:10px}
 input{font-size:17px;padding:12px;border-radius:10px;border:1px solid #5a4422;background:#1e1309;color:#fbf7ef}
 button{font-size:17px;padding:12px;border-radius:10px;border:0;background:linear-gradient(#f0d79a,#d9b166,#a67c2e);color:#1e1309;font-weight:bold;cursor:pointer}
 .g_id_signin{display:flex;justify-content:center}
 .or{text-align:center;color:#b9a585;margin:0}
 .bad{color:#ff9b8a;line-height:1.7;margin:0}
 .keywarn{background:#5c1a12;border:1px solid #ff8a75;color:#ffd9cf;border-radius:12px;padding:10px 12px;line-height:1.7;font-size:14px}
</style></head><body>
<div class="box">
<div class="brand"><img src="/site/icon.png" alt=""><div><h1>طيرة · الأرقام</h1><small>لوحة التحكم</small></div></div>
${adminKeyBanner(auth)}
$note
$google
$or
$password
$key
</div>
</body></html>"""
}
