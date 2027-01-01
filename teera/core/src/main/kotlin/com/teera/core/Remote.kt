package com.teera.core

import kotlinx.serialization.Serializable

/*
 * What the developer changes from the admin page after the game is in the stores (Ali, 19 Dec):
 * the call to become a store tester, the move to the store's own version, the oldest build
 * that may still play, the game's own ads and where they go, the feature switches and the
 * words of the notifications. Every field has a safe default, so an app that hears nothing
 * (an old server, the books asleep) behaves as it did.
 */

/** How strongly a call shows: not at all, as a card that can be closed, or over the game until tapped. */
object CallMode {
    const val OFF = "off"
    const val BANNER = "banner"
    const val BLOCK = "block"
    val ALL = listOf(OFF, BANNER, BLOCK)
    fun clean(mode: String): String = mode.takeIf { it in ALL } ?: OFF
}

/**
 * Asks today's players to become testers of the store version: Google Play wants at least 12
 * testers for 14 days before it publishes, and TestFlight takes a public link. The app cannot
 * install anything itself; it opens the link and counts the tap.
 */
@Serializable
data class TesterCall(
    val mode: String = CallMode.OFF,
    /** Google Play's closed test opt-in page (play.google.com/apps/testing/...). */
    val androidUrl: String = "",
    /** TestFlight's public link (testflight.apple.com/join/...). */
    val iosUrl: String = "",
    val title: String = "صير من مختبرين طيرة 🧪",
    val text: String = "طيرة نازلة على المتجر. انضم للاختبار، ثبّتها من المتجر وخليها عندك أسبوعين حتى تنزل للكل.",
    val button: String = "انضم للاختبار",
    /** A closed card comes back after this many hours. */
    val againHours: Int = 24,
    /**
     * Google Play takes only testers in a Google Group or an email list (Ali, 24 Dec): when this
     * holds the group's join page, the card shows two steps, the group first, then [androidUrl].
     */
    val groupUrl: String = "",
    val groupButton: String = "انضم للمجموعة",
)

/**
 * Sends players of the download-page builds to the store's version once it is out: as a card
 * they may close, or over the game until they go (a build below [belowBuild] only, 0: all).
 */
@Serializable
data class StoreMove(
    val mode: String = CallMode.OFF,
    val androidUrl: String = "https://play.google.com/store/apps/details?id=com.teera.app",
    val iosUrl: String = "",
    val title: String = "طيرة صارت بالمتجر 🎉",
    val text: String = "نزّل نسخة المتجر حتى توصلك التحديثات بنفسها. حسابك ودنانيرك تنتقل وياك من تسجل دخول.",
    val button: String = "روح للمتجر",
    val belowBuild: Int = 0,
    val againHours: Int = 24,
)

/** Where the game's own ads show. */
object AdSpot {
    /** Over the table between games. */
    const val BETWEEN = "between"
    /** A card on the home page. */
    const val HOME = "home"
    /** A card under the match's result. */
    const val AFTER = "after"
    val ALL = listOf(BETWEEN, HOME, AFTER)
}

/**
 * One of the game's own ads, run from the admin page (points 15 to 17): a picture or a video
 * uploaded there (fetched over the game's line by [id]) or one of the game's own designs, where
 * a tap goes, how often it is picked against the others ([weight]), where it shows, for whom
 * and between which days. Item 26: each thing advertised ([campaign]) has several designs that
 * take turns, and its devices are set from the page.
 */
