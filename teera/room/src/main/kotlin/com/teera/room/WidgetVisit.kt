package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

/**
 * Item 28, extra 5: «استلمها» on the home-screen widget takes the day's visit and its dinars
 * without opening the game. The same visit the app's hello makes (GameServer: the run of
 * days, freezes, the day's dinars), asked by the player's id as the hello is, and answered
 * with the day's news for the widget to draw. A second ask the same day changes nothing.
 */
fun Route.widgetVisit(records: Records, progress: ProgressBook, settings: () -> AppConfig) {
    post("/widget/visit/{id}") {
        val visitor = call.parameters["id"].orEmpty().take(64)
        if (visitor.length < 8 || records === Records.NONE) return@post call.respond(HttpStatusCode.BadRequest)
        val app = settings()
        if (!app.features.widget) return@post call.respond(HttpStatusCode.NotFound)
        val economy = app.economy
        val freezes = progress.freezes(visitor, economy)
        progress.seen(visitor, economy)
        val answer = records.dailyVisit(visitor, freezes)?.let { daily ->
            if (daily.froze > 0) progress.useFreezes(visitor, daily.froze, economy)
            val gift = dailyDinars(daily.streak, economy)
            val paid = gift > 0 && records.addDinars(visitor, gift) != null
            daily.copy(dinars = if (paid) gift else 0, freezes = freezes - daily.froze, tomorrow = dailyDinars(daily.streak + 1, economy))
        } ?: records.dailyNow(visitor) ?: ServerMessage.Daily(0, 0)
        Tallies.tap("widget", "click")?.let { records.track(Tallies.TAP, it, visitor) }
        call.respondText(Protocol.json.encodeToString(ServerMessage.Daily.serializer(), answer), ContentType.Application.Json)
    }
}
