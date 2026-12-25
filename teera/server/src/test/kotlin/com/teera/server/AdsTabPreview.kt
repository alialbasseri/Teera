package com.teera.server

import com.teera.core.AdRules
import com.teera.core.AppConfig
import com.teera.core.Economy
import com.teera.core.RealAds
import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.LiveNow
import com.teera.room.adminPage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Item 1: the admin page opened on its ads tab, as it is now (Google off, test units) and as
 * it would be at the store release (real units, 70 % Google), for the pictures Ali checks.
 */
class AdsTabPreview {
    private fun write(name: String, app: AppConfig) {
        val page = adminPage(AdminOverview(LiveNow(online = 6, rooms = 2, playing = 1, watchers = 2, peakToday = 9), null, AdminSettings(app = app)))
        // Opens on the ads page, like a developer who last looked there.
        val opened = page.replaceFirst("<head>", "<head><script>try{sessionStorage.setItem('teera-admin-page','ads')}catch(e){}</script>")
        File("build/$name.html").writeText(opened)
        assertTrue("id=\"adsStatus\"" in opened)
    }

    @Test
    fun `the ads tab draws, now and at the release`() {
        write("admin-ads-now", AppConfig())
        write(
            "admin-ads-release",
            AppConfig(
                adsOn = true,
                androidRewarded = RealAds.ANDROID_REWARDED, androidInterstitial = RealAds.ANDROID_INTERSTITIAL,
                iosRewarded = RealAds.IOS_REWARDED, iosInterstitial = RealAds.IOS_INTERSTITIAL,
                adRules = AdRules(googleShare = 70),
                economy = Economy(adDinars = 100, adsPerDay = 8),
            ),
        )
    }
}