@Serializable
data class HouseAd(
    val id: String,
    val name: String = "",
    /**
     * "builtin:silencer" plays the Silencer video; "builtin:invite" the invite-a-friend card;
     * "builtin:silencer-poster", "builtin:silencer-card", "builtin:techvision-poster" and
     * "builtin:techvision-card" are the game's own designs for them ([HouseKinds]);
     * "video" an uploaded video (its frames); else an uploaded picture.
     */
    val kind: String = "image",
    val link: String = "",
    val button: String = "افتح",
    val weight: Int = 1,
    val spots: Set<String> = setOf(AdSpot.BETWEEN),
    /** Platforms that see it; empty: all. */
    val platforms: Set<String> = emptySet(),
    /** Shown to one player at most this many times a day (0: no limit of its own). */
    val perDay: Int = 0,
    val startsAt: Long = 0,
    val endsAt: Long = 0,
    val on: Boolean = true,
    /** The picture's shape, width over height, so the app keeps room for it before it loads. */
    val ratio: Float = 0.5625f,
    /** What it advertises ("silencer", "techvision", "invite"; empty: its own): designs of one take turns. */
    val campaign: String = "",
    /**
     * An uploaded picture or video: when it was uploaded (a new time makes the apps fetch it
     * again); 0: nothing uploaded yet, so it never shows; -1: an ad from before item 26, taken
     * as uploaded.
     */
    val media: Long = -1,
) {
    /** Needs a picture or a video from the page before it can show. */
    val uploaded: Boolean get() = kind == HouseKinds.IMAGE || kind == HouseKinds.VIDEO

    /** The group its designs are counted in: the campaign, or the ad alone. */
    val group: String get() = campaign.ifEmpty { id }

    fun liveAt(now: Long, platform: String, spot: String): Boolean =
        on && weight > 0 && spot in spots && (platforms.isEmpty() || platform in platforms) &&
            (!uploaded || media != 0L) &&
            (startsAt == 0L || now >= startsAt) && (endsAt == 0L || now < endsAt)
}

/** The kinds of the game's own ads. */
object HouseKinds {
    const val IMAGE = "image"
    const val VIDEO = "video"
    const val SILENCER_VIDEO = "builtin:silencer"
    const val SILENCER_POSTER = "builtin:silencer-poster"
    const val SILENCER_CARD = "builtin:silencer-card"
    const val TECHVISION_POSTER = "builtin:techvision-poster"
    const val TECHVISION_CARD = "builtin:techvision-card"
    const val INVITE = "builtin:invite"
    val BUILTIN = listOf(SILENCER_VIDEO, SILENCER_POSTER, SILENCER_CARD, TECHVISION_POSTER, TECHVISION_CARD, INVITE)
    /** A video that can pay dinars (the «شوف إعلان» reward): the Silencer one or an uploaded one. */
    fun isVideo(kind: String) = kind == SILENCER_VIDEO || kind == VIDEO
}

/** Where the TechVision ads go: the store of websites and apps that made Teera. */
const val TECHVISION_URL = "https://store.techvisi0n.com"
const val SILENCER_URL = "https://silencer.techvisi0n.com"

/** Bumped when the game adds designs of its own; a server's saved list gets the new ones once. */
const val HOUSE_ADS_VERSION = 2

