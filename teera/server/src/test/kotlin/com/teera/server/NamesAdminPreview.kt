package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.NameRules
import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.LiveNow
import com.teera.room.NamePlan
import com.teera.room.NamePlanView
import com.teera.room.NamedPlayer
import com.teera.room.adminPage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Writes the admin page's names card with a made-up plan, opened, to look at in a browser
 * (review item 16): build/names-admin-preview.html. Its own calls are answered by the page.
 */
class NamesAdminPreview {
    @Test
    fun `the names card draws`() {
        val day = 86_400_000L
        val base = 1_765_000_000_000L
        val players = listOf(
            NamedPlayer("a1b2c3d4", "علي", base + 2 * day, base + 40 * day, 61),
            NamedPlayer("k9m8n7p6", "عَلي", base + 9 * day, base + 41 * day, 12),
            NamedPlayer("q5w4e3r2", "علی", base + 20 * day, base + 22 * day, 3, "x@y.com"),
            NamedPlayer("z1x2c3v4", "Omar", base + 3 * day, base + 30 * day, 25),
            NamedPlayer("b5n6m7l8", "OMAR ⭐", base + 15 * day, base + 39 * day, 8),
            NamedPlayer("t1y2u3i4", "بوت", base + 5 * day, base + 6 * day, 0),
            NamedPlayer("g7h8j9k0", "Player", base + 1 * day, base + 2 * day, 0),
            NamedPlayer("s1d2f3g4", "سارة", base + 4 * day, base + 41 * day, 30),
        )
        val plan: NamePlanView = NamePlan.view(players, NameRules(), 0)
        val json = com.teera.core.Protocol.json.encodeToString(NamePlanView.serializer(), plan)
        val page = adminPage(
            AdminOverview(LiveNow(3, 1, 1, 0, 5), null, AdminSettings(app = AppConfig(names = NameRules(unique = false)))),
        )
        val fake = """<script>(function(){
  var plan = $json;
  window.fetch = function (u) {
    var body = String(u).indexOf('/admin/api/names') >= 0 ? JSON.stringify(plan) : (String(u).indexOf('/players') >= 0 ? '[]' : '{}');
    return Promise.resolve(new Response(body, { status: 200, headers: { 'Content-Type': 'application/json' } }));
  };
  window.addEventListener('load', function () {
    setTimeout(function () {
      var nav = document.querySelector('.nav[data-page="players"]'); if (nav) nav.click();
      document.getElementById('namesPlan').click();
      setTimeout(function () { document.getElementById('namesCard').scrollIntoView(); }, 400);
    }, 600);
  });
})();</script>"""
        val html = page.replaceFirst("<head>", "<head>$fake")
        File("build/names-admin-preview.html").writeText(html)
        assertTrue("namesCard" in html)
        assertTrue(plan.changes.size == 4)
    }
}
