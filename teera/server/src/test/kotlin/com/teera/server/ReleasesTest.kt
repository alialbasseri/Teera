package com.teera.server

import com.teera.core.CHANGELOG
import com.teera.core.releaseOf
import com.teera.room.LATEST_APP_NAME
import com.teera.room.LatestApp
import com.teera.room.VERSION_URL
import com.teera.room.AppSettings
import com.teera.room.landingPage
import com.teera.room.LiveCount
import com.teera.room.versionUrl
import com.teera.room.updatesPage
import com.teera.room.siteDate
import com.teera.room.notesCount
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Item 7: «شنو الجديد» follows every release by itself. A version with no notes in the game's
 * list fails the build, so the game, the website and the push all say what the new one brought.
 */
class ReleasesTest {
    private fun root() = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    private fun versionIn(path: String, pattern: Regex): String {
        val text = File(root(), path).readText()
        return assertNotNull(pattern.find(text), "no version in $path").groupValues[1]
    }

    @Test
    fun `every platform's version has its notes`() {
        val versions = mapOf(
            "server" to LATEST_APP_NAME,
            "android" to versionIn("app/build.gradle.kts", Regex("versionName = \"([0-9.]+)\"")),
            "web" to versionIn("web/src/wasmJsMain/kotlin/com/teera/app/WebPlatform.kt", Regex("VERSION_NAME = \"([0-9.]+)\"")),
            "iphone" to versionIn("iphone/src/iosMain/kotlin/com/teera/app/IosPlatform.kt", Regex("VERSION_NAME = \"([0-9.]+)\"")),
            "windows" to versionIn("desktop/build.gradle.kts", Regex("val windowsVersion = \"([0-9.]+)\"")),
            "version.json" to versionIn("downloads/version.json", Regex("\"name\": *\"([0-9.]+)\"")),
        )
        versions.forEach { (where, v) -> assertNotNull(releaseOf(v), "$where is $v but CHANGELOG (core Releases.kt) has no notes for it") }
    }

    @Test
    fun `the website shows the newest version's own notes`() {
        try {
            LatestApp.reset()
            val page = landingPage("https://teera.techvisi0n.com", LiveCount(0, 0))
            val notes = releaseOf(LATEST_APP_NAME)!!.notes
            assertTrue("شنو الجديد" in page)
            File("build/landing-preview.html").writeText(page)
            assertTrue(notes.first().replace("&", "&amp;") in page, "the first note of $LATEST_APP_NAME is on the page")
            // A version file naming an older version than this server's list still shows the list's notes.
            LatestApp.update("""{"code": 35, "name": "$LATEST_APP_NAME", "notes": ["سطر-من-ملف-النسخة"]}""")
            assertTrue("سطر-من-ملف-النسخة" !in landingPage("https://teera.techvisi0n.com", LiveCount(0, 0)))
        } finally {
            LatestApp.reset()
        }
    }

    @Test
    fun `each server reads the version file of its own branch`() {
        assertEquals(VERSION_URL, versionUrl(null))
        assertEquals(VERSION_URL, versionUrl(""))
        assertEquals(VERSION_URL, versionUrl("../../evil"))
        assertTrue(versionUrl("teera-2.0-staging").endsWith("/teera-2.0-staging/teera/downloads/version.json"))
        assertEquals(VERSION_URL, versionUrl("claude/android-domino-multiplayer-0drvhg"))
    }

    @Test
    fun `the tour from the admin page is cleaned like every other setting`() {
        val saved = """{"updateTour":{"on":true,"id":"","forVersion":"3.0","pages":[{"title":"x","lines":["1","2","3","4"],"picture":"http://bad"}]}}"""
        val tour = AppSettings.parse(saved).updateTour
        assertEquals("3.0", tour.id)
        assertEquals(3, tour.pages.single().lines.size)
        assertEquals("none", tour.pages.single().picture)
        assertEquals(CHANGELOG.first().version, "3.0")
    }

    @Test
    fun `the updates page lists every version, newest open, older folded`() {
        val page = updatesPage("https://teera.techvisi0n.com")
        File("build/updates-preview.html").writeText(page)
        CHANGELOG.forEach { assertTrue("نسخة ${it.version}<" in page, it.version) }
        assertEquals(3, Regex("<article class=\"rel\"").findAll(page).count())
        assertEquals(CHANGELOG.size - 3, Regex("<details class=\"rel\"").findAll(page).count())
        assertTrue("الأحدث" in page && "{{" !in page && "<link rel=\"canonical\" href=\"https://teera.techvisi0n.com/updates\">" in page)
        assertTrue("/updates" in landingPage("https://x", LiveCount(0, 0)))
        assertEquals("20 كانون الأول 2026", siteDate("2026-12-20"))
        assertEquals("قريباً", siteDate("قريباً"))
        assertEquals(listOf("ملاحظة وحدة", "ملاحظتين", "5 ملاحظات", "15 ملاحظة"), listOf(1, 2, 5, 15).map(::notesCount))
    }
}
