package com.teera.room

import com.teera.core.Protocol
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/*
 * The admin page's audit log (Ali, 24 Dec): every change, by whom, each part in Arabic with its
 * old and new value, and an undo for a saved setting. A row keeps the changed parts' old and new
 * JSON while it is among the newest [Audit.UNDO_ROWS] with any, so the books stay small.
 */

/** One part of the settings that a save changed: its key, its Arabic name, what moved, and the JSON to undo it. */
@Serializable
data class AuditChange(
    val key: String,
    val name: String,
    val lines: List<String> = emptyList(),
    val before: JsonElement? = null,
    val after: JsonElement? = null,
)

/** One thing the admin page did. [undoOf] marks an undo of the row at that time; [undoneAt] a row since undone. */
@Serializable
data class AuditRow(
    val at: Long,
    val what: String,
    val who: String = "",
    val changes: List<AuditChange> = emptyList(),
    val undoOf: Long = 0,
    val undoneAt: Long = 0,
)

object Audit {
    const val KEY = "audit"
    const val SIZE = 300
    /** How many of the newest rows with undo data keep it. */
    const val UNDO_ROWS = 40
    private val list = ListSerializer(AuditRow.serializer())

    fun parse(saved: String?): List<AuditRow> = runCatching { Protocol.json.decodeFromString(list, saved.orEmpty()) }.getOrDefault(emptyList())
    fun encode(rows: List<AuditRow>): String = Protocol.json.encodeToString(list, trim(rows))

    /** The newest [SIZE] rows; past the newest [UNDO_ROWS] that can be undone, the old and new JSON go. */
    fun trim(rows: List<AuditRow>): List<AuditRow> {
        var kept = 0
        return rows.take(SIZE).map { row ->
            if (row.changes.none { it.before != null || it.after != null }) row
            else if (kept++ < UNDO_ROWS) row
            else row.copy(changes = row.changes.map { it.copy(before = null, after = null) })
        }
    }

    /** The settings as their parts: the server's own two, then each of the apps' switches. */
    fun parts(settings: AdminSettings): Map<String, JsonElement> {
        val all = Protocol.json.encodeToJsonElement(AdminSettings.serializer(), settings) as JsonObject
        val app = all["app"] as? JsonObject ?: JsonObject(emptyMap())
        return all.filterKeys { it != "app" } + app
    }

    /** [before] with [changes] put back to their old values. */
    fun restore(before: AdminSettings, changes: List<AuditChange>): AdminSettings {
        val all = (Protocol.json.encodeToJsonElement(AdminSettings.serializer(), before) as JsonObject).toMutableMap()
        val app = (all["app"] as? JsonObject ?: JsonObject(emptyMap())).toMutableMap()
        changes.forEach { c ->
            val old = c.before ?: return@forEach
            if (c.key in all && c.key != "app") all[c.key] = old else app[c.key] = old
        }
        all["app"] = JsonObject(app)
        return Protocol.json.decodeFromJsonElement(AdminSettings.serializer(), JsonObject(all))
    }

    /** What changed between two saves, part by part, with the lines a person reads. */
    fun diff(before: AdminSettings, after: AdminSettings): List<AuditChange> {
        val a = parts(before)
        val b = parts(after)
        return (a.keys + b.keys).distinct().filter { a[it] != b[it] }.map { key ->
            AuditChange(key, nameOf(key), lines(key, a[key], b[key]), a[key], b[key])
        }
    }

    /** The log line's words for a save: the changed parts' names. */
    fun summary(changes: List<AuditChange>): String =
        "الإعدادات: " + changes.joinToString("، ") { it.name }.ifEmpty { "بدون تغيير" }

    // -- the words ----------------------------------------------------------------------

    private val TOP = mapOf(
        "minAppVersion" to "أقل نسخة أندرويد (الإعدادات)", "remindersOn" to "التذكيرات",
        "oldHostLocked" to "قفل العنوان القديم",
        "adsOn" to "إعلانات جوجل (AdMob)", "houseAdsOn" to "إعلاناتنا بين الگيمات",
        "androidRewarded" to "أندرويد: إعلان المكافأة", "androidInterstitial" to "أندرويد: إعلان بين الگيمات",
        "iosRewarded" to "آيفون: إعلان المكافأة", "iosInterstitial" to "آيفون: إعلان بين الگيمات",
        "unlock" to "طريقة فتح الثيمات", "price" to "أسعار الثيمات", "reviewEvery" to "طلب التقييم",
        "purchasesOn" to "الشراء بالفلوس", "forcePlay" to "التحديث من Google Play", "inviteReward" to "هدية الدعوة",
        "matchWaitSeconds" to "انتظار «العب ويا ناس»", "matchByLevel" to "التوزيع حسب المستوى",
        "economy" to "الدنانير والمهام والدوري", "testers" to "دعوة المختبرين", "storeMove" to "الانتقال لنسخة المتجر",
        "houseAds" to "إعلانات اللعبة نفسها", "adRules" to "متى يطلع الإعلان", "features" to "مفاتيح المزايا",
        "minBuilds" to "أقل نسخة تلعب", "gifts" to "الهدايا بين اللاعبين", "weeklyCup" to "بطولة الأسبوع",
        "tableView" to "عرض الطاولة الافتراضي", "tableViewBig" to "عرض الطاولة للآيباد والكمبيوتر", "oldBendUnits" to "متى تلف الطاولة القديمة", "words" to "كلام الإشعارات", "store" to "المتجر",
        "names" to "الأسماء", "notifyDefault" to "أوقات الإشعارات الافتراضية",
    )