val DEFAULT_HOUSE_ADS: List<HouseAd> = listOf(
    // Messenger Silencer is an Android app: Android only, unless the page says otherwise (Ali, 20 Dec).
    HouseAd("silencer", "Silencer · فيديو", kind = HouseKinds.SILENCER_VIDEO, link = SILENCER_URL, button = "نزّله هسه",
        weight = 1, platforms = setOf("android"), campaign = "silencer"),
    HouseAd("silencer-poster", "Silencer · لوحة", kind = HouseKinds.SILENCER_POSTER, link = SILENCER_URL, button = "نزّله هسه",
        weight = 1, platforms = setOf("android"), campaign = "silencer"),
    HouseAd("silencer-card", "Silencer · كارت", kind = HouseKinds.SILENCER_CARD, link = SILENCER_URL, button = "نزّله",
        weight = 1, spots = setOf(AdSpot.HOME, AdSpot.AFTER), platforms = setOf("android"), campaign = "silencer"),
    // TechVision's store, on every device (Ali, 20 Dec): two of the game's own designs, and three
    // places for the ad pack's video and pictures, which show once they are uploaded.
    HouseAd("tv-poster", "TechVision · لوحة", kind = HouseKinds.TECHVISION_POSTER, link = TECHVISION_URL, button = "شوف المتجر",
        weight = 1, campaign = "techvision"),
    HouseAd("tv-card", "TechVision · كارت", kind = HouseKinds.TECHVISION_CARD, link = TECHVISION_URL, button = "شوف",
        weight = 1, spots = setOf(AdSpot.HOME, AdSpot.AFTER), campaign = "techvision"),
    HouseAd("tv-video", "TechVision · فيديو", kind = HouseKinds.VIDEO, link = TECHVISION_URL, button = "شوف المتجر",
        weight = 2, campaign = "techvision", media = 0),
    HouseAd("tv-square", "TechVision · صورة", kind = HouseKinds.IMAGE, link = TECHVISION_URL, button = "شوف المتجر",
        weight = 1, spots = setOf(AdSpot.BETWEEN, AdSpot.AFTER), campaign = "techvision", media = 0, ratio = 1.2f),
    HouseAd("tv-banner", "TechVision · شريط", kind = HouseKinds.IMAGE, link = TECHVISION_URL, button = "شوف",
        weight = 1, spots = setOf(AdSpot.HOME), campaign = "techvision", media = 0, ratio = 6.4f),
    HouseAd("invite", "اعزم صديق", kind = HouseKinds.INVITE, weight = 1, campaign = "invite"),
)

/**
 * A server's saved list from before [HOUSE_ADS_VERSION]: the designs it lacks are added once,
 * and the Silencer video, if it was left as it came (every device), becomes Android only.
 * Anything the developer changed stays as it is.
 */
fun upgradeHouseAds(saved: List<HouseAd>, version: Int): List<HouseAd> {
    if (version >= HOUSE_ADS_VERSION) return saved
    val have = saved.map { it.id }.toSet()
    val kept = saved.map { ad ->
        when {
            ad.id == "silencer" && ad.kind == HouseKinds.SILENCER_VIDEO && ad.platforms.isEmpty() ->
                ad.copy(platforms = setOf("android"), campaign = "silencer", name = ad.name.ifEmpty { "Messenger Silencer" })
            ad.id == "silencer" -> ad.copy(campaign = ad.campaign.ifEmpty { "silencer" })
            ad.id == "invite" -> ad.copy(campaign = ad.campaign.ifEmpty { "invite" })
            else -> ad
        }
    }
    return kept + DEFAULT_HOUSE_ADS.filter { it.id !in have }
}

/**
 * How ads are placed (point 16): never in the middle of a game, a new player's first games
 * free of them, a gap in games and minutes, a cap a day, and with [smart] on the gap widens
 * for a player who keeps closing them at once and at the start of a sitting.
 */
@Serializable
data class AdRules(
    val everyGames: Int = 3,
    val minGapMinutes: Int = 4,
    val maxPerDay: Int = 10,
    /** A player's first games ever, without an ad. */
    val freshGames: Int = 3,
    /** The first games of each sitting, without one. */
    val sittingGames: Int = 1,
    val smart: Boolean = true,
    /** The home card and the result card, on or off. */
    val homeCard: Boolean = true,
    val afterCard: Boolean = true,
    /** Google's ad between games, when Google's ads are on ([AppConfig.adsOn]). */
    val googleBetween: Boolean = true,
    /** Google's video that pays dinars, opens a look or a game with people, when Google's ads are on. */
    val googleRewarded: Boolean = true,
    /**
     * The mix between games (item 1): of every 100 ads due, how many go to Google first; the
     * rest go to the game's own first. Either way, when the first has none ready the other
     * shows, so no slot is lost. 100: Google first always, as before.
     */
    val googleShare: Int = 100,
)

