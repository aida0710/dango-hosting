package com.dango.manager.routes

import com.dango.common.api.MilestoneType
import com.dango.common.api.RedeemCodeRequest
import com.dango.manager.database.BonusCodeRepository
import com.dango.manager.database.MilestoneRepository
import com.dango.manager.database.PlayerRepository
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun Route.codeRoutes(
    bonusCodeRepo: BonusCodeRepository,
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
    playerRepo: PlayerRepository = PlayerRepository(),
) {
    route("/codes") {
        post("/redeem") {
            val request = call.receive<RedeemCodeRequest>()
            val result =
                transaction {
                    val response = bonusCodeRepo.redeemCode(request.playerUuid, request.code)
                    if (response.success) {
                        milestoneRepo.achieveWithReward(request.playerUuid, MilestoneType.REDEEM_CODE, playerRepo)
                    }
                    response
                }
            call.respond(result)
        }
    }
}
