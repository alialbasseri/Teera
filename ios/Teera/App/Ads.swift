import UIKit
import StoreKit
import AppTrackingTransparency
import TeeraKit
#if canImport(GoogleMobileAds)
import GoogleMobileAds
#endif

/// Google's ads and Apple's rating window for the Kotlin game (IosAdsBridge in Main.kt).
/// Nothing starts until the developer switches ads on from the admin page: then the tracking
/// question first (App Tracking Transparency), then Google's ads.
///
/// Google's SDK comes in through Swift Package Manager
/// (https://github.com/googleads/swift-package-manager-google-mobile-ads). Until it is added
/// to the project, this still builds: the ads part is left out and the game shows its own.
final class Ads: NSObject, IosAdsBridge {
    static let shared = Ads()

    private var started = false
    private var rewardedUnit = ""
    private var interstitialUnit = ""

#if canImport(GoogleMobileAds)
    private var rewarded: RewardedAd?
    private var interstitial: InterstitialAd?
#endif

    func start(rewarded: String, interstitial: String) {
        rewardedUnit = rewarded
        interstitialUnit = interstitial
        if started { return }
        started = true
        DispatchQueue.main.async {
            ATTrackingManager.requestTrackingAuthorization { _ in
                DispatchQueue.main.async { self.begin() }
            }
        }
    }

    private func begin() {
#if canImport(GoogleMobileAds)
        // A game for everyone: ads no stronger than for teenagers.
        MobileAds.shared.requestConfiguration.maxAdContentRating = .teen
        MobileAds.shared.start { _ in
            self.loadRewarded()
            self.loadInterstitial()
        }
#endif
    }

#if canImport(GoogleMobileAds)
    private func loadRewarded() {
        RewardedAd.load(with: rewardedUnit, request: Request()) { ad, _ in
            self.rewarded = ad
            self.rewarded?.fullScreenContentDelegate = self
        }
    }

    private func loadInterstitial() {
        InterstitialAd.load(with: interstitialUnit, request: Request()) { ad, _ in
            self.interstitial = ad
            self.interstitial?.fullScreenContentDelegate = self
        }
    }
#endif

    private func top() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes.first { $0.activationState == .foregroundActive } as? UIWindowScene
        var top = scene?.windows.first { $0.isKeyWindow }?.rootViewController
        while let shown = top?.presentedViewController { top = shown }
        return top
    }

    func showRewarded() -> Bool {
#if canImport(GoogleMobileAds)
        guard let ad = rewarded, let from = top() else { return false }
        rewarded = nil
        // The reward comes only when Google says it was earned.
        ad.present(from: from) { MainKt.adRewarded() }
        return true
#else
        return false
#endif
    }

    func showInterstitial() -> Bool {
#if canImport(GoogleMobileAds)
        guard let ad = interstitial, let from = top() else { return false }
        interstitial = nil
        ad.present(from: from)
        return true
#else
        return false
#endif
    }

    func askReview() {
        DispatchQueue.main.async {
            if let scene = UIApplication.shared.connectedScenes.first(where: { $0.activationState == .foregroundActive }) as? UIWindowScene {
                SKStoreReviewController.requestReview(in: scene)
            }
        }
    }
}

#if canImport(GoogleMobileAds)
extension Ads: FullScreenContentDelegate {
    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        MainKt.adClosed()
        if ad is RewardedAd { loadRewarded() } else { loadInterstitial() }
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        MainKt.adClosed()
    }
}
#endif
