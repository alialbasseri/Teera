package com.teera.core

import kotlinx.serialization.Serializable

/*
 * المتجر (Ali, 20 Dec 2026, review item 10): what dinars open. A new player starts with a few
 * voices, stickers and pictures and opens the rest from the store; the players from before the
 * store's locks keep everything they had. Every price, what a newcomer starts with, which
 * sections show and whether the locks are on at all are set from the admin page ([StoreRules]).
 * The server keeps what each player opened; the app only shows it.
 */

/** The store's sections, in the order the page shows them. */
object StoreSection {
    const val FRAMES = "frames"
    const val FELTS = "felts"
    const val BONES = "bones"
    const val AVATARS = "avatars"
    const val VOICES = "voices"
    const val STICKERS = "stickers"
    const val THEMES = "themes"

    val ALL = listOf(FRAMES, FELTS, BONES, AVATARS, VOICES, STICKERS, THEMES)

    fun nameOf(section: String): String = when (section) {
        FRAMES -> "الإطارات"
        FELTS -> "قماش الطاولة"
        BONES -> "البولات"
        AVATARS -> "الصور"
        VOICES -> "الأصوات"
        STICKERS -> "الستيكرات"
        THEMES -> "الثيمات"
        else -> section
    }
}

/**
 * One thing the store can open. [id] is how it is kept among the player's opened things
 * ("voice:afya", "felt:lapis", "avatar:9", "frame:emerald", "WINTER"). [legacy] things were free
 * for everybody before the locks, so the players from then keep them. [starter] things every
 * new player has from the start. [price] is the game's own; the admin page may set another.
 */
@Serializable
data class StoreItem(
    val id: String,
    val section: String,
    val name: String,
    val price: Int,
    val starter: Boolean = false,
    val legacy: Boolean = false,
    /** Shown with a «جديد» mark. */
    val fresh: Boolean = false,
    /** Opened another way, not bought: the frames won by playing, the road's and the pass's prizes. */
    val earned: String = "",
)

/**
 * The admin page's say over the store. With [lockSince] at 0 nothing is locked and everything
 * of the old game stays free for everybody, as before; the page's «شغّل القفل» sets it and gives
 * every player there is then the old things for good ([Store.VETERAN]).
 */
@Serializable
data class StoreRules(
    /** When the locks came on (ms); 0: off, everything that was free stays free for all. */
    val lockSince: Long = 0,
    /** The players from before the locks also get the new things free, not only the old. */
    val veteransGetNew: Boolean = false,
    /** Prices the developer set, by item id; missing ones keep the game's own. */
    val prices: Map<String, Int> = emptyMap(),
    /** Things taken off the store (not sold, not shown; owners keep them). */
    val off: Set<String> = emptySet(),
    /** What a new player starts with; null keeps the game's own starter set. */
    val starter: Set<String>? = null,
    /** Sections taken off the store page. */
    val sectionsOff: Set<String> = emptySet(),
    /** One thing a day at a lower price, picked by the day («عرض اليوم»); its discount in percent (0: off). */
    val dealPercent: Int = 30,
    /** «تذكرة اليوم»: play with strangers without limit until Baghdad midnight, for these dinars (0: off). */
    val dayTicketPrice: Int = 300,
    /** Things may be bought for another player as a gift. */
    val giftsOn: Boolean = true,
    /** A rarity the developer set by item id (0 عادي, 1 نادر, 2 أسطوري); missing ones go by price. */
    val rarity: Map<String, Int> = emptyMap(),
    /** The sets with a prize when all is owned; null keeps the game's own ([Store.DEFAULT_SETS]). */
    val sets: List<StoreSet>? = null,
    /** Things sold only in their season each year; null keeps the game's own ([Store.DEFAULT_SEASONS]). */
    val seasons: List<StoreSeason>? = null,
)

/** A set («مجموعة»): own every one of [items] and [prize] dinars come once. */
@Serializable
data class StoreSet(val id: String, val name: String, val items: List<String>, val prize: Int)

/**
 * A season («موسم»): [items] are sold only from [from] to [until] each year, as "MM-dd" in
 * Baghdad's calendar (a season may run over the new year: "12-01" to "02-28"). Owners keep them.
 */