/** The switches for what this version adds; all on, so the admin page can take one back without an update. */
@Serializable
data class Features(
    val quickPlay: Boolean = true,
    val missions: Boolean = true,
    val league: Boolean = true,
    val road: Boolean = true,
    val pass: Boolean = true,
    val likes: Boolean = true,
    val gifts: Boolean = true,
    val frames: Boolean = true,
    val trainingCups: Boolean = true,
    val shareCard: Boolean = true,
    val stickers: Boolean = true,
    val liveActivity: Boolean = true,
    /** The launcher shows the season's icon (the winter one through the winter season). */
    val seasonIcon: Boolean = true,
    val widget: Boolean = true,
    val letBack: Boolean = true,
    val friendsOnline: Boolean = true,
    /** «لقطة الضربة»: the last tile of a game as a picture to send to a story (point 22). */
    val finishShot: Boolean = true,
    val weeklyCup: Boolean = true,
    /** «تحليل لعبك»: the player's analysis, opened with dinars (its price is the store's INSIGHT). */
    val insight: Boolean = true,
    /** «شهرك بطيرة»: the free card of the month in the profile, to share. */
    val monthCard: Boolean = true,
)

/**
 * Item 29: the cup ceremony after a whole match (never mid-game), set from the admin page.
 * [look] is "cafe" (Ali's pick, 26 Dec), "felt" or "spin". Each kind of cup can be taken back
 * on its own; a player sees a kind's full ceremony [fullTimes] times, then a short one.
 */
@Serializable
data class Celebration(
    val on: Boolean = true,
    val look: String = "cafe",
    /** «حصيلة المباراة»: dinars, stars and missions the match brought, before the cups. */
    val summary: Boolean = true,
    val training: Boolean = true,
    val weekly: Boolean = true,
    val days: Boolean = true,
    /** Firsts and bests: first win, first teera, longest run of wins, a league up. */
    val records: Boolean = true,
    /** A tap on the cup turns it round to the name engraved on its back. */
    val spinTap: Boolean = true,
    val share: Boolean = true,
    /** The moving picture (GIF) beside the still one. */
    val shareMotion: Boolean = true,
    /** The story-sized (1080×1920) picture in place of the upright one. */
    val story: Boolean = true,
    val fullTimes: Int = 3,
    val sound: Boolean = true,
    val buzz: Boolean = true,
    /** The cups shelf on the player's own profile. */
    val shelf: Boolean = true,
    /** How many wins in a row first count as a record. */
    val streakFrom: Int = 3,
) {
    fun clean(): Celebration = copy(
        look = look.takeIf { it in LOOKS } ?: "cafe",
        fullTimes = fullTimes.coerceIn(0, 50),
        streakFrom = streakFrom.coerceIn(2, 50),
    )

    companion object {
        val LOOKS = listOf("cafe", "felt", "spin")
    }
}

/** The oldest build of each platform that may still sit at a table (0: no limit from the page). */
@Serializable
data class MinBuilds(val android: Int = 0, val ios: Int = 0, val windows: Int = 0)

/** Gifts from one player to another, in dinars (point 5): the choices, and a day's limit. */
@Serializable
data class GiftRules(val choices: List<Int> = listOf(50, 100, 250, 500), val perDay: Int = 1000)

/**
 * «بطولة الأسبوع» (point 22): a knockout of pairs the server runs by itself once a week, set
 * from the admin page. [day] is the ISO day of the week (1 Monday … 7 Sunday, 5 Friday) and
 * [hour] the start in Baghdad's time; sign-up opens [opensHours] before. The on/off switch is
 * [Features.weeklyCup]. Prizes are dinars to each player of the pair.
 */
@Serializable
data class WeeklyCup(
    val day: Int = 5,
    val hour: Int = 21,
    val opensHours: Int = 48,
    val teams: Int = 8,
    val winnerDinars: Int = 500,
    val runnerUpDinars: Int = 200,
) {
    /** Kept within sense whatever the page sent: a real day and hour, a bracket size the game draws. */
    fun clean(): WeeklyCup = copy(
        day = day.coerceIn(1, 7),
        hour = hour.coerceIn(0, 23),
        // Under a week, so one cup's sign-up never opens before the last one has started.
        opensHours = opensHours.coerceIn(1, 144),
        teams = teams.takeIf { it in Tournament.SIZES } ?: 8,
        winnerDinars = winnerDinars.coerceIn(0, 100_000),
        runnerUpDinars = runnerUpDinars.coerceIn(0, 100_000),
    )

    companion object {
        /** The days as the admin page and the home card name them, Monday first. */
        val DAY_NAMES = listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

        fun dayName(day: Int): String = DAY_NAMES.getOrElse(day - 1) { DAY_NAMES[4] }
    }
}

