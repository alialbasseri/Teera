package com.teera.room

import com.teera.core.INSIGHT_ITEM
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

/** What «التحليلات» keeps of its own: the analysis's price and who gets the week's report. */
@Serializable
data class AnalyticsSettings(
    val insightPrice: Int,
    val insightOn: Boolean,
    val monthCardOn: Boolean,
    /** Players whose phones get the week's report as a notification. */
    val weeklyTo: List<PlayerValue> = emptyList(),
)

object AnalyticsPage {
    const val WEEKLY_KEY = "analytics:weekly"
    const val WEEKLY_SENT = "analytics:weeklySent"

    fun filterOf(call: ApplicationCall, today: String): AnalyticsFilter {
        val q = call.request.queryParameters
        fun day(name: String, fallback: String) = q[name]?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess } ?: fallback
        val to = day("to", today)
        val from = day("from", LocalDate.parse(to).minusDays(29).toString()).let { if (it > to) to else it }
        return AnalyticsFilter(
            from = from, to = to,
            platform = q["platform"].orEmpty().take(10), build = q["build"]?.toIntOrNull() ?: 0,
            region = q["region"].orEmpty().take(2).uppercase(), who = q["who"].orEmpty().take(4),
            mode = q["mode"].orEmpty().take(6), player = q["player"].orEmpty().take(64),
        )
    }

    /** The whole page as Excel sheets, the way the page shows it with these filters. */
    fun workbook(r: AnalyticsReport): List<Xlsx.Sheet> = buildList {
        val f = r.filter
        add(Xlsx.Sheet("الأرقام", listOf(listOf("الرقم", "الفترة ${f.from} → ${f.to}", "قبلها ${r.prevFrom} → ${r.prevTo}", "التغيير %")) +
            r.kpis.map { listOf(it.title, it.value, it.prev, if (it.prev > 0) ((it.value - it.prev) * 100 / it.prev).toInt() else null) } +
            listOf(listOf<Any?>(), listOf("الفلاتر", listOf(f.platform, f.build.takeIf { it > 0 }, f.region, f.who, f.mode).filterNotNull().filter { it.toString().isNotEmpty() }.joinToString(" · ").ifEmpty { "الكل" }))))
        add(Xlsx.Sheet("باليوم", listOf(listOf<Any?>("اليوم") + r.kpis.map { it.title }) +
            (r.drill.values.firstOrNull()?.byDay?.map { it.first } ?: emptyList()).map { day -> listOf<Any?>(day) + r.kpis.map { k -> r.drill[k.key]?.byDay?.firstOrNull { it.first == day }?.second } }))
        add(Xlsx.Sheet("بالساعة", listOf(listOf<Any?>("الساعة") + r.kpis.filter { r.drill[it.key]?.byHour?.isNotEmpty() == true }.map { it.title }) +
            (0 until 24).map { h -> listOf<Any?>(h) + r.kpis.filter { r.drill[it.key]?.byHour?.isNotEmpty() == true }.map { r.drill[it.key]!!.byHour[h] } }))
        for ((title, pick) in listOf<Pair<String, (Drill) -> List<Pair<String, Double>>>>(
            "المنصات" to { it.byPlatform }, "النسخ" to { it.byBuild }, "الدول" to { it.byRegion }, "الأجهزة" to { it.byDevice },
        )) {
            val keys = r.kpis.flatMap { k -> r.drill[k.key]?.let(pick).orEmpty().map { it.first } }.distinct()
            add(Xlsx.Sheet(title, listOf(listOf<Any?>(title) + r.kpis.map { it.title }) +
                keys.map { key -> listOf<Any?>(key) + r.kpis.map { k -> r.drill[k.key]?.let(pick)?.firstOrNull { it.first == key }?.second } }))
        }
        add(Xlsx.Sheet("كل حركة", listOf(listOf("المجموعة", "الحركة", "الناس", "المرات", "قبلها")) +
            r.actions.map { listOf(it.group, it.title, it.people, it.times, it.prev) }))
        add(Xlsx.Sheet("رجوع اللاعبين", listOf(listOf("أسبوع أول مرة", "عددهم", "بعد يوم %", "بعد 3 %", "بعد 7 %", "بعد 14 %", "بعد 30 %")) +
            r.cohorts.map { c -> listOf<Any?>(c.week, c.size) + c.back.map { if (it < 0) null else it } }))
        add(Xlsx.Sheet("الجدد خطوة بخطوة", listOf(listOf("الخطوة", "الناس")) + r.funnel.map { listOf(it.title, it.people) }))
        add(Xlsx.Sheet("الدنانير", listOf(listOf("اليوم", "انربحت", "انصرفت")) + r.economy.byDay.map { listOf(it[0], it[1].toLong(), it[2].toLong()) } +
            listOf(listOf<Any?>(), listOf("انصرفت على", "دنانير")) + r.economy.spentBy.map { listOf(it.first, it.second) } +
            listOf(listOf<Any?>(), listOf("يوم لعب يجيب بالمعدل", r.economy.perActiveDay), listOf("الوسط بالمحافظ", r.economy.heldMedian), listOf("أعلى 10% عندهم من", r.economy.heldTop))))
        add(Xlsx.Sheet("إشارات غش", listOf(listOf("النوع", "اللاعبين", "التفاصيل")) + r.cheats.map { listOf(it.title, it.players.joinToString("، ") { p -> p.name }, it.detail) }))
        add(Xlsx.Sheet("اللاعبين", listOf(listOf("الاسم", "المنصة", "النسخة", "الدولة", "الجهاز", "أول مرة", "آخر مرة", "أيام", "جيمات أونلاين", "جيمات بوتات", "دقايق", "ربح", "صرف", "بالمحفظة", "id")) +
            r.players.map { listOf(it.name, it.platform, it.build, it.region, it.device, it.firstSeen, it.lastSeen, it.days, it.games, it.botGames, it.minutes, it.earned, it.spent, it.dinars, it.id) }))
    }

    fun playerWorkbook(p: PlayerAnalytics): List<Xlsx.Sheet> = buildList {
        val l = p.line
        add(Xlsx.Sheet("اللاعب", listOf(listOf("الشي", "القيمة")) + listOfNotNull(
            l?.let { listOf("الاسم", it.name) }, l?.let { listOf("المنصة", it.platform) }, l?.let { listOf("أول مرة", it.firstSeen) },
            l?.let { listOf("آخر مرة", it.lastSeen) }, l?.let { listOf("بالمحفظة", it.dinars) },
            listOf("فاتح التحليل", if (p.opened) "إي" else "لا"),
        )))
        add(Xlsx.Sheet("أيامه", listOf(listOf("اليوم", "فتح", "دقايق", "جيمات أونلاين", "جيمات بوتات", "ربح", "صرف")) + p.days.map { d -> d.mapIndexed { i, v -> if (i == 0) v else v.toLongOrNull() ?: v } }))
        add(Xlsx.Sheet("حركاته", listOf(listOf("المجموعة", "الحركة", "المرات")) + p.actions.map { listOf(it.group, it.title, it.times) }))
        p.report?.let { rep ->
            add(Xlsx.Sheet("التحليل", listOf(listOf("المهارة", "من 100", "القيمة")) + rep.skills.map { listOf(it.title, it.score, "%.2f".format(it.raw)) } +
                listOf(listOf<Any?>(), listOf("الأسلوب", rep.style), listOf("فوز الجيمات %", rep.winRate), listOf("الجيمات", rep.games)) +
                listOf(listOf<Any?>(), listOf("الفتحة", "جيمات", "فوز %")) + rep.openings.map { listOf(it.tile, it.games, it.winRate) }))
        }
        add(Xlsx.Sheet("آخر مبارياته", listOf(listOf("الوقت", "الجيمات", "النتيجة", "الشريك")) + p.recent))
    }
}

