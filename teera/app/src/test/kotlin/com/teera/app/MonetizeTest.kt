package com.teera.app

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MonetizeTest {
    @Test
    fun `the rating window comes after every few matches, and not twice a month`() {
        val now = 1_800_000_000_000L
        assertTrue(ReviewPlan.due(matches = 3, every = 3, lastAskedAt = 0, now = now))
        assertFalse(ReviewPlan.due(matches = 4, every = 3, lastAskedAt = 0, now = now))
        assertFalse(ReviewPlan.due(matches = 3, every = 0, lastAskedAt = 0, now = now), "0 never asks")
        assertFalse(ReviewPlan.due(matches = 6, every = 3, lastAskedAt = now - 1_000, now = now), "asked lately")
    }

    @Test
    fun `an invite carries the link and the code`() {
        val words = Invites.message("ABC123")
        assertTrue("https://teera.techvisi0n.com/i/ABC123" in words)
        assertTrue("ABC123" in words.substringAfter("كود"))
    }
}
