package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Teera's social pages (item 30): only each platform's own site, only what is switched on. */
class SocialTest {
    @Test
    fun `an address counts only on the platform's own site`() {
        assertTrue(SocialPlatforms.fits("instagram", "https://www.instagram.com/teera.game"))
        assertTrue(SocialPlatforms.fits("instagram", "https://instagram.com/teera.game/"))
        assertTrue(SocialPlatforms.fits("tiktok", "https://www.tiktok.com/@teera.game"))
        assertTrue(SocialPlatforms.fits("telegram", "https://t.me/teeragame"))
        assertTrue(SocialPlatforms.fits("whatsapp", "https://whatsapp.com/channel/0029Va"))
        assertTrue(SocialPlatforms.fits("x", "https://x.com/teeragame"))
        assertFalse(SocialPlatforms.fits("instagram", "http://www.instagram.com/teera"), "https only")
        assertFalse(SocialPlatforms.fits("instagram", "https://instagram.com.evil.example/teera"), "look-alike host")
        assertFalse(SocialPlatforms.fits("instagram", "https://notinstagram.com/teera"), "look-alike host")
        assertFalse(SocialPlatforms.fits("instagram", "https://user@instagram.com/teera"), "no user part")
        assertFalse(SocialPlatforms.fits("facebook", "https://www.instagram.com/teera"), "another platform's site")
        assertFalse(SocialPlatforms.fits("myspace", "https://myspace.com/teera"), "not a platform the game knows")
        assertFalse(SocialPlatforms.fits("tiktok", "https://www.tiktok.com/@teera game"), "no spaces")
    }

    @Test
    fun `nothing shows until a page has an address and is on`() {
        assertTrue(Social().shown().isEmpty(), "the game ships with the card hidden")
        val s = Social(links = listOf(
            SocialLink("tiktok", "https://www.tiktok.com/@teera.game", on = true),
            SocialLink("instagram", "https://www.instagram.com/teera.game", on = true),
            SocialLink("facebook", "https://www.facebook.com/teera.game", on = false),
            SocialLink("youtube", "https://evil.example/teera", on = true),
        ))
        assertEquals(listOf("tiktok", "instagram"), s.shown().map { it.id }, "in the admin page's order")
        assertTrue(s.copy(on = false).shown().isEmpty(), "the whole card off")
    }

    @Test
    fun `the admin page's words are cleaned`() {
        val c = SocialPlatforms.clean(Social(title = "  تابعونا  ", links = listOf(
            SocialLink("youtube", "https://www.youtube.com/@teera.game", on = true),
            SocialLink("youtube", "https://www.youtube.com/@other", on = true),
            SocialLink("instagram", "https://evil.example/x", on = true),
            SocialLink("myspace", "https://myspace.com/teera", on = true),
        )))
        assertEquals("تابعونا", c.title)
        assertEquals(SocialPlatforms.ALL.size, c.links.size, "every platform once")
        assertEquals("youtube", c.links[0].id, "the page's order kept")
        assertEquals("https://www.youtube.com/@teera.game", c.links[0].url)
        val insta = c.links.first { it.id == "instagram" }
        assertEquals("", insta.url, "an address off its site is dropped")
        assertFalse(insta.on, "and the page with it")
        assertEquals(listOf("youtube"), c.shown().map { it.id })
    }

    @Test
    fun `an app from before this update reads a config without the pages`() {
        val old = Protocol.json.decodeFromString(AppConfig.serializer(), "{}")
        assertTrue(old.social.shown().isEmpty())
    }

    @Test
    fun `the cup's stream is only on a streaming site`() {
        assertEquals("https://www.youtube.com/@playteera/live", Social(live = "https://www.youtube.com/@playteera/live").liveUrl())
        assertEquals("https://kick.com/playteera", SocialPlatforms.clean(Social(live = " https://kick.com/playteera ")).live)
        assertEquals(null, Social(live = "https://evil.example/live").liveUrl())
        assertEquals("", SocialPlatforms.clean(Social(live = "http://www.twitch.tv/x")).live)
    }
}