    private val LEAF = mapOf(
        "economy.dailyDinars" to "دنانير الدخول اليومي", "economy.missions" to "المهام",
        "economy.missionsPerDay" to "المهام باليوم", "economy.chestNeeds" to "الصندوق ينفتح بعد",
        "economy.chestDinars" to "دنانير الصندوق", "economy.freezePrice" to "سعر التجميد", "economy.freezeMax" to "أكثر تجميد",
        "economy.adDinars" to "دنانير إعلان المكافأة", "economy.adsPerDay" to "إعلانات المكافأة باليوم",
        "economy.adLater" to "المكافأة الأقل بعد الحد", "economy.winDinars" to "دنانير الفوز ويا ناس",
        "economy.xpGame" to "خبرة الگيم", "economy.xpWin" to "خبرة الفوز", "economy.xpMission" to "خبرة المهمة",
        "economy.leagueSize" to "حجم مجموعة الدوري", "economy.leagueUp" to "يصعدون بالدوري",
        "economy.leagueDown" to "ينزلون بالدوري", "economy.leaguePrizes" to "جوائز الدوري",
        "economy.starsWin" to "نجوم الفوز", "economy.starsLoss" to "نجوم الخسارة", "economy.starsBotWin" to "نجوم الفوز على البوتات",
        "economy.road" to "طريق النجوم", "economy.season" to "اسم الموسم", "economy.seasonEnds" to "نهاية الموسم",
        "economy.pass" to "تذكرة الموسم", "economy.seasonStarts" to "بداية الموسم", "economy.nightName" to "اسم الليلة الخاصة", "economy.nightFrom" to "بداية الليلة الخاصة", "economy.nightTo" to "نهاية الليلة الخاصة", "economy.matchPrice" to "سعر «العب ويا ناس»",
        "economy.freeMatchesPerDay" to "ألعاب ويا ناس ببلاش باليوم",
        "mode" to "شلون تطلع", "androidUrl" to "رابط أندرويد", "iosUrl" to "رابط آيفون", "title" to "العنوان",
        "text" to "الكلام", "button" to "الزر", "againHours" to "ترجع بعد (ساعات)", "belowBuild" to "بس للنسخ الأقدم من",
        "groupUrl" to "رابط مجموعة Google", "groupButton" to "زر المجموعة",
        "minBuilds.android" to "أندرويد", "minBuilds.ios" to "آيفون", "minBuilds.windows" to "ويندوز",
        "adRules.everyGames" to "كل كم گيم", "adRules.minGapMinutes" to "أقل فرق بالدقايق", "adRules.maxPerDay" to "أكثر عدد باليوم",
        "adRules.freshGames" to "أول گيمات للجديد بلا إعلان", "adRules.sittingGames" to "أول گيمات القعدة بلا إعلان",
        "adRules.smart" to "الترتيب الذكي", "adRules.homeCard" to "كارت الرئيسية", "adRules.afterCard" to "كارت تحت النتيجة",
        "features.quickPlay" to "«العب سريع» ويا ناس", "features.missions" to "المهام اليومية والصندوق",
        "features.league" to "الدوري الأسبوعي", "features.road" to "طريق النجوم", "features.pass" to "تذكرة الموسم",
        "features.likes" to "اللايكات", "features.gifts" to "الهدايا بالدينار", "features.frames" to "إطارات الصور",
        "features.trainingCups" to "كؤوس التدريب", "features.shareCard" to "صورة المشاركة", "features.finishShot" to "«لقطة الضربة»",
        "features.stickers" to "الستيكرات الجديدة", "features.liveActivity" to "الدور بالـ Dynamic Island",
        "features.widget" to "الويدجت", "features.seasonIcon" to "أيقونة الموسم", "features.letBack" to "ترجيع اللي انطرد",
        "features.friendsOnline" to "«صديقك أونلاين»", "features.weeklyCup" to "بطولة الأسبوع",
        "gifts.choices" to "مبالغ الهدايا", "gifts.perDay" to "أكثر هدايا باليوم",
        "weeklyCup.day" to "يوم البطولة", "weeklyCup.hour" to "ساعة البطولة", "weeklyCup.opensHours" to "يفتح التسجيل قبلها (ساعة)",
        "weeklyCup.teams" to "عدد الفرق", "weeklyCup.winnerDinars" to "جايزة الفايز", "weeklyCup.runnerUpDinars" to "جايزة الثاني",
        "celebration.on" to "احتفال الكؤوس", "celebration.look" to "شكل الاحتفال", "celebration.summary" to "حصيلة المباراة",
        "celebration.training" to "احتفال كؤوس التدريب", "celebration.weekly" to "احتفال بطولة الأسبوع", "celebration.days" to "احتفال كاس الأيام",
        "celebration.records" to "احتفال الأرقام الشخصية", "celebration.spinTap" to "الكاس يندار باللمس", "celebration.share" to "مشاركة الكاس",
        "celebration.shareMotion" to "الصورة المتحركة", "celebration.story" to "صورة بحجم الستوري", "celebration.fullTimes" to "كم مرة كامل",
        "celebration.sound" to "صوت الكاس", "celebration.buzz" to "هزة الكاس", "celebration.shelf" to "رف الكؤوس", "celebration.streakFrom" to "السلسلة من كم فوز",
        "price.WINTER" to "سعر ثيم الشتاء", "unlock.WINTER" to "فتح ثيم الشتاء",
        "notifyDefault.blocks" to "الأوقات", "notifyDefault.cap" to "أكثر شي باليوم",
        "names.unique" to "كل اسم للاعب واحد", "names.renameDays" to "تغيير الاسم كل كم يوم",
        "store.lockSince" to "القفل", "store.veteransGetNew" to "القدامى ياخذون الجديد ببلاش", "store.prices" to "الأسعار",
        "store.off" to "اللي ما يتباع", "store.starter" to "أشياء البداية", "store.sectionsOff" to "الأقسام المطفية",
        "store.dealPercent" to "خصم عرض اليوم", "store.dayTicketPrice" to "تذكرة اليوم", "store.giftsOn" to "الهدايا من المتجر",
        "store.rarity" to "الندرة", "store.sets" to "المجموعات", "store.seasons" to "المواسم",
        "name" to "الاسم", "link" to "الرابط", "weight" to "الوزن", "spots" to "وين يطلع", "platforms" to "المنصات",
        "perDay" to "باليوم للاعب", "startsAt" to "من", "endsAt" to "لـ", "on" to "شغّال", "kind" to "النوع",
        "target" to "الهدف", "reward" to "الجايزة", "at" to "النجوم", "dinars" to "الدنانير", "item" to "الشي",
    )

