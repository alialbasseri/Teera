package com.teera.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** The Windows app in the tray asks here for what waits for it (PollBox). */
fun Route.pollPoint(box: PollBox) {
    get("/push/poll") {
        val token = call.request.queryParameters["t"].orEmpty()
        if (!PollBox.NAME.matches(token)) {
            call.respondText("[]", ContentType.Application.Json, HttpStatusCode.BadRequest)
        } else {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            call.respondText(box.take(token), ContentType.Application.Json)
        }
    }
}
