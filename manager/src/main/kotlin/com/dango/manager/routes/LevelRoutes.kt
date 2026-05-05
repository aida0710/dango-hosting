package com.dango.manager.routes

import com.dango.common.api.LeaderboardEntry
import com.dango.common.api.LeaderboardResponse
import com.dango.common.api.LevelInfo
import com.dango.common.api.PlayerLevelsResponse
import com.dango.common.models.LevelType
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.database.PlayerRepository
import com.dango.manager.database.Players
import com.dango.manager.database.StatsRepository
import com.dango.manager.levels.LevelCalculator
import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun Route.levelRoutes(statsRepo: StatsRepository) {
    route("/levels") {
        get("/player/{uuid}") {
            if (call.rejectDynamicServer()) return@get
            val uuid =
                call.parameters["uuid"]
                    ?: return@get call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)

            val levels = transaction { calculatePlayerLevels(uuid, statsRepo) }
            call.respond(PlayerLevelsResponse(uuid, levels))
        }
    }
}

fun Route.leaderboardRoutes(
    statsRepo: StatsRepository,
    playerRepo: PlayerRepository,
) {
    route("/leaderboard") {
        get("/{category}") {
            val category =
                call.parameters["category"]
                    ?: return@get call.respondText("Missing category", status = HttpStatusCode.BadRequest)

            val levelType =
                when (category) {
                    "miner" -> LevelType.MINER
                    "citizen" -> LevelType.CITIZEN
                    "merchant" -> LevelType.MERCHANT
                    "builder" -> LevelType.BUILDER
                    "slayer" -> LevelType.SLAYER
                    else -> return@get call.respondText("Invalid category", status = HttpStatusCode.BadRequest)
                }

            val entries =
                transaction {
                    val topPlayers =
                        when (category) {
                            "miner" -> statsRepo.getTopBlockMiners()
                            "citizen" -> statsRepo.getTopCitizens()
                            "merchant" -> statsRepo.getTopMerchants()
                            "builder" -> statsRepo.getTopBuilders()
                            "slayer" -> statsRepo.getTopMobKillers()
                            else -> emptyList()
                        }

                    topPlayers.map { (uuid, value) ->
                        val playerName = playerRepo.findByUuid(uuid)?.get(Players.name) ?: "Unknown"
                        LeaderboardEntry(uuid, playerName, LevelCalculator.calculateLevel(levelType, value), value)
                    }
                }
            call.respond(LeaderboardResponse(category, entries))
        }
    }
}

fun calculatePlayerLevels(
    uuid: String,
    statsRepo: StatsRepository,
): List<LevelInfo> =
    LevelType.entries.map { type ->
        val value =
            when (type) {
                LevelType.MINER -> statsRepo.getTotalBlocks(uuid)
                LevelType.CITIZEN -> statsRepo.getTotalPlaytime(uuid)
                LevelType.MERCHANT -> statsRepo.getTotalTransactions(uuid)
                LevelType.BUILDER -> statsRepo.getTotalBlockPlaces(uuid)
                LevelType.SLAYER -> statsRepo.getTotalMobKills(uuid)
            }
        val level = LevelCalculator.calculateLevel(type, value)
        val nextThreshold = LevelCalculator.getNextThreshold(type, level)
        LevelInfo(
            type = type,
            level = level,
            currentValue = value,
            nextLevelValue = nextThreshold,
            displayName = type.displayName,
        )
    }