    private val MODES = mapOf("off" to "طافية", "banner" to "كارت يتسكر", "block" to "تبقى/إجباري")

    fun nameOf(key: String): String = TOP[key] ?: key

    private fun leafName(path: String): String {
        LEAF[path]?.let { return it }
        val last = path.substringAfterLast('.').substringBefore('[')
        LEAF[last]?.let { return it }
        if (path.startsWith("words.")) return "كلام الإشعار " + path.removePrefix("words.")
        return last
    }

    private fun show(e: JsonElement?, path: String): String = when (e) {
        null, JsonNull -> "فارغ"
        is JsonPrimitive -> when {
            e.booleanOrNull != null && !e.isString -> if (e.booleanOrNull == true) "شغّال" else "طافي"
            path.endsWith("mode") && e.isString -> MODES[e.content] ?: e.content
            e.isString && e.content.isEmpty() -> "فارغ"
            e.isString -> "«" + e.content.take(40) + (if (e.content.length > 40) "…" else "") + "»"
            else -> e.content
        }
        is JsonArray -> if (e.all { it is JsonPrimitive }) e.joinToString("، ") { show(it, path) }.ifEmpty { "فارغ" }.take(80)
        else "${e.size}"
        is JsonObject -> "${e.size}"
    }

    /** The label of one item of a list: its name, text or id, if it has one. */
    private fun itemLabel(e: JsonElement?, index: Int): String {
        val o = e as? JsonObject
        val named = listOf("name", "text", "id").firstNotNullOfOrNull { (o?.get(it) as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        return named?.let { "«" + it.take(24) + "»" } ?: "رقم ${index + 1}"
    }

    private fun lines(key: String, a: JsonElement?, b: JsonElement?): List<String> {
        val out = mutableListOf<String>()
        fun walk(path: String, label: String, x: JsonElement?, y: JsonElement?) {
            if (out.size > 12 || x == y) return
            when {
                x is JsonObject && y is JsonObject -> (x.keys + y.keys).distinct().forEach { k ->
                    val p = "$path.$k"
                    val l = when {
                        LEAF.containsKey(p) || key == "words" -> leafName(p)
                        LEAF.containsKey(k) -> if ('[' in path) "$label · ${LEAF[k]}" else LEAF.getValue(k)
                        else -> "$label · $k"
                    }
                    walk(p, l, x[k], y[k])
                }
                x is JsonArray && y is JsonArray && (x.any { it !is JsonPrimitive } || y.any { it !is JsonPrimitive }) -> {
                    if (x.size != y.size) out += "$label: كانت ${x.size} وصارت ${y.size}"
                    for (i in 0 until minOf(x.size, y.size)) walk("$path[$i]", "$label ${itemLabel(y[i], i)}", x[i], y[i])
                }
                else -> out += "$label: من ${show(x, path)} لـ ${show(y, path)}"
            }
        }
        walk(key, nameOf(key), a, b)
        return if (out.size > 12) out.take(12) + "وغيرها…" else out
    }
}