@Serializable
data class StoreSeason(val id: String, val name: String, val from: String, val until: String, val items: Set<String>)

object Store {
    /** Kept among the opened things of every player who was there when the locks came on. */
    const val VETERAN = "pack:veteran"

    /** What the store page asks to buy for a day ticket; kept as [ticketFor] that day. */
    const val DAY_TICKET = "ticket:day"

    fun ticketFor(day: Long): String = "ticket:$day"

    /** Does a player with [opened] hold a day ticket for [day]. */
    fun hasTicket(opened: Collection<String>, day: Long): Boolean = ticketFor(day) in opened

    /** Kept once a set's prize was paid. */
    fun setDone(id: String): String = "set:$id"

    /** The rarities' names, for the marks on the tiles. */
    val RARITY_NAMES = listOf("عادي", "نادر", "أسطوري")

    /** The day as Baghdad counts it (UTC+3), for the day's deal: the same on the server and every phone. */
    fun dayOf(ms: Long): Long = (ms + 3 * 3_600_000L) / 86_400_000L

    /** The soundboard's voices, by their emote. */
    fun voiceId(emote: Emote): String = "voice:" + emote.name.lowercase()

    /** The stickers, by their emote ("sticker:tea", as the road's prizes name them). */
    fun stickerId(emote: Emote): String = "sticker:" + emote.name.removePrefix("STK_").lowercase()

    fun avatarId(index: Int): String = "avatar:$index"

    fun feltId(name: String): String = "felt:" + name.lowercase()

    fun boneId(name: String): String = "bone:" + name.lowercase()

    /** The voices a newcomer starts with, and the stickers. */
    val STARTER_VOICES = setOf(Emote.AFYA, Emote.SHEEL, Emote.GULP)
    val STARTER_STICKERS = setOf(Emote.STK_SLAM, Emote.STK_HEART, Emote.STK_SHH)

    /** The drawn pictures: the first 8 the game always had, then the new ones. */
    const val OLD_AVATARS = 8
    val AVATAR_NAMES = listOf(
        "وردة عشتار", "طيرة", "استكان", "نخلة", "هلال", "زقورة", "خرزة زرگة", "مسگوف",
        "دلة القهوة", "نرگيلة", "فانوس", "سماور", "ملوية سامراء", "مشحوف", "قيثارة أور", "باب عشتار",
    )
    val STARTER_AVATARS = setOf(0, 1, 2, 3)

    /** The felts and the bones, by name as the app's styles call them; the first ones are the old. */
    val FELTS = listOf(
        "GREEN" to "أخضر", "RED" to "أحمر", "BLUE" to "أزرق", "BLACK" to "أسود",
        "WALNUT" to "جوزي", "LAPIS" to "لازوردي", "OLIVE" to "زيتوني", "ROYAL" to "ملكي", "EMERALD" to "زمردي", "TURQUOISE" to "فيروزي",
    )
    const val OLD_FELTS = 4
    val BONES = listOf(
        "IVORY" to "عاج", "WOOD" to "خشب", "BLACK" to "أسود",
        "LAPIS" to "لازورد", "BRASS" to "نحاس", "ICE" to "ثلج", "ROSE" to "ورد",
    )
    const val OLD_BONES = 3

    /** A voice's words, as the table's sound tray writes them. */
    fun voiceName(e: Emote): String = when (e) {
        Emote.GULP -> "ابلع"
        Emote.NO_WAY -> "بالله ما طيغ!"
        Emote.SHEEL -> "شيل"
        Emote.SPLOOSH -> "سبلوش"
        Emote.CHAT -> "يلا نسولف"
        Emote.DRUMROLL -> "طبل"
        Emote.SAD -> "حسرة"
        Emote.GHASHANA -> "غشعنا على وجه الخير"
        Emote.KHATLA -> "خاتلة"
        Emote.MALYAN -> "مليان مليان"
        Emote.BAS_QALEEL -> "بس قليييل"
        Emote.MUKHRIJ -> "مخرج جيبلي النعال"
        Emote.LAW_ATEEQ -> "لو اطيق اقوم دقوم"
        Emote.AFYA -> "عفية"
        Emote.MAQAMAT -> "وحّد المقامات"
        Emote.FEEMA_BAAD -> "فيما بعد"
        Emote.YA_SALAM -> "يا سلام!"
        Emote.SAKKIRHA -> "سكّرها"
        Emote.KHALLI_NSHOOF -> "خلّي نشوف"
        Emote.MINU_LIABHA -> "هاي منو لعبها؟"
        Emote.WALAK_SHNU -> "ولك شنو هذا!"
        Emote.ALA_KEIFAK -> "على كيفك"
        Emote.YALLA_KHALLISNI -> "يلا خلّصني"
        Emote.DAGGEIT -> "دگّيت"
        else -> e.name
    }

