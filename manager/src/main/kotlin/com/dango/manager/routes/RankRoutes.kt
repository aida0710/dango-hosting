@file:Suppress("MatchingDeclarationName")

package com.dango.manager.routes

import com.dango.common.api.ErrorResponse
import com.dango.common.api.MilestoneType
import com.dango.common.api.RankResponse
import com.dango.common.api.RankUpdateRequest
import com.dango.common.models.Rank
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.database.MilestoneRepository
import com.dango.manager.database.PlayerRepository
import com.dango.manager.database.RankRepository
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Serializable
data class AdminSetRankRequest(
    val rank: String,
)

@Suppress("LongMethod")
fun Route.rankRoutes(
    rankRepo: RankRepository,
    playerRepo: PlayerRepository,
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
) {
    // 管理者によるランク直接設定
    put("/ranks/{uuid}") {
        if (call.rejectDynamicServer()) return@put
        val uuid =
            call.parameters["uuid"] ?: return@put call.respondText(
                "Missing UUID",
                status = HttpStatusCode.BadRequest,
            )
        val request = call.receive<AdminSetRankRequest>()
        val rank =
            try {
                Rank.valueOf(request.rank)
            } catch (_: IllegalArgumentException) {
                return@put call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Invalid rank: ${request.rank}"),
                )
            }
        val response =
            transaction {
                rankRepo.ensureRank(uuid)
                rankRepo.setRank(uuid, rank)
                val currentServers = rankRepo.countOwnedServers(uuid)
                RankResponse(
                    playerUuid = uuid,
                    rank = rank,
                    maxServers = rank.maxServers,
                    currentServers = currentServers,
                )
            }
        call.respond(response)
    }

    get("/players/{uuid}/rank") {
        val uuid =
            call.parameters["uuid"] ?: return@get call.respondText(
                "Missing UUID",
                status = HttpStatusCode.BadRequest,
            )
        val response =
            transaction {
                rankRepo.ensureRank(uuid)
                val rank = rankRepo.getRank(uuid)
                val currentServers = rankRepo.countOwnedServers(uuid)
                RankResponse(
                    playerUuid = uuid,
                    rank = rank,
                    maxServers = rank.maxServers,
                    currentServers = currentServers,
                )
            }
        call.respond(response)
    }

    post("/players/{uuid}/rank") {
        val uuid =
            call.parameters["uuid"] ?: return@post call.respondText(
                "Missing UUID",
                status = HttpStatusCode.BadRequest,
            )
        val request = call.receive<RankUpdateRequest>()

        if (!request.purchaseUpgrade) {
            return@post call.respondText("No action specified", status = HttpStatusCode.BadRequest)
        }

        val currentRank = transaction { rankRepo.getRank(uuid) }
        val nextRank = currentRank.next()
        if (nextRank == null) {
            return@post call.respondText("Already at max rank", status = HttpStatusCode.Conflict)
        }

        val result =
            transaction {
                val success = playerRepo.updateBalance(uuid, -nextRank.upgradeCost, "Rank upgrade to ${nextRank.name}")
                if (!success) {
                    return@transaction "Insufficient balance for rank upgrade (need ${nextRank.upgradeCost})" to null
                }
                rankRepo.setRank(uuid, nextRank)
                val milestoneType =
                    when (nextRank) {
                        Rank.PREMIUM -> MilestoneType.RANK_PREMIUM
                        Rank.VIP -> MilestoneType.RANK_VIP
                        else -> null
                    }
                if (milestoneType != null) {
                    milestoneRepo.achieveWithReward(uuid, milestoneType, playerRepo)
                }
                val rank = rankRepo.getRank(uuid)
                val currentServers = rankRepo.countOwnedServers(uuid)
                null to
                    RankResponse(
                        playerUuid = uuid,
                        rank = rank,
                        maxServers = rank.maxServers,
                        currentServers = currentServers,
                    )
            }

        val (error, response) = result
        if (error != null) {
            return@post call.respondText(error, status = HttpStatusCode.BadRequest)
        }
        call.respond(response!!)
    }
}
