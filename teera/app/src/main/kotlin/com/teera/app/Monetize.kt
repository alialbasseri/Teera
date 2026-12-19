package com.teera.app

import com.teera.core.AppConfig

/*
 * Ads, the store and the rating prompt, each behind a small door the platform fills in:
 * Google's AdMob, Play Billing and Play's review on Android; nothing yet where there is none
 * (a computer, the browser), so the game's own ads and dinars carry on there.
 *
 * Google's and Apple's rules this keeps to: an ad's reward is given only by the ad network
 * saying it was earned; no reward ever for a rating or for tapping an ad; ads are asked of
 * AdMob only once the developer switched them on, after the player's consent was asked where
 * the law wants it (and, on the iPhone, after the tracking question).
 */

/** An ad network on this device. */
interface AdNetwork {
    /** Gets ready with the developer's switches (consent, then loading the first ads). */
    fun start(config: AppConfig) {}

    /**
     * Shows a rewarded ad: [onReward] once the network says it was earned, then [onDone] when
     * it closes. False when there is none to show now.
     */
    fun showRewarded(config: AppConfig, onReward: () -> Unit, onDone: () -> Unit): Boolean = false

    /** Shows the ad between games; [onDone] when it closes. False when there is none to show now. */
    fun showInterstitial(config: AppConfig, onDone: () -> Unit): Boolean = false

    /** Whether the law wants a way back to the ads consent form here (Europe, the UK). */
    val needsPrivacyOptions: Boolean get() = false

    /** Opens the ads consent form again, to change one's mind. */
    fun privacyOptions() {}

    companion object {
        val NONE = object : AdNetwork {}
    }
}

/** The store: what it sells, and buying it. */
interface Store {
    /** Products with their prices as the store shows them ("IQD 1,500"); empty while unknown. */
    fun prices(onPrices: (Map<String, String>) -> Unit) {}

    /** Buys [product]: [onBought] with the store's token for the server to check. */
    fun buy(product: String, onBought: (product: String, token: String) -> Unit) {}

    /** Tells the store the purchase was handed over, so a pack can be bought again. */
    fun handed(token: String) {}

    companion object {
        val NONE = object : Store {}
    }
}

/** Asks the store's own rating window to show; the store decides whether it does. */
fun interface Reviews {
    fun ask()

    companion object {
        val NONE = Reviews {}
    }
}

/** When the rating window may be asked for: after a full match, every N, and not twice in a month. */
object ReviewPlan {
    const val GAP_MS = 30L * 24 * 60 * 60_000

    fun due(matches: Int, every: Int, lastAskedAt: Long, now: Long): Boolean =
        every > 0 && matches > 0 && matches % every == 0 && now - lastAskedAt >= GAP_MS
}

/** A friend's invite: the link to send, and the words with it. */
object Invites {
    fun link(code: String): String = "https://teera.techvisi0n.com/i/$code"

    fun message(code: String): String =
        "تعال العب ويايا طيرة، دومينا عراقية 🎲\n${link(code)}\nإذا طلب منك كود: $code"
}
