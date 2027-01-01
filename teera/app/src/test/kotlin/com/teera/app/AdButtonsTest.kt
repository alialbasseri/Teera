package com.teera.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.teera.app.ui.AdOverlay
import com.teera.app.ui.HouseAdsNow
import com.teera.core.HouseAd
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Ali's Realme (Dec 2026): the ad's buttons (install now, skip, continue) were off the bottom
 * of the screen. The way to the app and the way on must be on screen whatever the ad is, on a
 * Realme-sized window, a short one and with big letters.
 */
@RunWith(RobolectricTestRunner::class)
class AdButtonsTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun clear() { HouseAdsNow.between = null }

    private fun buttonsShow(ad: HouseAd) {
        HouseAdsNow.between = ad
        compose.setContent { AdOverlay(onDone = {}, audio = {}) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("ad-open").assertIsDisplayed()
        compose.onNodeWithTag("ad-wait").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h857dp-xxhdpi")
    fun `the video ad's buttons are on a Realme screen`() =
        buttonsShow(HouseAd(id = "v", kind = "builtin:silencer"))

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h600dp-xxhdpi", fontScale = 1.3f)
    fun `the video ad's buttons are on a short screen with big letters`() =
        buttonsShow(HouseAd(id = "v", kind = "builtin:silencer"))

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h857dp-xxhdpi")
    fun `a tall uploaded picture leaves its buttons on a Realme screen`() =
        buttonsShow(HouseAd(id = "p", kind = "image", link = "https://example.com", ratio = 0.3f))

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h600dp-xxhdpi", fontScale = 1.3f)
    fun `a tall uploaded picture leaves its buttons on a short screen with big letters`() =
        buttonsShow(HouseAd(id = "p", kind = "image", link = "https://example.com", ratio = 0.3f))
}
