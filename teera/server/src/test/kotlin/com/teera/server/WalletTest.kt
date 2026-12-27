package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.UnlockMode
import com.teera.core.shortCodeOf
import com.teera.room.AppSettings
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.h2.jdbcx.JdbcDataSource

/** Dinars, unlocks, purchases counted once, and friends' invites paying out once. */
class WalletTest {
    private var now = 1_800_000_000_000L

    private fun books(): SqlRecords {
        val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }
        return SqlRecords(source, clock = { now })
    }

    @Test
    fun `dinars open a look once, and never below nothing`() = runBlocking {
        val books = books()
        assertEquals(0 to emptyList(), books.wallet("ali"))
        assertNull(books.buyWithDinars("ali", "WINTER", 500), "too few")
        assertEquals(600, books.addDinars("ali", 600))
        assertEquals(100 to listOf("WINTER"), books.buyWithDinars("ali", "WINTER", 500))
        // Opened already: nothing more is taken.
        assertEquals(100 to listOf("WINTER"), books.buyWithDinars("ali", "WINTER", 500))
        assertEquals(100 to listOf("WINTER"), books.wallet("ali"))
    }

    @Test
    fun `a purchase is counted once`() = runBlocking {
        val books = books()
        assertTrue(books.firstUseOfPurchase("token-1", "ali", "dinars_1000"))
        assertFalse(books.firstUseOfPurchase("token-1", "ali", "dinars_1000"))
        assertFalse(books.firstUseOfPurchase("token-1", "sara", "dinars_1000"))
    }

    @Test
    fun `an invite is kept for a new player only, and pays once`() = runBlocking {
        val books = books()
        val ali = UUID.randomUUID().toString()
        val sara = UUID.randomUUID().toString()
        val old = UUID.randomUUID().toString()
        books.playerSeen(ali, "Ali", "")
        books.playerSeen(old, "Old", "")
        books.flush()
        now += 8L * 24 * 60 * 60_000
        books.playerSeen(sara, "Sara", "")
        books.flush()
        assertEquals(ali, books.playerByCode(shortCodeOf(ali)))
        assertFalse(books.saveInvite(sara, sara), "not oneself")
        assertFalse(books.saveInvite(old, ali), "not somebody who came over a week ago")
        assertTrue(books.saveInvite(sara, ali))
        assertFalse(books.saveInvite(sara, old), "only once")
        assertEquals(1 to 0, books.invitesOf(ali))
        assertEquals(listOf(sara to ali), books.invitesToReward(listOf(sara, old)))
        assertEquals(emptyList(), books.invitesToReward(listOf(sara)), "paid already")
        assertEquals(1 to 1, books.invitesOf(ali))
    }

    @Test
    fun `the page's switches are kept within sense`() {
        val wild = AppConfig(
            androidRewarded = "anything", iosInterstitial = "ca-app-pub-1234567890123456/1234567890",
            unlock = mapOf("WINTER" to UnlockMode.DINAR, "HACK" to UnlockMode.DINAR, "RAMADAN" to "free"),
            price = mapOf("WINTER" to -5), reviewEvery = 999, inviteReward = -1,
        )
        val clean = AppSettings.clean(wild)
        assertEquals(AppConfig().androidRewarded, clean.androidRewarded)
        assertEquals("ca-app-pub-1234567890123456/1234567890", clean.iosInterstitial)
        assertEquals(mapOf("WINTER" to UnlockMode.DINAR, "RAMADAN" to UnlockMode.DINAR), clean.unlock, "looks are always bought with dinars")
        assertEquals(1, clean.priceOf("WINTER"))
        assertEquals(50, clean.reviewEvery)
        assertEquals(0, clean.inviteReward)
        assertFalse(AppConfig().adsOn, "ads start off")
        assertFalse(AppConfig().purchasesOn, "the store starts off")
        assertEquals(clean, AppSettings.parse(AppSettings.encode(clean)))
    }
}
