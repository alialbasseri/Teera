package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Products
import com.teera.core.Protocol
import com.teera.core.ServerMessage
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
        clean(runCatching { Protocol.json.decodeFromString(AppConfig.serializer(), saved.orEmpty()) }.getOrDefault(AppConfig()))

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
        price = c.price.filterKeys { it in UNLOCKABLE }.mapValues { (_, v) -> v.coerceIn(1, 100_000) },
        reviewEvery = c.reviewEvery.coerceIn(0, 50),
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
        adRules = c.adRules.copy(
            everyGames = c.adRules.everyGames.coerceIn(1, 50),
            minGapMinutes = c.adRules.minGapMinutes.coerceIn(0, 240),
            maxPerDay = c.adRules.maxPerDay.coerceIn(0, 100),
            freshGames = c.adRules.freshGames.coerceIn(0, 50),
            sittingGames = c.adRules.sittingGames.coerceIn(0, 20),
        ),
        minBuilds = com.teera.core.MinBuilds(
            c.minBuilds.android.coerceIn(0, 100_000), c.minBuilds.ios.coerceIn(0, 100_000), c.minBuilds.windows.coerceIn(0, 100_000),
        ),
        gifts = com.teera.core.GiftRules(
            choices = c.gifts.choices.map { it.coerceIn(1, 100_000) }.distinct().sorted().take(6).ifEmpty { com.teera.core.GiftRules().choices },
            perDay = c.gifts.perDay.coerceIn(0, 1_000_000),
        ),
        weeklyCup = c.weeklyCup.clean(),
        updateTour = c.updateTour.clean(),
        words = c.words.filterKeys { it in com.teera.core.Words.KEYS }.mapValues { (_, v) -> v.trim().take(200) }.filterValues { it.isNotEmpty() },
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
        winDinars = money(e.winDinars),
        leagueSize = e.leagueSize.coerceIn(5, 100),
        leagueUp = e.leagueUp.coerceIn(0, 20),
        leagueDown = e.leagueDown.coerceIn(0, 20),
        leaguePrizes = e.leaguePrizes.take(10).map(::money),
        road = e.road.filter { it.at > 0 }.distinctBy { it.at }.sortedBy { it.at }.take(60).map { it.copy(dinars = money(it.dinars), item = it.item.take(30), text = it.text.take(40)) },
        pass = e.pass.filter { it.at > 0 }.distinctBy { it.at }.sortedBy { it.at }.take(60).map { it.copy(dinars = money(it.dinars), item = it.item.take(30), text = it.text.take(40)) },
        season = e.season.take(30),
        matchPrice = money(e.matchPrice),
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
}

/** Opens [message].item with dinars, at the developer's price, and answers with the wallet. */
internal suspend fun WebSocketSession.unlockWithDinars(message: ClientMessage.Unlock, me: String, records: Records, config: AppConfig) {
    val item = message.item.take(20)
    if (item !in UNLOCKABLE || config.unlockOf(item) != UnlockMode.DINAR) return
    val after = records.buyWithDinars(me, item, config.priceOf(item))
    if (after != null) {
        trySend(ServerMessage.Wallet(after.first, after.second))
    } else {
        val now = records.wallet(me)
        trySend(ServerMessage.Wallet(now?.first ?: 0, now?.second.orEmpty(), if (now == null) WalletWords.NO_BOOKS else WalletWords.TOO_FEW))
    }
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
