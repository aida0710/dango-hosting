package com.dango.manager.routes

import com.dango.common.api.PlayerSettingsResponse
import com.dango.common.api.PlayerSettingsUpdateRequest
import com.dango.manager.database.PlayerSettingsRepository
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun Route.playerSettingsRoutes(settingsRepo: PlayerSettingsRepository) {
    route("/players/{uuid}/settings") {
        get {
            val uuid =
                call.parameters["uuid"]
                    ?: return@get call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)
            val settings = transaction { settingsRepo.getSettings(uuid) }
            call.respond(PlayerSettingsResponse(showMenuItem = settings.showMenuItem))
        }

        put {
            val uuid =
                call.parameters["uuid"]
                    ?: return@put call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)
            val request = call.receive<PlayerSettingsUpdateRequest>()
            transaction { settingsRepo.updateSettings(uuid, showMenuItem = request.showMenuItem) }
            val updated = transaction { settingsRepo.getSettings(uuid) }
            call.respond(PlayerSettingsResponse(showMenuItem = updated.showMenuItem))
        }
    }
}