    fun stickerName(e: Emote): String = when (e) {
        Emote.STK_SNOWBALL -> "طيرة ثلج"
        Emote.STK_TEA -> "چاي حار"
        Emote.STK_COLD -> "بردا"
        Emote.STK_FIREWORKS -> "سنة حلوة"
        Emote.STK_SNOWMAN -> "رجل الثلج"
        Emote.STK_GIFT -> "هدية"
        Emote.STK_SLAM -> "طاخ"
        Emote.STK_CROWN -> "ملك الطاولة"
        Emote.STK_ROCKET -> "طارت"
        Emote.STK_HEART -> "حبيبي"
        Emote.STK_SHH -> "هسّ"
        Emote.STK_COINS -> "دنانير"
        Emote.STK_KAAK -> "كعك السيد"
        Emote.STK_NOOMI -> "نومي بصرة"
        Emote.STK_GAHWA -> "فنجان قهوة"
        Emote.STK_MIHBAS -> "محبس"
        Emote.STK_KNOCK -> "دگّة"
        Emote.STK_ZAALAN -> "زعلان"
        else -> e.name
    }

    /** The road's and the pass's prizes, by item id, in words for the store («طريق النجوم 160»). */
    private fun prizeOf(id: String): String {
        DEFAULT_ROAD.firstOrNull { it.item == id }?.let { return "طريق النجوم ${it.at}" }
        DEFAULT_PASS.firstOrNull { it.item == id }?.let { return "تذكرة الموسم ${it.at}" }
        return ""
    }

    /** Everything, in the store's order, with the game's own prices. */
    val CATALOG: List<StoreItem> = buildList {
        // The frames: their own rules (Profiles.kt); the dinar ones are bought here too.
        Frames.ALL.forEach { f ->
            add(
                StoreItem(
                    Frames.item(f.id), StoreSection.FRAMES, f.name,
                    price = when (f.how) { "dinar" -> f.price; "free" -> Frames.FREE_PRICES[f.id] ?: 0; else -> 0 },
                    // The five free frames: everybody's with the locks off; under them the old players
                    // keep them, a newcomer has the two starters and buys the rest (review item 12).
                    starter = f.how == "free" && f.id in Frames.STARTER,
                    legacy = f.how == "free",
                    earned = if (f.how == "dinar" || f.how == "free") "" else f.hint,
                ),
            )
        }
        FELTS.forEachIndexed { i, (key, name) ->
            add(StoreItem(feltId(key), StoreSection.FELTS, name, price = if (i < OLD_FELTS) 250 else 400, starter = i == 0, legacy = i < OLD_FELTS, fresh = i >= OLD_FELTS))
        }
        BONES.forEachIndexed { i, (key, name) ->
            add(StoreItem(boneId(key), StoreSection.BONES, name, price = if (i < OLD_BONES) 300 else 500, starter = i == 0, legacy = i < OLD_BONES, fresh = i >= OLD_BONES))
        }
        AVATAR_NAMES.forEachIndexed { i, name ->
            add(StoreItem(avatarId(i), StoreSection.AVATARS, name, price = if (i < OLD_AVATARS) 200 else 300, starter = i in STARTER_AVATARS, legacy = i < OLD_AVATARS, fresh = i >= OLD_AVATARS))
        }
        Emote.BOARD.forEach { e ->
            val fresh = e in Emote.NEW_VOICES
            add(StoreItem(voiceId(e), StoreSection.VOICES, voiceName(e), price = if (fresh) 200 else 150, starter = e in STARTER_VOICES, legacy = !fresh, fresh = fresh))
        }
        (Emote.CAFE_STICKERS + Emote.STICKERS).forEach { e ->
            val id = stickerId(e)
            val fresh = e in Emote.NEW_STICKERS
            add(StoreItem(id, StoreSection.STICKERS, stickerName(e), price = if (fresh) 150 else 120, starter = e in STARTER_STICKERS, legacy = !fresh, fresh = fresh, earned = prizeOf(id)))
        }
        add(StoreItem("WINTER", StoreSection.THEMES, "ثيم الشتاء", price = DEFAULT_LOOK_PRICE))
    }

