package com.teera.server

import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.AdminStats
import com.teera.room.DayStat
import com.teera.room.LiveNow
import com.teera.room.TextBook
import com.teera.room.TextLine
import com.teera.room.TextListBook
import com.teera.room.TextLists
import com.teera.room.TextListView
import com.teera.room.TextsPage
import com.teera.room.adminPage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Item 4, pictures only: the admin page with its «الكلام» page, the lists answered from the
 * real server code (the game's own lines, a few of Ali's, «ولّد» from the built-in bank),
 * written to build/texts-preview.html for ci/texts_shots.py. No server, nothing sent.
 */
class TextsPreview {
    @Test
    fun `the texts page draws`() {
        ReminderLines.register()
        TextLists.writers = emptyList()
        TextLists.use(TextBook(mapOf(
            "n.gift" to TextListBook(listOf(TextLine("{name} دزلك هدية 🎁", "وصلتك {n} دينار، شكره", from = "ali"), TextLine("هدية من {name}", "{n} دينار بجيبك", from = "claude")), gameOff = listOf(0)),
            "rem.lines" to TextListBook(listOf(
                TextLine("يلا {name}", "الطاولة تنطرك والچاي حاضر", from = "ali"),
                TextLine("شتا الطيرة ❄️", "البرد برا والچاي حار، تعال دفّي إيدك", from = "ali", start = "12-01", end = "02-28"),
                TextLine("جمعة طيرة", "أحلى جمعة ويا الربع على الطاولة", from = "claude", days = listOf(5)),
            ), gameOff = listOf(3)),
            "page.push" to TextListBook(listOf(TextLine("بطولة الجمعة 🏆", "الساعة 9 بالليل، سجّل فريقك", from = "ali"))),
        ), migrated = true))
        // Made-up counts: who got which line, and who opened the game after it.
        com.teera.room.TextStats.reset()
        fun send(list: String, t: String, b: String, n: Int, back: Int) {
            repeat(n) { i -> com.teera.room.TextStats.sent(list, t, b, "$list-$t-$i", 0L) }
            com.teera.room.TextStats.seen((0 until back).map { i -> "$list-$t-$i" }.toSet(), 60_000L)
        }
        ReminderLines.LINES.take(6).forEachIndexed { i, (t, b) -> send("rem.lines", t, b, 40 + i * 7, 3 + (i * 5) % 11) }
        send("rem.lines", "يلا {name}", "الطاولة تنطرك والچاي حاضر", 38, 12)
        send("rem.lines", "شتا الطيرة ❄️", "البرد برا والچاي حار، تعال دفّي إيدك", 25, 9)
        send("n.gift", "{name} دزلك هدية 🎁", "وصلتك {n} دينار، شكره", 14, 6)
        val page = TextsPage("ideas", listOf("ideas"), TextLists.all().map { d ->
            TextLists.book.lists[d.id].let { TextListView(d, it?.own ?: emptyList(), it?.gameOff ?: emptyList()) }
        }, com.teera.room.TextStats.view())
        com.teera.room.TextStats.reset()
        val json = com.teera.core.Protocol.json
        val texts = json.encodeToString(TextsPage.serializer(), page)
        val gens = TextLists.all().associate { d ->
            d.id to json.encodeToString(com.teera.room.GenerateAnswer.serializer(), runBlocking { TextLists.generate(d.id, 5, "", false) })
        }
        val days = (0 until 14).map { i -> DayStat("2026-12-%02d".format(i + 1), opened = 3 + (i * 7) % 11, played = 2 + (i * 5) % 8, matches = i % 5, games = (i % 5) * 9, minutes = (i % 5) * 38, newPlayers = i % 3) }
        val overview = AdminOverview(
            LiveNow(online = 6, rooms = 2, playing = 1, watchers = 2, peakToday = 9),
            AdminStats(totalPlayers = 27, newToday = 3, openedToday = 12, playedToday = 8, matchesToday = 4, finishedToday = 3, gamesToday = 41, minutesToday = 186,
                totalMatches = 63, totalGames = 702, averageMatchMinutes = 44, days = days, versions = linkedMapOf(25 to 14), topPlayers = listOf("علي" to 17),
                reachable = 18, remindersToday = 23, tournaments = 2, hours = List(24) { 0 }),
            AdminSettings(minAppVersion = 0, remindersOn = true),
        )
        val ov = json.encodeToString(AdminOverview.serializer(), overview)
        // Answers in place of the server: /texts and «ولّد» from the code above, the rest empty.
        val mock = """
            <script>
            (function () {
              var DAY = 86400000, NOW = Date.now();
              var PUSHES = [{ id: "a1", at: NOW + DAY, title: "بطولة الجمعة 🏆", body: "الساعة 9 بالليل، سجّل فريقك", state: "waiting", reached: 0 },
                { id: "a2", at: NOW + 3 * DAY, title: "موسم الشتا", body: "تذكرة الموسم بيها جوائز جديدة", state: "waiting", reached: 0 },
                { id: "a0", at: NOW - DAY, title: "ويكند طيرة 🎲", body: "الطاولات مليانة، تعال", state: "sent", reached: 214 }];
              var TEXTS = $texts, GEN = ${kotlinx.serialization.json.JsonObject(gens.mapValues { json.parseToJsonElement(it.value) })}, OV = $ov;
              var h = location.hash.slice(1).split(",");
              try { sessionStorage.setItem("teera-admin-page", h[0] === "messages" || h[0] === "stores" ? h[0] : "texts"); if (h.indexOf("light") >= 0) localStorage.setItem("teera-admin-theme", "light"); else localStorage.removeItem("teera-admin-theme"); } catch (e) {}
              window.fetch = function (url, opts) {
                var u = String(url), body = "[]", m = u.match(/\/admin\/api\/texts\/([^/]+)\/generate/);
                if (m) body = JSON.stringify(GEN[m[1]]);
                else if (/\/admin\/api\/texts\/[^/]+$/.test(u)) body = '{"ok":true,"kept":1,"dropped":0}';
                else if (/\/admin\/api\/texts$/.test(u)) body = JSON.stringify(TEXTS);
                else if (/overview/.test(u)) body = JSON.stringify(OV);
                else if (/\/admin\/api\/pushes$/.test(u)) body = JSON.stringify(PUSHES);
                else if (/summary/.test(u)) body = '{"headline":"","lines":[],"suggestions":[]}';
                return Promise.resolve(new Response(body, { status: 200, headers: { "Content-Type": "application/json" } }));
              };
            })();
            </script>
        """.trimIndent()
        // After the page: open a list and press its buttons, as the hash says (#rem.lines,gen).
        val drive = """
            <script>
            setTimeout(function () {
              var h = location.hash.slice(1).split(","), id = h[0];
              if (window.teeraAdmin) window.teeraAdmin.show(id === "messages" || id === "stores" ? id : "texts");
              if (id === "messages" || id === "stores") {
                if (h.indexOf("typed") >= 0) { var t = document.getElementById("pushTitle"), b = document.getElementById("pushBody"); t.value = "بطولة الجمعة 🏆"; b.value = "الساعة 9 بالليل، سجّل فريقك وتعال"; t.dispatchEvent(new Event("input")); document.getElementById("pushAt").value = "2026-12-31T21:00"; return; }
                document.querySelectorAll('.txq [data-q="gen"]').forEach(function (b) { b.click(); }); return;
              }
              if (id && id !== "all" && id !== "light" && window.teeraTexts) {
                window.teeraTexts.load().then(function () {
                  var g = id.indexOf("n.") === 0 ? "notify" : id.indexOf("rem.") === 0 ? "reminders" : id.indexOf("page.") === 0 ? "page" : "missions";
                  var chip = document.querySelector('#txGroups [data-g="' + g + '"]'); if (chip) chip.click();
                  window.teeraTexts.open(id);
                  if (h.indexOf("gen") >= 0) setTimeout(function () { var b = document.querySelector('.tx.open [data-act="gen"]'); if (b) b.click(); }, 200);
                  if (h.indexOf("season") >= 0) setTimeout(function () { var b = document.querySelectorAll('.tx.open [data-act="season"]')[1]; if (b) b.click(); }, 200);
                  if (h.indexOf("sort") >= 0) setTimeout(function () { var b = document.querySelector('.tx.open [data-act="sort"]'); if (b) b.click(); }, 150);
                  if (h.indexOf("ios") >= 0) setTimeout(function () { var b = document.querySelector('.tx.open [data-os="ios"]'); if (b) b.click(); }, 300);
                  if (h.indexOf("add") >= 0) setTimeout(function () { var c = document.querySelector('.tx.open [data-new="body"]'); if (c) { c.value = "اكتب كلامك هنا"; } }, 200);
                });
              }
            }, 400);
            </script>
        """.trimIndent()
        val html = adminPage(overview).replaceFirst("<script", "$mock\n<script").replace("</body>", "$drive\n</body>")
        File("build/texts-preview.html").writeText(html)
        assertTrue("id=\"page-texts\"" in html)
        TextLists.reset()
    }
}
