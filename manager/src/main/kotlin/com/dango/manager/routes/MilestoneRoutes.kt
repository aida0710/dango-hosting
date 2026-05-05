package com.dango.manager.routes

import com.dango.common.api.AchieveMilestoneRequest
import com.dango.common.api.AchieveMilestoneResponse
import com.dango.common.api.MilestoneType
import com.dango.common.api.PlayerMilestonesResponse
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.database.MilestoneRepository
import com.dango.manager.database.PlayerRepository
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun Route.milestoneRoutes(
    milestoneRepo: MilestoneRepository,
    playerRepo: PlayerRepository,
) {
    route("/milestones") {
        post("/achieve") {
            val request = call.receive<AchieveMilestoneRequest>()

            val result =
                transaction {
                    val achieved = milestoneRepo.achieve(request.playerUuid, request.milestone)
                    if (achieved) {
                        playerRepo.updateBalance(
                            uuid = request.playerUuid,
                            amount = request.milestone.reward,
                            reason = "マイルストーン達成: ${request.milestone.displayName}",
                        )
                    }
                    AchieveMilestoneResponse(
                        achieved = achieved,
                        milestone = request.milestone,
                        reward = if (achieved) request.milestone.reward else 0L,
                    )
                }

            call.respond(result)
        }

        get("/player/{uuid}") {
            if (call.rejectDynamicServer()) return@get
            val uuid =
                call.parameters["uuid"] ?: return@get call.respondText(
                    "Missing player UUID",
                    status = HttpStatusCode.BadRequest,
                )

            val milestones = transaction { milestoneRepo.getPlayerMilestones(uuid) }
            val achievedCount = milestones.count { it.achieved }

            call.respond(
                PlayerMilestonesResponse(
                    milestones = milestones,
                    achievedCount = achievedCount,
                    totalCount = MilestoneType.entries.size,
                ),
            )
        }
    }
}