    /** The game's own sets: the pictures and looks that belong together. */
    val DEFAULT_SETS = listOf(
        StoreSet("babylon", "بابل وسومر", listOf(avatarId(0), avatarId(5), avatarId(14), avatarId(15)), 300),
        StoreSet("cafe", "قعدة القهوة", listOf(avatarId(2), avatarId(8), avatarId(9), avatarId(11)), 300),
        StoreSet("tigris", "ليالي دجلة", listOf(avatarId(7), avatarId(10), avatarId(13), feltId("TURQUOISE")), 300),
        StoreSet("gems", "الأحجار الكريمة", listOf(feltId("LAPIS"), feltId("EMERALD"), feltId("ROYAL"), boneId("LAPIS")), 400),
    )

    /** The game's own seasons: winter's things come back every winter. */
    val DEFAULT_SEASONS = listOf(
        StoreSeason("winter", "الشتاء", "12-01", "02-28", setOf("WINTER", boneId("ICE"))),
    )

    fun setsOf(rules: StoreRules): List<StoreSet> = rules.sets ?: DEFAULT_SETS

    fun seasonsOf(rules: StoreRules): List<StoreSeason> = rules.seasons ?: DEFAULT_SEASONS

    /** 0 عادي, 1 نادر, 2 أسطوري: as the developer set it, else by its price or how it is won. */
    fun rarityOf(item: StoreItem, rules: StoreRules): Int = (rules.rarity[item.id] ?: when {
        priceOf(item, rules) >= 1000 -> 2
        priceOf(item, rules) >= 400 || item.earned.isNotEmpty() -> 1
        else -> 0
    }).coerceIn(0, 2)

    /** Month and day in Baghdad, as one number (12-01 is 1201), for the seasons. */
    private fun monthDay(ms: Long): Int {
        // Days since 1970 in Baghdad, to a civil date (H. Hinnant's days_from_civil, reversed).
        val z = (ms + 3 * 3_600_000L).floorDiv(86_400_000L) + 719_468
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val day = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
        return month * 100 + day
    }

    private fun parseMonthDay(s: String): Int? {
        val parts = s.split("-")
        val m = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val d = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return if (m in 1..12 && d in 1..31) m * 100 + d else null
    }

    fun inSeason(season: StoreSeason, ms: Long): Boolean {
        val from = parseMonthDay(season.from) ?: return false
        val until = parseMonthDay(season.until) ?: return false
        val now = monthDay(ms)
        return if (from <= until) now in from..until else now >= from || now <= until
    }

    /** The season [item] belongs to, if any. */
    fun seasonOf(item: StoreItem, rules: StoreRules): StoreSeason? = seasonsOf(rules).firstOrNull { item.id in it.items }

    /** Whole days left in [item]'s season (counting today), or null when it has none or is out of season. */
    fun seasonDaysLeft(item: StoreItem, rules: StoreRules, ms: Long): Int? {
        val season = seasonOf(item, rules) ?: return null
        if (!inSeason(season, ms)) return null
        var days = 0
        var t = ms
        while (inSeason(season, t) && days < 400) { days++; t += 86_400_000L }
        return days
    }

    /** The sets [opened] has just completed and not been paid for. */
    fun setsToPay(opened: Collection<String>, rules: StoreRules): List<StoreSet> =
        setsOf(rules).filter { set -> set.prize > 0 && setDone(set.id) !in opened && set.items.isNotEmpty() && set.items.all { owns(it, opened, rules) } }

    private val byId: Map<String, StoreItem> = CATALOG.associateBy { it.id }

    fun item(id: String): StoreItem? = byId[id]

    /** Its price now, as the developer set it or the game's own. */
    fun priceOf(item: StoreItem, rules: StoreRules): Int = (rules.prices[item.id] ?: item.price).coerceIn(0, 100_000)

