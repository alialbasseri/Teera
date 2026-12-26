package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Products
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.Store
import com.teera.core.StoreSection
import com.teera.core.UnlockMode
import io.ktor.server.application.call
import io.ktor.server.request.header
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.websocket.WebSocketSession

/*
 * Dinars, what they open, the store, and friends invited. The books keep the dinars (a phone
 * could say anything); the app only shows them.
 */

/** Google Play's page for the game, where Android updates go when the developer says so. */
const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.teera.app"

/** The things that can be opened, by name: the looks. */
val UNLOCKABLE = setOf("WINTER", "RAMADAN")

/**
 * Checks a purchase with the store it came from before anything is given. Until the store's
 * check is set up on the server (a Google Play service account, App Store keys) nothing passes.
 */
fun interface PurchaseCheck {
    suspend fun valid(platform: String, product: String, token: String): Boolean

    companion object {
        val NONE = PurchaseCheck { _, _, _ -> false }
    }
}

object AppSettings {
    /** The settings key the app's switches are kept under, as JSON. */
    const val KEY = "appConfig"

    fun parse(saved: String?): AppConfig =
        clean(upgrade(runCatching { Protocol.json.decodeFromString(AppConfig.serializer(), saved.orEmpty()) }.getOrDefault(AppConfig())))

    /** A list of the game's own ads saved before this version gets the new designs once (item 26). */
    fun upgrade(c: AppConfig): AppConfig =
        if (c.houseAdsVersion >= com.teera.core.HOUSE_ADS_VERSION) c
        else c.copy(houseAds = com.teera.core.upgradeHouseAds(c.houseAds, c.houseAdsVersion), houseAdsVersion = com.teera.core.HOUSE_ADS_VERSION)

    fun encode(config: AppConfig): String = Protocol.json.encodeToString(AppConfig.serializer(), config)

