package com.teera.app

import android.app.Activity
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.teera.core.AppConfig
import com.teera.core.Products

/*
 * Google's side of the game on Android: AdMob (after the consent form Google shows where the
 * law wants one), Play Billing, and Play's own rating window. Android only.
 */

/** AdMob: one rewarded ad and one between games kept loaded, once the developer switched ads on. */
class PlayAds(private val activity: Activity) : AdNetwork {
    private var started = false
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null
    private var config = AppConfig()

    override fun start(config: AppConfig) {
        val before = this.config
        this.config = config
        // Other units now (the developer's own phone gets Google's test ones): the loaded ads go.
        if (begun && (before.androidRewarded != config.androidRewarded || before.androidInterstitial != config.androidInterstitial)) {
            rewarded = null
            interstitial = null
            loadRewarded()
            loadInterstitial()
        }
        if (!config.adsOn || started) return
        started = true
        // Consent first (Europe and the UK); ads are only asked for once it allows them.
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consent.canRequestAds()) begin()
                }
            },
            { if (consent.canRequestAds()) begin() },
        )
        if (consent.canRequestAds()) begin()
    }

    private var begun = false

    override val needsPrivacyOptions: Boolean
        get() = started && UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override fun privacyOptions() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    private fun begin() {
        if (begun) return
        begun = true
        // A game for everyone: ads no stronger than for teenagers.
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T).build(),
        )
        MobileAds.initialize(activity) { loadRewarded(); loadInterstitial() }
    }

    private fun loadRewarded() {
        RewardedAd.load(activity, config.androidRewarded, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { rewarded = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { rewarded = null }
        })
    }

    private fun loadInterstitial() {
        InterstitialAd.load(activity, config.androidInterstitial, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
        })
    }

    override fun showRewarded(config: AppConfig, onReward: () -> Unit, onDone: () -> Unit): Boolean {
        val ad = rewarded ?: return false
        rewarded = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { onDone(); loadRewarded() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { onDone(); loadRewarded() }
        }
        // The reward comes only when Google says it was earned.
        ad.show(activity) { onReward() }
        return true
    }

    override fun showInterstitial(config: AppConfig, onDone: () -> Unit): Boolean {
        val ad = interstitial ?: return false
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { onDone(); loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { onDone(); loadInterstitial() }
        }
        ad.show(activity)
        return true
    }
}

/** Google Play's store: dinar packs (bought again and again) and «بلا إعلانات» (once). */
class PlayStore(private val activity: Activity) : Store {
    private var bought: ((String, String) -> Unit)? = null
    private val details = mutableMapOf<String, ProductDetails>()

    private val client: BillingClient = BillingClient.newBuilder(activity)
        .setListener { result, purchases -> if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases?.forEach(::received) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private fun connected(then: () -> Unit) {
        if (client.isReady) return then()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) then()
            }
            override fun onBillingServiceDisconnected() {}
        })
    }

    override fun prices(onPrices: (Map<String, String>) -> Unit) = connected {
        val products = Products.ALL.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build()
        }
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(products).build()) { _, result ->
            val list = result.productDetailsList
            list.forEach { details[it.productId] = it }
            val prices = list.mapNotNull { d -> d.oneTimePurchaseOfferDetails?.formattedPrice?.let { d.productId to it } }.toMap()
            activity.runOnUiThread { onPrices(prices) }
        }
    }

    override fun buy(product: String, onBought: (product: String, token: String) -> Unit) = connected {
        val found = details[product] ?: return@connected
        bought = onBought
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(found).build()))
            .build()
        activity.runOnUiThread { client.launchBillingFlow(activity, params) }
    }

    private fun received(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val product = purchase.products.firstOrNull() ?: return
        activity.runOnUiThread { bought?.invoke(product, purchase.purchaseToken) }
        // A pack is used up so it can be bought again; «بلا إعلانات» is kept.
        if (Products.dinarsOf(product) > 0) {
            client.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) { _, _ -> }
        } else if (!purchase.isAcknowledged) {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) { }
        }
    }
}

/** Play's own rating window, inside the game; Play decides whether it shows. */
class PlayReviews(private val activity: Activity) : Reviews {
    override fun ask() {
        val manager = com.google.android.play.core.review.ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful) manager.launchReviewFlow(activity, request.result)
        }
    }
}