/**
 * The three ways of seeing the table (Ali, Dec 2026), picked by each player from the table's
 * ⋮ menu; the admin page sets the one a player starts with. Everything else on the table
 * looks the same in all three: only where the players sit, how big they are and how big the
 * bones are changes.
 */
object TableViews {
    /** The players smaller, at the edges of the felt where they always sat. */
    const val EDGES = "edges"
    /** The three others in one row across the top of the felt, the rest of it for the bones. */
    const val ROW = "row"
    /** As [EDGES], with the table brought close to the ends that can be played on. */
    const val CAMERA = "camera"
    /**
     * The table as it was before the three views (D): the players larger at the edges, and the
     * line of play running straight out from the opening double, the whole cross shrinking to
     * fit so every bone, doubles across the line, stays on the felt (Ali, 20 Dec).
     */
    const val OLD = "old"

    val ALL = listOf(ROW, EDGES, CAMERA, OLD)

    /** D bends its rows once a bone would be smaller than the short side over this (AppConfig.oldBendUnits). */
    const val OLD_BEND_UNITS = 18

    fun nameOf(view: String): String = when (view) {
        EDGES -> "اللاعبين على الحافات"
        CAMERA -> "كاميرا تقرّب على الأطراف"
        OLD -> "الطاولة القديمة"
        else -> "اللاعبين بصف فوق"
    }

    fun valid(view: String?): String = if (view in ALL) view!! else ROW
}

/**
 * The pictures a page of the update tour can show: each one the game's own drawing (the
 * medallion, the bones, the dinar, the league's medals, a framed picture, the stickers), never
 * a picture from outside the game (DESIGN-RULES.md).
 */
object TourPicture {
    const val MEDALLION = "medallion"
    const val TILES = "tiles"
    const val PEOPLE = "people"
    const val COIN = "coin"
    const val MEDALS = "medals"
    const val FRAME = "frame"
    const val STICKERS = "stickers"
    /** The home-screen widget (item 28): its page shows only where widgets exist (Android, iPhone). */
    const val WIDGET = "widget"
    const val NONE = "none"
    val ALL = listOf(MEDALLION, TILES, PEOPLE, COIN, MEDALS, FRAME, STICKERS, WIDGET, NONE)
    fun clean(name: String): String = name.takeIf { it in ALL } ?: NONE
}

/** The tour's pages this app shows: a widget page only on a phone that has home-screen widgets. */
fun UpdateTour.pagesFor(hasWidgets: Boolean): List<TourPage> =
    if (hasWidgets) pages else pages.filter { it.picture != TourPicture.WIDGET }

/**
 * One page of the update tour: a heading, two or three short lines, and its picture. [tiles] is
 * for [TourPicture.TILES]: the bones to lay, as "6-6,6-3,3-1".
 */
@Serializable
data class TourPage(
    val title: String,
    val lines: List<String>,
    val picture: String = TourPicture.NONE,
    val tiles: String = "",
)

/**
 * What a new version brought, shown once to a player who already knew the game, the first time
 * the new version opens (item 7, Ali 20 Dec): page by page like the lesson for somebody new, not
 * a list. Set from the admin page; [id] is what a phone remembers having seen, so a new id shows
 * it again to everyone. [forVersion] keeps it from builds older than what it tells of.
 */