/** «التحليلات»: the admin page's analytics, under /admin/api/analytics, behind the same password. */
fun Route.analyticsApi(context: AdminContext) {
    val records = context.records
    val admin = context.admin

    suspend fun ApplicationCall.allowed(): Boolean {
        if (context.auth.allows(this)) return true
        kotlinx.coroutines.delay(1_500)
        respondText("""{"ok":false}""", ContentType.Application.Json, HttpStatusCode.Forbidden)
        return false
    }
    suspend fun ApplicationCall.sendXlsx(name: String, sheets: List<Xlsx.Sheet>) {
        response.header(HttpHeaders.ContentDisposition, ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, name).toString())
        respondBytes(Xlsx.write(sheets), ContentType.parse("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
    }
    fun today() = GameClock.day(System.currentTimeMillis())
    suspend fun reportFor(filter: AnalyticsFilter): AnalyticsReport? {
        val prev = Analytics.previous(filter.from, filter.to).first
        val raw = records.analyticsRaw(prev, filter.to) ?: return null
        return Analytics.report(raw, filter)
    }

    get("/analytics") {
        if (!call.allowed()) return@get
        val report = reportFor(AnalyticsPage.filterOf(call, today()))
            ?: return@get call.respondText("""{"ok":false,"why":"books"}""", ContentType.Application.Json)
        call.respondText(Protocol.json.encodeToString(AnalyticsReport.serializer(), report), ContentType.Application.Json)
    }

    get("/analytics/xlsx") {
        if (!call.allowed()) return@get
        val filter = AnalyticsPage.filterOf(call, today())
        val report = reportFor(filter) ?: return@get call.respondText("no books", status = HttpStatusCode.ServiceUnavailable)
        call.sendXlsx("teera-analytics-${filter.from}-${filter.to}.xlsx", AnalyticsPage.workbook(report))
    }

    suspend fun playerPage(id: String): PlayerAnalytics {
        val now = System.currentTimeMillis()
        val sinceDay = GameClock.day(now - Insights.DAYS * 24 * 3600_000L)
        val raw = records.analyticsRaw(LocalDate.parse(today()).minusDays(89).toString(), today())
        val filter = AnalyticsFilter(from = LocalDate.parse(today()).minusDays(89).toString(), to = today(), player = id)
        val report = raw?.let { Analytics.report(it, filter) }
        val tallies = records.playerTallies(id, sinceDay)
        val days = tallies.groupBy { it.day }.toSortedMap(compareByDescending { it }).map { (day, rows) ->
            fun sum(what: String, dim: String? = null) = rows.filter { it.what == what && (dim == null || it.dim == dim) }.sumOf { it.times }
            val online = raw?.games?.count { Analytics.dayOf(it.endedAt) == day && id in it.seats } ?: 0
            val bots = raw?.solos?.filter { it.player == id && it.day == day }?.sumOf { it.games } ?: 0
            listOf(day, sum(Tallies.OPEN).toString(), sum(Tallies.MINUTES).toString(), online.toString(), bots.toString(),
                sum(Tallies.EARNED, "all").toString(), sum(Tallies.SPENT, "all").toString())
        }
        val (insight, counts) = runCatching { Insights.reportOf(records, id, now) }.getOrNull() ?: (null to null)
        val names = raw?.players?.associate { it.id to it.name }.orEmpty()
        val recent = raw?.games?.filter { id in it.seats && it.lastOfMatch }?.takeLast(30)?.reversed()?.map { g ->
            val seat = g.seats.indexOf(id)
            val partner = g.seats.getOrNull((seat + 2) % 4)?.let { names[it] ?: "لاعب" } ?: "بوت"
            listOf(java.time.Instant.ofEpochMilli(g.endedAt).atZone(GameClock.ZONE).toLocalDateTime().toString().take(16).replace('T', ' '),
                g.gameNumber.toString(), if (g.losingTeam == null) "؟" else if (g.losingTeam != com.teera.core.teamOf(seat)) "فاز" else "خسر", partner)
        }.orEmpty()
        return PlayerAnalytics(
            line = report?.players?.firstOrNull { it.id == id },
            days = days, actions = report?.actions.orEmpty(), recent = recent,
            report = insight, counts = counts,
            opened = records.wallet(id)?.second?.contains(INSIGHT_ITEM) == true,
        )
    }

    get("/analytics/player/{id}") {
        if (!call.allowed()) return@get
        val id = call.parameters["id"].orEmpty().take(64)
        call.respondText(Protocol.json.encodeToString(PlayerAnalytics.serializer(), playerPage(id)), ContentType.Application.Json)
    }

    get("/analytics/player/{id}/xlsx") {
        if (!call.allowed()) return@get
        val id = call.parameters["id"].orEmpty().take(64)
        call.sendXlsx("teera-player-${id.take(8)}.xlsx", AnalyticsPage.playerWorkbook(playerPage(id)))
    }

    // Two players side by side: their analyses, scored against the same crowd.
    get("/analytics/compare") {
        if (!call.allowed()) return@get
        val ids = listOfNotNull(call.request.queryParameters["a"], call.request.queryParameters["b"]).map { it.take(64) }.filter { it.isNotBlank() }.take(2)
        val reports = ids.map { id -> runCatching { Insights.reportOf(records, id).first }.getOrNull() }
        call.respondText(Protocol.json.encodeToString(ListSerializer(com.teera.core.InsightReport.serializer().nullable), reports), ContentType.Application.Json)
    }

    get("/analytics/settings") {
        if (!call.allowed()) return@get
        val app = admin.settings.app
        val weekly = runCatching { Protocol.json.decodeFromString(ListSerializer(PlayerValue.serializer()), records.loadBlob(AnalyticsPage.WEEKLY_KEY).orEmpty()) }.getOrDefault(emptyList())
        call.respondText(
            Protocol.json.encodeToString(AnalyticsSettings.serializer(), AnalyticsSettings(Insights.priceOf(app), app.features.insight, app.features.monthCard, weekly)),
            ContentType.Application.Json,
        )
    }

    post("/analytics/settings") {
        if (!call.allowed()) return@post
        val body = runCatching { Protocol.json.parseToJsonElement(call.receiveText()) as JsonObject }.getOrNull()
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val old = admin.settings
        var app = old.app
        body["insightPrice"]?.jsonPrimitive?.intOrNull?.let { app = app.copy(price = app.price + (INSIGHT_ITEM to it.coerceIn(0, 1_000_000))) }
        body["insightOn"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let { app = app.copy(features = app.features.copy(insight = it)) }
        body["monthCardOn"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let { app = app.copy(features = app.features.copy(monthCard = it)) }
        body["weeklyTo"]?.let { list ->
            val ids = runCatching { list.jsonArray.map { it.jsonPrimitive.content.take(64) } }.getOrDefault(emptyList()).distinct().take(5)
            val names = ids.map { id -> PlayerValue(id, records.players(id, 1).firstOrNull { it.id == id }?.name ?: "لاعب", 0.0) }
            records.saveBlob(AnalyticsPage.WEEKLY_KEY, Protocol.json.encodeToString(ListSerializer(PlayerValue.serializer()), names))
        }
        if (app != old.app) {
            val next = old.copy(app = AppSettings.clean(app))
            admin.settings = next
            records.saveSetting(AppSettings.KEY, AppSettings.encode(next.app))
            val words = ServerMessage.Config(next.app)
            context.registry.online.values.forEach { present -> present.sessions.forEach { it.trySend(words) } }
            val list = Audit.parse(records.loadBlob(Audit.KEY))
            // The audit log's own form (item 3): which parts changed, with what undo needs.
            val changes = Audit.diff(old, next)
            records.saveBlob(Audit.KEY, Audit.encode(listOf(AuditRow(System.currentTimeMillis(), "التحليلات: " + changes.joinToString("، ") { it.name }.ifEmpty { "بدون تغيير" }, context.auth.whoIs(call), changes)) + list))
        }
        call.respondText("""{"ok":true}""", ContentType.Application.Json)
    }

    // The week's report, now, to whoever is chosen (the same words the Sunday one sends).
    post("/analytics/weekly/send") {
        if (!call.allowed()) return@post
        val sent = WeeklyReport.send(records, context.pusher, force = true)
        call.respondText("""{"ok":true,"sent":$sent}""", ContentType.Application.Json)
    }
}


/** The week's report: on Sunday morning (Baghdad), the week's numbers against the week before. */
object WeeklyReport {
    suspend fun lines(records: Records, now: Long = System.currentTimeMillis()): List<String>? {
        val to = LocalDate.parse(GameClock.day(now)).minusDays(1)
        val from = to.minusDays(6)
        val filter = AnalyticsFilter(from.toString(), to.toString())
        val raw = records.analyticsRaw(Analytics.previous(filter.from, filter.to).first, filter.to) ?: return null
        val r = Analytics.report(raw, filter)
        val keys = listOf("opened", "new", "people", "games", "botGames", "minutes")
        return r.kpis.filter { it.key in keys }.let { Analytics.weekly(it) } +
            (if (r.cheats.isNotEmpty()) listOf("إشارات غش تحتاج نظرة: ${r.cheats.size}") else emptyList())
    }

    /** Sends once a week (or now, [force]); how many phones it went to. */
    suspend fun send(records: Records, pusher: Pusher, force: Boolean = false, now: Long = System.currentTimeMillis()): Int {
        val week = GameClock.week(now)
        if (!force && records.loadBlob(AnalyticsPage.WEEKLY_SENT) == week) return 0
        val to = runCatching { Protocol.json.decodeFromString(ListSerializer(PlayerValue.serializer()), records.loadBlob(AnalyticsPage.WEEKLY_KEY).orEmpty()) }.getOrDefault(emptyList())
        if (to.isEmpty()) return 0
        val lines = lines(records, now) ?: return 0
        var n = 0
        for (p in to) if (pusher.canReach(p.id)) { pusher.notify(p.id, "تقرير طيرة الأسبوعي 📊", lines.take(4).joinToString("\n"), mapOf("kind" to "weekly")); n++ }
        if (!force) records.saveBlob(AnalyticsPage.WEEKLY_SENT, week)
        return n
    }

    /** True on Sunday from 10 in the morning, Baghdad. */
    fun due(now: Long): Boolean {
        val t = java.time.Instant.ofEpochMilli(now).atZone(GameClock.ZONE)
        return t.dayOfWeek == java.time.DayOfWeek.SUNDAY && t.hour >= 10
    }
}