    private fun unit(id: String, fallback: String): String =
        id.trim().takeIf { it.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{6,12}")) } ?: fallback

    /** What came from the page, kept within sense: real-looking ad units, prices and counts in range. */
    fun clean(c: AppConfig): AppConfig = c.copy(
        androidRewarded = unit(c.androidRewarded, AppConfig().androidRewarded),
        androidInterstitial = unit(c.androidInterstitial, AppConfig().androidInterstitial),
        iosRewarded = unit(c.iosRewarded, AppConfig().iosRewarded),
        iosInterstitial = unit(c.iosInterstitial, AppConfig().iosInterstitial),
        // Looks are bought with dinars, never opened by one ad (Ali, 19 Dec): the dinars come from
        // ads. Said for every look, so apps from before this rule (whose default was "ad") hear it.
        unlock = UNLOCKABLE.associateWith { UnlockMode.DINAR },
        // «تحليل لعبك» keeps its own price beside the looks' (set from «التحليلات»).
        price = c.price.filterKeys { it in UNLOCKABLE || it == com.teera.core.INSIGHT_ITEM }.mapValues { (k, v) -> if (k == com.teera.core.INSIGHT_ITEM) v.coerceIn(0, 1_000_000) else v.coerceIn(1, 100_000) },
        reviewEvery = c.reviewEvery.coerceIn(0, 50),
        // The default hours: known blocks only, the cap as a player may set it.
        notifyDefault = c.notifyDefault.copy(
            blocks = c.notifyDefault.blocks.filter { b -> com.teera.core.DayBlock.ALL.any { it.first == b } }.toSet(),
            cap = c.notifyDefault.cap.coerceIn(0, 10),
        ),
        inviteReward = c.inviteReward.coerceIn(0, 10_000),
        widget = cleanWidget(c.widget),
        matchWaitSeconds = c.matchWaitSeconds.coerceIn(5, 300),
        economy = cleanEconomy(c.economy),
        testers = c.testers.copy(
            mode = com.teera.core.CallMode.clean(c.testers.mode),
            androidUrl = link(c.testers.androidUrl), iosUrl = link(c.testers.iosUrl),
            title = c.testers.title.trim().take(60), text = c.testers.text.trim().take(300),
            button = c.testers.button.trim().take(24).ifEmpty { com.teera.core.TesterCall().button },
            againHours = c.testers.againHours.coerceIn(1, 24 * 30),
            groupUrl = link(c.testers.groupUrl),
            groupButton = c.testers.groupButton.trim().take(24).ifEmpty { com.teera.core.TesterCall().groupButton },
        ),
        storeMove = c.storeMove.copy(
            mode = com.teera.core.CallMode.clean(c.storeMove.mode),
            androidUrl = link(c.storeMove.androidUrl), iosUrl = link(c.storeMove.iosUrl),
            title = c.storeMove.title.trim().take(60), text = c.storeMove.text.trim().take(300),
            button = c.storeMove.button.trim().take(24).ifEmpty { com.teera.core.StoreMove().button },
            belowBuild = c.storeMove.belowBuild.coerceIn(0, 100_000),
            againHours = c.storeMove.againHours.coerceIn(1, 24 * 30),
        ),
        houseAds = HouseAds.clean(c.houseAds),
        // Read through [upgrade] first when it comes from the books; what the page sends is its list as it wants it.
        houseAdsVersion = com.teera.core.HOUSE_ADS_VERSION,
        adTesters = c.adTesters.map { it.trim().take(64) }.filter { it.isNotEmpty() }.distinctBy { it.uppercase() }.take(20),
        adRules = c.adRules.copy(
            everyGames = c.adRules.everyGames.coerceIn(1, 50),
            minGapMinutes = c.adRules.minGapMinutes.coerceIn(0, 240),
            maxPerDay = c.adRules.maxPerDay.coerceIn(0, 100),
            freshGames = c.adRules.freshGames.coerceIn(0, 50),
            sittingGames = c.adRules.sittingGames.coerceIn(0, 20),
            googleShare = c.adRules.googleShare.coerceIn(0, 100),
        ),
        minBuilds = com.teera.core.MinBuilds(
            c.minBuilds.android.coerceIn(0, 100_000), c.minBuilds.ios.coerceIn(0, 100_000), c.minBuilds.windows.coerceIn(0, 100_000),
        ),
        gifts = com.teera.core.GiftRules(
            choices = c.gifts.choices.map { it.coerceIn(1, 100_000) }.distinct().sorted().take(6).ifEmpty { com.teera.core.GiftRules().choices },
            perDay = c.gifts.perDay.coerceIn(0, 1_000_000),
        ),
        weeklyCup = c.weeklyCup.clean(),
        celebration = c.celebration.clean(),
        store = Store.clean(c.store),
        updateTour = c.updateTour.clean(),
        words = c.words.filterKeys { it in com.teera.core.Words.KEYS }.mapValues { (_, v) -> v.trim().take(200) }.filterValues { it.isNotEmpty() },
        names = c.names.copy(reserved = c.names.reserved.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(200), renameDays = c.names.renameDays.coerceIn(0, 365)),
        social = com.teera.core.SocialPlatforms.clean(c.social),
    )

    /** A web address the app may open: https only, short enough; anything else is dropped. */
    private fun link(url: String): String = url.trim().takeIf { it.startsWith("https://") && it.length <= 300 && ' ' !in it }.orEmpty()

    private fun money(n: Int) = n.coerceIn(0, 100_000)

    /** The admin page's numbers for missions, league, road and pass, kept within sense. */
    fun cleanEconomy(e: com.teera.core.Economy): com.teera.core.Economy = e.copy(
        dailyDinars = e.dailyDinars.take(31).map(::money),
        missions = e.missions.filter { it.id.isNotBlank() && it.target > 0 }.distinctBy { it.id }.take(60)
            .map { it.copy(id = it.id.take(20), target = it.target.coerceIn(1, 1000), reward = money(it.reward), text = it.text.take(60)) },
        missionsPerDay = e.missionsPerDay.coerceIn(1, 6),
        chestNeeds = e.chestNeeds.coerceIn(1, 42),
        chestDinars = money(e.chestDinars),
        freezePrice = e.freezePrice.coerceIn(1, 100_000),
        freezeMax = e.freezeMax.coerceIn(0, 10),
        adDinars = money(e.adDinars),
        adsPerDay = e.adsPerDay.coerceIn(0, 50),
        adLater = e.adLater.filter { it.dinars > 0 && it.count > 0 }.take(5).map { com.teera.core.AdStep(money(it.dinars), it.count.coerceIn(1, 50)) },
        winDinars = money(e.winDinars),
        doubleWinPerDay = e.doubleWinPerDay.coerceIn(0, 20),
        leagueSize = e.leagueSize.coerceIn(5, 100),
        leagueUp = e.leagueUp.coerceIn(0, 20),
        leagueDown = e.leagueDown.coerceIn(0, 20),
        leaguePrizes = e.leaguePrizes.take(10).map(::money),
        road = e.road.filter { it.at > 0 }.distinctBy { it.at }.sortedBy { it.at }.take(60).map { it.copy(dinars = money(it.dinars), item = it.item.take(30), text = it.text.take(40)) },
        // The ticket keeps the page's order: its stops mix goals, so they are not sorted by number.
        pass = (if (e.pass == com.teera.core.OLD_PASS) com.teera.core.DEFAULT_PASS else e.pass).filter { it.at > 0 && it.goal in com.teera.core.SeasonGoal.ALL }.distinctBy { it.key }.take(60)
            .map { it.copy(at = if (it.goal == com.teera.core.SeasonGoal.NIGHT) 1 else it.at.coerceAtMost(100_000), dinars = money(it.dinars), item = it.item.take(30), text = it.text.take(40)) },
        season = e.season.take(30),
        nightName = e.nightName.take(30),
        seasonStarts = e.seasonStarts.coerceIn(0, e.seasonEnds),
        nightFrom = e.nightFrom.coerceAtLeast(0),
        nightTo = e.nightTo.coerceAtLeast(e.nightFrom),
        starsWin = e.starsWin.coerceIn(0, 1000),
        starsLoss = e.starsLoss.coerceIn(0, 1000),
        starsBotWin = listOf("EASY", "NORMAL", "HARD").associateWith { (e.starsBotWin[it] ?: 1).coerceIn(0, 1000) },
        matchPrice = money(e.matchPrice),
        freeMatchesPerDay = e.freeMatchesPerDay.coerceIn(0, 50),
    )
}

/**
 * /i/CODE: a friend's invite link. The visit is kept (by a hash of the address, as for ads),
 * so the friend's first opening from the same place within a day is counted as theirs; then
 * the game's download page, which shows the code to type in if that does not work.
 */
fun Route.inviteLinks(records: Records) {
    get("/i/{code}") {
        val code = call.parameters["code"].orEmpty().uppercase().filter { it.isLetterOrDigit() }.take(6)
        if (code.length == 6) records.adEvent("click", "i-$code", Ads.visitorOf(call), Ads.deviceOf(call.request.header("User-Agent")))
        call.respondRedirect(if (code.length == 6) "/download?invite=$code" else "/download")
    }
}

/** The words a wallet answer carries for each way an unlock can go. */
internal object WalletWords {
    const val TOO_FEW = "دنانيرك ما تكفي"
    const val NO_BOOKS = "ما نكدر نفتحه هسه، جرّب بعدين"
    const val NOT_CHECKED = "ما كدرنا نتأكد من الشراء، ما انسحب منك شي إذا ما وصل"
    fun friendPlayed(dinars: Int) = "صديقك لعب أول لعبة! أخذت $dinars دينار 🎉"
    fun opened(name: String) = "صار عندك «$name» 🎉"
    const val TICKET = "تذكرتك جاهزة 🎟️ العب ويا ناس بلا حدود لنص الليل"
    fun setDone(set: String, prize: Int) = "كملت مجموعة «$set» 🏆 وصلتك $prize دينار"
    fun giftSent(item: String) = "وصلت هديتك «$item» 🎁"
    fun giftCame(from: String, item: String) = "$from هداك «$item» 🎁"
}

/**
 * Opens [message].item with dinars, at the developer's price (the day's deal taken off), and
 * answers with the wallet: a look ("WINTER") or anything of the store (Store.kt) but the frames,
 * which go through their own desk ([ClientMessage.BuyFrame]).
 */
internal suspend fun WebSocketSession.unlockWithDinars(message: ClientMessage.Unlock, me: String, records: Records, config: AppConfig, registry: RoomRegistry? = null, now: Long = System.currentTimeMillis()) {
    val item = message.item.take(30)
    val rules = config.store
    if (item == Store.DAY_TICKET) return buyDayTicket(me, records, rules, now)
    val stock = Store.item(item)
    val price = when {
        // «تحليل لعبك» has its own price, set from «التحليلات» (item 2).
        item == com.teera.core.INSIGHT_ITEM -> {
            if (!config.features.insight) return
            Insights.priceOf(config)
        }
        item in UNLOCKABLE -> {
            if (config.unlockOf(item) != UnlockMode.DINAR) return
            val full = rules.prices[item] ?: config.priceOf(item)
            if (Store.dealOf(Store.dayOf(now), rules)?.id == item) full - full * rules.dealPercent / 100 else full
        }
        stock != null && stock.section != StoreSection.FRAMES && Store.forSale(stock, rules, now) -> Store.priceToday(stock, rules, Store.dayOf(now))
        else -> return
    }
    val bought = records.buyWithDinars(me, item, price)
    if (bought != null) {
        val (after, setWords) = paySets(me, bought, records, rules)
        registry?.opened?.put(me, after.second.toSet())
        trySend(ServerMessage.Wallet(after.first, after.second, listOfNotNull(stock?.let { WalletWords.opened(it.name) }, setWords).joinToString("\n")))
    } else {
        val now2 = records.wallet(me)
        trySend(ServerMessage.Wallet(now2?.first ?: 0, now2?.second.orEmpty(), if (now2 == null) WalletWords.NO_BOOKS else WalletWords.TOO_FEW))
    }
}

/** «تذكرة اليوم»: kept as today's ticket; play with strangers is free with it until Baghdad midnight. */
private suspend fun WebSocketSession.buyDayTicket(me: String, records: Records, rules: com.teera.core.StoreRules, now: Long) {
    if (rules.dayTicketPrice <= 0) return
    val after = records.buyWithDinars(me, Store.ticketFor(Store.dayOf(now)), rules.dayTicketPrice)
    if (after != null) {
        trySend(ServerMessage.Wallet(after.first, after.second, WalletWords.TICKET))
    } else {
        val now2 = records.wallet(me)
        trySend(ServerMessage.Wallet(now2?.first ?: 0, now2?.second.orEmpty(), if (now2 == null) WalletWords.NO_BOOKS else WalletWords.TOO_FEW))
    }
}

/**
 * The sets («مجموعات») a purchase or a gift has just completed: each one's prize paid once and
 * kept as done. Returns the wallet after, and the words to say (null when none was completed).
 */
internal suspend fun paySets(me: String, wallet: Pair<Int, List<String>>, records: Records, rules: com.teera.core.StoreRules): Pair<Pair<Int, List<String>>, String?> {
    var now = wallet
    val paid = mutableListOf<com.teera.core.StoreSet>()
    for (set in Store.setsToPay(now.second, rules)) {
        val marked = records.buyWithDinars(me, Store.setDone(set.id), 0) ?: continue
        if (Store.setDone(set.id) in now.second) continue
        val dinars = records.addDinars(me, set.prize) ?: marked.first
        now = dinars to marked.second
        paid += set
    }
    return now to paid.takeIf { it.isNotEmpty() }?.joinToString("\n") { WalletWords.setDone(it.name, it.prize) }
}

/**
 * A gift from the store («هدّيه»): [message].item bought for another player at today's price,
 * if the store allows gifts, it is for sale, and they do not own it already.
 */
internal suspend fun WebSocketSession.giftItem(message: ClientMessage.GiftItem, me: String, name: String, records: Records, config: AppConfig, registry: RoomRegistry, pusher: Pusher, now: Long = System.currentTimeMillis()) {
    val rules = config.store
    val target = message.playerId.take(64)
    val stock = Store.item(message.item.take(30))
    val why = when {
        !rules.giftsOn -> "off"
        target == me || target.isBlank() -> "self"
        stock == null || stock.section == StoreSection.FRAMES || !Store.forSale(stock, rules, now) -> "item"
        Store.owns(stock.id, records.wallet(target)?.second.orEmpty(), rules) -> "owned"
        else -> null
    }
    if (why != null || stock == null) { trySend(ServerMessage.ProfileAnswer("giftItem", false, why.orEmpty(), target)); return }
    val price = Store.priceToday(stock, rules, Store.dayOf(now))
    val mine = records.giftItem(me, target, stock.id, price)
    if (mine == null) {
        trySend(ServerMessage.ProfileAnswer("giftItem", false, "dinars", target))
        return
    }
    records.track(Tallies.SPENT, "giftItem", me, price.toLong())
    trySend(ServerMessage.ProfileAnswer("giftItem", true, stock.id, target))
    trySend(ServerMessage.Wallet(mine.first, mine.second, WalletWords.giftSent(stock.name)))
    val theirs = records.wallet(target) ?: return
    val (after, setWords) = paySets(target, theirs, records, rules)
    registry.opened[target] = after.second.toSet()
    val words = listOfNotNull(WalletWords.giftCame(name, stock.name), setWords).joinToString("\n")
    val there = registry.online[target]
    if (there != null) there.sessions.forEach { it.trySend(ServerMessage.Wallet(after.first, after.second, words)) }
    else pusher.notify(target, "$name دزلك هدية 🎁", WalletWords.giftCame(name, stock.name), mapOf("kind" to "gift", "say" to "giftItem", "w_name" to name, "w_item" to stock.name))
}

/** A friend's code typed in by a new player: kept, if they can still be somebody's invite. */
internal suspend fun WebSocketSession.useInvite(message: ClientMessage.UseInvite, me: String, records: Records, registry: RoomRegistry) {
    val code = message.code.uppercase().filter { it.isLetterOrDigit() }.take(6)
    val inviter = if (code.length == 6) registry.byShortCode(code)?.first ?: records.playerByCode(code) else null
    val answer = when {
        inviter == null -> ServerMessage.InviteAnswer(false, "ما لگينا هالكود")
        inviter == me -> ServerMessage.InviteAnswer(false, "هذا كودك انت")
        records.saveInvite(me, inviter) -> ServerMessage.InviteAnswer(true, "تمام! من تلعب أول لعبة، صديقك ياخذ هديته")
        else -> ServerMessage.InviteAnswer(false, "الكود ينكتب بس بأول أسبوع، ومرة وحدة")
    }
    trySend(answer)
}

/** A purchase from the store: checked with the store, counted once, then the dinars given. */
internal suspend fun WebSocketSession.purchased(message: ClientMessage.Purchased, me: String, records: Records, check: PurchaseCheck) {
    val product = message.product.take(40)
    if (product !in Products.ALL) return
    val ok = check.valid(message.platform.take(12), product, message.token) &&
        records.firstUseOfPurchase(message.token, me, product)
    val wallet = records.wallet(me)
    if (!ok) {
        trySend(ServerMessage.Wallet(wallet?.first ?: 0, wallet?.second.orEmpty(), WalletWords.NOT_CHECKED))
        return
    }
    val dinars = Products.dinarsOf(product)
    if (dinars > 0) {
        val now = records.addDinars(me, dinars) ?: return
        trySend(ServerMessage.Wallet(now, wallet?.second.orEmpty(), "وصلتك $dinars دينار"))
    } else {
        // «بلا إعلانات» is kept as something opened, so it follows the player to a new phone.
        val after = records.buyWithDinars(me, product, 0) ?: return
        trySend(ServerMessage.Wallet(after.first, after.second, "انشالت الإعلانات"))
    }
}

/**
 * The home-screen widget put on a phone (item 28): its dinars, once per player whatever
 * phones they add it on, kept like a purchase's token so a second phone cannot claim again.
 */
internal suspend fun WebSocketSession.widgetAdded(me: String, records: Records, reward: Int) {
    if (reward <= 0 || !records.firstUseOfPurchase("reward:widget:$me", me, WIDGET_REWARD)) return
    val now = records.addDinars(me, reward) ?: return
    trySend(ServerMessage.Wallet(now, records.wallet(me)?.second.orEmpty(), "وصلتك $reward دينار لأنك حطيت طيرة على شاشتك"))
}

/** The product name the widget's one reward is kept under (never a store product). */
internal const val WIDGET_REWARD = "reward_widget"

/** A game finished: anyone at it who came by a friend's invite earns that friend their dinars. */
internal suspend fun payInvites(players: List<String>, records: Records, registry: RoomRegistry, pusher: Pusher, reward: Int) {
    if (reward <= 0) return
    for ((_, inviter) in records.invitesToReward(players)) {
        val now = records.addDinars(inviter, reward) ?: continue
        val opened = records.wallet(inviter)?.second.orEmpty()
        val words = WalletWords.friendPlayed(reward)
        val online = registry.online[inviter]
        if (online != null) online.sessions.forEach { it.trySend(ServerMessage.Wallet(now, opened, words)) }
        else pusher.notify(inviter, "صديقك لعب طيرة!", words, mapOf("kind" to "invite", "say" to "invitePaid", "w_n" to "$reward"))
    }
}

/** The widget's settings from the page, kept within sense (item 28). */
internal fun cleanWidget(w: com.teera.core.WidgetRules): com.teera.core.WidgetRules {
    val day = Regex("(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])")
    return w.copy(
        look = w.look.takeIf { it in com.teera.core.WidgetLooks.ALL } ?: com.teera.core.WidgetLooks.CAFE,
        reward = w.reward.coerceIn(0, 10_000),
        askAgainDays = w.askAgainDays.coerceIn(0, 365),
        eveningHour = w.eveningHour.coerceIn(0, 23),
        lastMinutes = w.lastMinutes.coerceIn(10, 240),
        winHours = w.winHours.coerceIn(1, 24),
        friendsMinutes = w.friendsMinutes.coerceIn(5, 120),
        seasons = w.seasons.filter { it.icon in com.teera.core.SeasonIcons.ALL && day.matches(it.from) && day.matches(it.to) }.take(12),
    )
}
