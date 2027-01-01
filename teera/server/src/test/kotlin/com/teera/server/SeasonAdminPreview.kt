package com.teera.server

import com.teera.core.Protocol
import com.teera.core.Store
import com.teera.core.StoreItem
import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.LiveNow
import com.teera.room.adminPage
import java.io.File
import kotlinx.serialization.builtins.ListSerializer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Item 6: the admin's «المهام والمواسم» page (missions, the stars road, the season's ticket as
 * plain fields), written to build/admin-season.html to look at in a browser. It opens on that
 * page, and the store's things for the prize lists come with it (no server behind a file).
 */
class SeasonAdminPreview {
    @Test
    fun `the season page draws, and no JSON box is left`() {
        val page = adminPage(AdminOverview(LiveNow(online = 6, rooms = 2, playing = 1, watchers = 2, peakToday = 9), null, AdminSettings()))
        assertTrue("id=\"page-season\"" in page && "id=\"seasonPass\"" in page && "id=\"seasonRoad\"" in page && "id=\"seasonMissions\"" in page)
        assertFalse("id=\"ecoMissions\"" in page || "id=\"ecoRoad\"" in page || "id=\"ecoPass\"" in page, "the JSON boxes are gone")
        assertFalse("باس الموسم" in page)
        val catalog = Protocol.json.encodeToString(ListSerializer(StoreItem.serializer()), Store.CATALOG)
        // A file has no server: the page opens on «المهام والمواسم» and the store's list answers from here.
        val stub = "<script>try{sessionStorage.setItem('teera-admin-page','season')}catch(e){}" +
            "var __f=window.fetch;window.fetch=function(u,o){if(String(u).indexOf('/store/catalog')>=0)return Promise.resolve(new Response(" +
            Protocol.json.encodeToString(kotlinx.serialization.serializer<String>(), catalog) +
            ",{status:200,headers:{'Content-Type':'application/json'}}));return __f.apply(this,arguments)};</script>"
        val withStub = page.replaceFirst("<head>", "<head>$stub")
        File("build/admin-season.html").writeText(withStub)
    }
}
