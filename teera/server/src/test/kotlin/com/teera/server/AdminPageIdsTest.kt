package com.teera.server

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every element the admin page's scripts reach by id is on the page. One that is missing stops
 * the rest of its script with an error, and every card after it goes dead (the combined test,
 * Dec 26: a merge brought back the old words table's script after item 4 had removed the table).
 */
class AdminPageIdsTest {
    @Test
    fun `every id the admin page's scripts use is on the page`() {
        val page = File("../room/src/main/resources/admin/index.html").readText()
        val ids = Regex("""id="([^"]+)"""").findAll(page).map { it.groupValues[1] }.toSet() +
            // Ids the scripts write into the page themselves.
            Regex("""id=\\?['"]([A-Za-z0-9_-]+)""").findAll(page).map { it.groupValues[1] }.toSet()
        val used = Regex("""\$\("([A-Za-z0-9_-]+)"\)""").findAll(page).map { it.groupValues[1] }.toSet()
        val missing = used - ids
        assertTrue(missing.isEmpty(), "used by the admin page's scripts but not on the page: $missing")
    }
}
