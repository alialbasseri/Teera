package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Item 7: the tour after an update shows once, to the right builds, and the notes are one list. */
class UpdateTourTest {
    @Test
    fun `versions compare as numbers, part by part`() {
        assertTrue(compareVersions("3.0", "2.0.1") > 0)
        assertEquals(0, compareVersions("3.0", "3.0.0"))
        assertTrue(compareVersions("3.10", "3.9") > 0)
        assertTrue(compareVersions("2.0.1", "3.0") < 0)
    }

    @Test
    fun `the tour shows once to a build at least as new as what it tells of`() {
        val tour = UpdateTour()
        assertTrue(tour.dueFor("3.0", ""))
        assertTrue(tour.dueFor("3.0.0", "2.0.1"))
        assertFalse(tour.dueFor("3.0", tour.id), "seen once: not again")
        assertFalse(tour.dueFor("2.0.1", ""), "an older build has none of it")
        assertFalse(tour.copy(on = false).dueFor("3.0", ""), "switched off from the admin page")
        assertFalse(tour.copy(pages = emptyList()).dueFor("3.0", ""))
        assertTrue(tour.copy(id = "3.0-202612251900").dueFor("3.0", "3.0"), "a new id shows it again to everyone")
    }

    @Test
    fun `what the admin page sends is kept within sense`() {
        val messy = UpdateTour(
            id = "  ", forVersion = " 3.0x ",
            pages = List(12) { TourPage("عنوان طويل جداً جداً جداً جداً جداً جداً", listOf("a", "", "b", "c", "d"), "photo-from-web", "6-6,7-1,0|1") },
        ).clean()
        assertEquals("3.0", messy.forVersion)
        assertEquals("3.0", messy.id)
        assertEquals(8, messy.pages.size)
        val page = messy.pages.first()
        assertTrue(page.title.length <= 30)
        assertEquals(listOf("a", "b", "c"), page.lines)
        assertEquals(TourPicture.NONE, page.picture, "only the game's own pictures")
        assertEquals("6-6,0-1", page.tiles, "only bones that exist")
    }

    @Test
    fun `the default tour is short enough for a small phone`() {
        DEFAULT_TOUR_PAGES.forEach { p ->
            assertTrue(p.title.length <= 30 && p.lines.size <= 3 && p.lines.all { it.length <= 110 }, p.title)
            assertTrue(p.picture in TourPicture.ALL)
        }
        assertEquals(UpdateTour(), UpdateTour().clean(), "the game's own tour passes its own cleaning unchanged")
    }

    @Test
    fun `every version has its notes, newest first`() {
        assertEquals("3.0", CHANGELOG.first().version)
        assertNotNull(releaseOf("3.0.0"))
        assertEquals(CHANGELOG.size, CHANGELOG.map { it.version }.distinct().size)
        CHANGELOG.zipWithNext().forEach { (a, b) -> assertTrue(compareVersions(a.version, b.version) > 0, "${a.version} before ${b.version}") }
    }

    @Test
    fun `a widget page shows only on phones, and each tour counts on its own`() {
        val widget = TourPage("ويدجت طيرة", listOf("سطر"), TourPicture.WIDGET)
        val tour = UpdateTour(pages = listOf(TourPage("أ", listOf("1")), widget))
        assertEquals(2, tour.pagesFor(hasWidgets = true).size)
        assertEquals(listOf("أ"), tour.pagesFor(hasWidgets = false).map { it.title })
        assertEquals(TourPicture.WIDGET, UpdateTour(pages = listOf(widget)).clean().pages.single().picture)
        assertEquals(false, UpdateTour(pages = listOf(widget)).let { it.copy(pages = it.pagesFor(false)) }.dueFor("3.0", ""))
        assertEquals("tr-30", tourCampaign("3.0"))
        assertTrue(tourCampaign("3.0-202612261030").length <= 12)
        assertTrue(tourCampaign("3.0-202612261030") != tourCampaign("3.0-202612261045"))
    }
}
