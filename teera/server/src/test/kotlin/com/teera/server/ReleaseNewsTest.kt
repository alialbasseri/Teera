package com.teera.server

import com.teera.room.AdminState
import com.teera.room.Pusher
import com.teera.room.Records
import com.teera.room.ReleaseNews
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReleaseNewsTest {

    private class Books(val settings: MutableMap<String, String>) : Records {
        override suspend fun loadSettings(): Map<String, String> = settings.toMap()
        override fun saveSetting(key: String, value: String) { settings[key] = value }
        override suspend fun pushable(): List<String> = listOf("ali", "sara", "banned")
    }

    private class Phones : Pusher {
        val told = mutableListOf<String>()
        override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) { told += playerId }
    }

    @Test
    fun `a new version is told to everybody once, and never without the books`() = runBlocking {
        val admin = AdminState().apply { banned["banned"] = "x" }
        val phones = Phones()

        // No books awake: nothing sent, since it could not be remembered.
        assertNull(ReleaseNews.announce(Books(mutableMapOf()), phones, admin, "2.0.0"))
        assertEquals(emptyList(), phones.told)

        val books = Books(mutableMapOf("remindersOn" to "true", ReleaseNews.KEY to "1.9.0"))
        assertEquals(2, ReleaseNews.announce(books, phones, admin, "2.0.0"), "everybody but the barred")
        assertEquals(listOf("ali", "sara"), phones.told)
        assertNull(ReleaseNews.announce(books, phones, admin, "2.0.0"), "the second start sends nothing")
        assertEquals(2, phones.told.size)
    }
}