    /** The day's deal: one thing to buy, the same for everybody on a Baghdad day, or null. */
    fun dealOf(day: Long, rules: StoreRules): StoreItem? {
        if (rules.dealPercent <= 0) return null
        val pool = CATALOG.filter { it.earned.isEmpty() && it.id !in rules.off && it.section !in rules.sectionsOff && priceOf(it, rules) > 0 && !it.starter }
        if (pool.isEmpty()) return null
        return pool[((day * 2_654_435_761L) and 0x7fffffff).rem(pool.size).toInt()]
    }

    /** What [item] costs today, with the day's deal taken off. */
    fun priceToday(item: StoreItem, rules: StoreRules, day: Long): Int {
        val full = priceOf(item, rules)
        return if (dealOf(day, rules)?.id == item.id) full - full * rules.dealPercent.coerceIn(0, 90) / 100 else full
    }

    /** May [item] be bought with dinars from the store page now ([now]: for the seasons). */
    fun forSale(item: StoreItem, rules: StoreRules, now: Long = currentTimeMillis()): Boolean =
        item.earned.isEmpty() && item.id !in rules.off && item.section !in rules.sectionsOff && priceOf(item, rules) > 0 &&
            seasonOf(item, rules)?.let { inSeason(it, now) } != false

    /**
     * Does a player with [opened] have [id]. Things outside the catalog are not the store's to
     * lock. With the locks off, every old thing is everybody's.
     */
    fun owns(id: String, opened: Collection<String>, rules: StoreRules): Boolean {
        val item = byId[id] ?: return true
        if (id in opened) return true
        if (item.section == StoreSection.THEMES) return false
        // Frames won by playing or bought with dinars are their own rules' (Profiles.kt); only the
        // five free ones go by the locks like the store's other old things.
        if (item.section == StoreSection.FRAMES && !item.legacy) return false
        if (item.legacy && rules.lockSince <= 0L) return true
        if (id in (rules.starter ?: defaultStarter)) return true
        if (VETERAN in opened && (item.legacy || rules.veteransGetNew)) return true
        return priceOf(item, rules) == 0 && item.earned.isEmpty()
    }

    private val defaultStarter: Set<String> = CATALOG.filter { it.starter }.map { it.id }.toSet()

    fun starterOf(rules: StoreRules): Set<String> = rules.starter ?: defaultStarter

    /** What the page says a frame, prize or locked thing needs, when it is not for sale. */
    fun howToGet(item: StoreItem, rules: StoreRules, now: Long = currentTimeMillis()): String = when {
        item.earned.isNotEmpty() -> item.earned
        item.id in rules.off -> "مو متوفر هسه"
        else -> seasonOf(item, rules)?.takeIf { !inSeason(it, now) }?.let { "يرجع بموسم ${it.name}" } ?: ""
    }

    /** The admin page's numbers kept within sense. */
    fun clean(r: StoreRules): StoreRules = r.copy(
        lockSince = r.lockSince.coerceAtLeast(0),
        prices = r.prices.filterKeys { it in byId }.mapValues { (_, v) -> v.coerceIn(0, 100_000) },
        off = r.off.filter { it in byId }.toSet(),
        starter = r.starter?.filter { it in byId }?.toSet(),
        sectionsOff = r.sectionsOff.filter { it in StoreSection.ALL }.toSet(),
        dealPercent = r.dealPercent.coerceIn(0, 90),
        dayTicketPrice = r.dayTicketPrice.coerceIn(0, 100_000),
        rarity = r.rarity.filterKeys { it in byId }.mapValues { (_, v) -> v.coerceIn(0, 2) },
        sets = r.sets?.map { s -> s.copy(id = s.id.take(20), name = s.name.take(40), items = s.items.filter { it in byId }.distinct().take(12), prize = s.prize.coerceIn(0, 100_000)) }?.filter { it.id.isNotBlank() && it.items.isNotEmpty() }?.take(20),
        seasons = r.seasons?.map { s -> s.copy(id = s.id.take(20), name = s.name.take(40), items = s.items.filter { it in byId }.toSet()) }?.filter { it.id.isNotBlank() && parseMonthDay(it.from) != null && parseMonthDay(it.until) != null }?.take(20),
    )
}
