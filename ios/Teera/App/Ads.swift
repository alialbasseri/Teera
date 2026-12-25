import UIKit
import StoreKit
import AppTrackingTransparency
import TeeraKit
#if canImport(GoogleMobileAds)
import GoogleMobileAds
#endif
#if canImport(UserMessagingPlatform)
import UserMessagingPlatform
#endif

/// Google's ads and Apple's rating window for the Kotlin game (IosAdsBridge in Main.kt).
/// Nothing starts until the developer switches ads on from the admin page: then Google's consent
/// form where the law wants one (Europe and the UK, the UMP SDK, as on Android), then the
/// tracking question (App Tracking Transparency), then Google's ads, only once consent allows.
///
/// Google's SDK comes in through Swift Package Manager
/// (https://github.com/googleads/swift-package-manager-google-mobile-ads, in the project since
/// item 1), and its consent form through
/// https://github.com/googleads/swift-package-manager-google-user-messaging-platform. Without
/// them this still builds: the ads part is left out and the game shows its own.
/// The AdMob app id is the ADMOB_APP_ID build setting (Info.plist): Google's test app in Debug,
/// Ali's real one in Release.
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
        let changed = rewarded != rewardedUnit || interstitial != interstitialUnit
        rewardedUnit = rewarded
        interstitialUnit = interstitial
        if started {
            // Other units now (a tester's phone gets Google's test ones): the loaded ads go.
#if canImport(GoogleMobileAds)
            if changed && begun {
                DispatchQueue.main.async {
                    self.rewarded = nil
                    self.interstitial = nil
                    self.loadRewarded()
                    self.loadInterstitial()
                }
            }
#endif
            return
        }
        started = true
        DispatchQueue.main.async { self.askConsent() }
    }

    /// Google's consent form first, where the law wants one; then the tracking question.
    private func askConsent() {
#if canImport(UserMessagingPlatform)
        ConsentInformation.shared.requestConsentInfoUpdate(with: RequestParameters()) { _ in
            DispatchQueue.main.async {
                guard let from = self.top() else { return self.askTracking() }
                ConsentForm.loadAndPresentIfRequired(from: from) { _ in
                    DispatchQueue.main.async { self.askTracking() }
                }
            }
        }
        // Consent given on an earlier day: no need to wait for the answer.
        if ConsentInformation.shared.canRequestAds { askTracking() }
#else
        askTracking()
#endif
    }

    private var tracked = false

    private func askTracking() {
        if tracked { return }
#if canImport(UserMessagingPlatform)
        if !ConsentInformation.shared.canRequestAds { return }
#endif
        tracked = true
        ATTrackingManager.requestTrackingAuthorization { _ in
            DispatchQueue.main.async { self.begin() }
        }
    }

    /// Whether the law wants a way back to the consent form here (Europe, the UK).
    var needsPrivacyOptions: Bool {
#if canImport(UserMessagingPlatform)
        return ConsentInformation.shared.privacyOptionsRequirementStatus == .required
#else
        return false
#endif
    }

    /// The consent form again, to change one's mind.
    func privacyOptions() {
#if canImport(UserMessagingPlatform)
        DispatchQueue.main.async {
            guard let from = self.top() else { return }
            ConsentForm.presentPrivacyOptionsForm(from: from) { _ in }
        }
#endif
    }

    private var begun = false

    private func begin() {
        if begun { return }
        begun = true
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
        // Load the next one, as after an ad that closed, so the slot is not empty from now on.
        if ad is RewardedAd { loadRewarded() } else { loadInterstitial() }
    }
}
#endif
