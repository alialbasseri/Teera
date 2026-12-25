package com.teera.server

import com.teera.core.AdRules
import com.teera.core.AppConfig
import com.teera.core.RealAds
import com.teera.core.TestAds
import com.teera.room.APP_ADS_TXT
import com.teera.room.AppSettings
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Item 1: the AdMob ids live in four places (core RealAds, the Android build, the iPhone
 * project, the admin page's «حط الأرقام الحقيقية»), and every ad setting on the ads page.
 */
class AdsIdsTest {
    private val root = File("..")
    private fun text(path: String) = File(root, path).readText()

    @Test
    fun `the store builds carry the real app ids and the test builds Google's`() {
        val gradle = text("app/build.gradle.kts")
        assertTrue("\"${RealAds.ANDROID_APP}\"" in gradle, "Android store build")
        assertTrue("\"${TestAds.ANDROID_APP}\"" in gradle, "Android test build")
        val release = gradle.substringAfter("release {").substringBefore("debug {")
        assertTrue("ADMOB_REAL_APP" in release, "the release build type uses the real app")
        val ios = text("../ios/Teera.xcodeproj/project.pbxproj")
        assertTrue("ADMOB_APP_ID = \"${RealAds.IOS_APP}\";" in ios.substringBeforeLast("name = Release;").substringAfterLast("name = Debug;"), "iPhone Release")
        assertTrue("ADMOB_APP_ID = \"${TestAds.IOS_APP}\";" in ios, "iPhone Debug")
        assertTrue("swift-package-manager-google-mobile-ads" in ios && "productName = GoogleMobileAds;" in ios, "Google's ads package in the iPhone project")
        assertTrue("<string>\$(ADMOB_APP_ID)</string>" in text("../ios/Teera/App/Info.plist"))
        assertTrue("swift-package-manager-google-user-messaging-platform" in ios && "productName = GoogleUserMessagingPlatform;" in ios, "Google's consent package")
        val swift = text("../ios/Teera/App/Ads.swift")
        assertTrue("ConsentForm.loadAndPresentIfRequired" in swift && swift.indexOf("askConsent()") < swift.indexOf("requestTrackingAuthorization"), "consent first, then tracking")
    }

    @Test
    fun `the admin page fills in the same real and test units as the game knows`() {
        val page = text("room/src/main/resources/admin/index.html")
        listOf(RealAds.ANDROID_REWARDED, RealAds.ANDROID_INTERSTITIAL, RealAds.IOS_REWARDED, RealAds.IOS_INTERSTITIAL,
            TestAds.ANDROID_REWARDED, TestAds.ANDROID_INTERSTITIAL, TestAds.IOS_REWARDED, TestAds.IOS_INTERSTITIAL,
            RealAds.ANDROID_APP, RealAds.IOS_APP.substringAfter("~")).forEach { assertTrue(it in page, it) }
    }

    @Test
    fun `every ad setting is on the ads page and none left on the settings page`() {
        val page = text("room/src/main/resources/admin/index.html")
        val ads = page.substringAfter("id=\"page-ads\"").substringBefore("<!-- ================= reports")
        val settings = page.substringAfter("id=\"page-settings\"").substringBefore("</section>")
        listOf("adsOn", "aGBetween", "aGReward", "androidRewarded", "androidInterstitial", "iosRewarded", "iosInterstitial",
            "houseAdsOn", "aShare", "ecoAdDinars", "ecoAdsPerDay", "rEvery", "hadList",
            "adTesters", "ecoDoubleOn", "ecoDoublePerDay", "adCounts").forEach {
            assertTrue("id=\"$it\"" in ads, "$it on the ads page")
            assertFalse("id=\"$it\"" in settings, "$it not on the settings page")
        }
    }

    @Test
    fun `the mix is kept within 0 and 100, and the units as before`() {
        assertEquals(100, AppSettings.clean(AppConfig(adRules = AdRules(googleShare = 250))).adRules.googleShare)
        assertEquals(0, AppSettings.clean(AppConfig(adRules = AdRules(googleShare = -5))).adRules.googleShare)
        assertEquals(40, AppSettings.clean(AppConfig(adRules = AdRules(googleShare = 40, googleBetween = false))).adRules.googleShare)
        assertFalse(AppSettings.clean(AppConfig(adRules = AdRules(googleBetween = false))).adRules.googleBetween)
        val real = AppSettings.clean(AppConfig(androidRewarded = RealAds.ANDROID_REWARDED, iosInterstitial = "nonsense"))
        assertEquals(RealAds.ANDROID_REWARDED, real.androidRewarded)
        assertEquals(TestAds.IOS_INTERSTITIAL, real.iosInterstitial, "a wrong unit falls back to Google's test one")
    }

    @Test
    fun `app-ads txt names the publisher for Google`() {
        assertEquals("google.com, pub-8409808508228842, DIRECT, f08c47fec0942fa0\n", APP_ADS_TXT)
    }

    @Test
    fun `the developer's phones and double-your-win are kept within bounds`() {
        val clean = AppSettings.clean(AppConfig(
            adTesters = listOf(" ab12cd ", "AB12CD", "", "x".repeat(100)),
            economy = com.teera.core.Economy(doubleWinPerDay = 99),
        ))
        assertEquals(listOf("ab12cd", "x".repeat(64)), clean.adTesters)
        assertEquals(20, clean.economy.doubleWinPerDay)
    }
}