@Serializable
data class UpdateTour(
    val on: Boolean = true,
    val id: String = "3.0",
    val forVersion: String = "3.0",
    val pages: List<TourPage> = DEFAULT_TOUR_PAGES,
) {
    /** Shown to this build ([appVersion]), when its player last saw [seenId]? */
    fun dueFor(appVersion: String, seenId: String): Boolean =
        on && pages.isNotEmpty() && id.isNotBlank() && seenId != id && compareVersions(appVersion, forVersion) >= 0

    /** Within sense: a few short pages, known pictures, bones that exist. */
    fun clean(): UpdateTour {
        val version = forVersion.trim().take(16).filter { it.isDigit() || it == '.' }.ifEmpty { "0" }
        return copy(
        id = id.trim().take(40).ifEmpty { version },
        forVersion = version,
        pages = pages.map { p ->
            TourPage(
                title = p.title.trim().take(30),
                lines = p.lines.map { it.trim().take(110) }.filter { it.isNotEmpty() }.take(3),
                picture = TourPicture.clean(p.picture),
                tiles = tourTiles(p.tiles).joinToString(",") { "${it.first}-${it.second}" },
            )
        }.filter { it.title.isNotEmpty() || it.lines.isNotEmpty() }.take(8),
        )
    }
}

/** "6-6, 6-3" as pairs of spots, each 0 to 6; at most four bones, anything else left out. */
/** What the developer's page counts one tour under: "tr-" and the end of its id (at most 12 characters, as the books keep). */
fun tourCampaign(id: String): String = "tr-" + id.filter { it.isLetterOrDigit() }.takeLast(9)

fun tourTiles(text: String): List<Pair<Int, Int>> = text.split(',', '،', ' ').mapNotNull { part ->
    val n = part.trim().split('-', '|').mapNotNull { it.trim().toIntOrNull() }
    if (n.size == 2 && n.all { it in 0..6 }) n[0] to n[1] else null
}.take(4)

/** The 3.0 tour as the game first shows it; the admin page can change every word of it. */
val DEFAULT_TOUR_PAGES = listOf(
    TourPage(
        "طيرة الجديدة",
        listOf("واجهة جديدة وكلشي بمكانه.", "«العب ويا ناس» بالنص، وتحتها ويا جماعتك وويا البوتات وتفرّج."),
        TourPicture.MEDALLION,
    ),
    TourPage(
        "العب ويا ناس",
        listOf("دوس «العب ويا ناس» وندوّرلك لاعبين.", "إذا ماكو، تبدون ويا بوتات، وأول واحد يجي ياخذ مكان البوت."),
        TourPicture.PEOPLE,
    ),
    TourPage(
        "الطاولة بثلاث طرق",
        listOf("من قائمة الطاولة اختار شلون تشوف اللاعبين والبولات.", "صف فوق، على الحافات، أو كاميرا تقرّب على الأطراف."),
        TourPicture.TILES, "6-3,6-6,6-1",
    ),
    TourPage(
        "الدينار والمهام",
        listOf("3 مهام كل يوم، وصندوق الأسبوع، والدينار من دخولك كل يوم.", "بالدينار تشتري إطارات وثيمات وأصوات وستيكرات من المتجر."),
        TourPicture.COIN,
    ),
    TourPage(
        "الدوري والبطولة",
        listOf("الدوري الأسبوعي من البرونز للألماس.", "وبطولة الأسبوع: سجّل ويا صاحبك والعب على الكأس."),
        TourPicture.MEDALS,
    ),
    TourPage(
        "موسم الشتاء",
        listOf("طاولة ثلج وستيكرات بصوت.", "العب ليلة راس السنة وخذ إطارها."),
        TourPicture.STICKERS,
    ),
    // Item 28: shown only on phones (pagesFor), the widget that reacts to the player.
    TourPage(
        "طيرة على شاشتك",
        listOf("ودجت يعرفك: سلسلتك وأصحابك ودورك بلمحة، والچاي يبرد من تتأخر.", "ضيفه وخذ دنانير مرة وحدة، واختار شكله."),
        TourPicture.WIDGET,
    ),
)
