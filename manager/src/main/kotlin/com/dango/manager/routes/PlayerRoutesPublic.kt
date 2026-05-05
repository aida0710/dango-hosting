package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.manager.database.*
import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun Route.playerRoutesPublic(
    playerRepo: PlayerRepository,
    statsRepo: StatsRepository,
    milestoneRepo: MilestoneRepository,
) {
    route("/players") {
        get("/{name}") {
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing player name"),
                )

            val result =
                transaction {
                    val player = playerRepo.findByName(name) ?: return@transaction null

                    val uuid = player[Players.uuid]

                    val blocks = statsRepo.getBlockStats(uuid)
                    val mobKills = statsRepo.getMobKillStats(uuid)
                    val blockPlaces = statsRepo.getBlockPlaceStats(uuid)
                    val playtimeByServer = statsRepo.getPlaytimeByServer(uuid)
                    val totalPlaytime = statsRepo.getTotalPlaytime(uuid)

                    val levels = calculatePlayerLevels(uuid, statsRepo)

                    val publicPlayer =
                        PublicPlayerResponse(
                            uuid = uuid,
                            name = player[Players.name],
                            title = player[Players.title],
                            createdAt = player[Players.createdAt].toString(),
                        )

                    val statsResponse =
                        PlayerStatsResponse(
                            playerUuid = uuid,
                            blocks = blocks,
                            mobKills = mobKills,
                            blockPlaces = blockPlaces,
                            playtimeSeconds = totalPlaytime,
                            playtimeByServer = playtimeByServer,
                        )

                    val milestoneEntries = milestoneRepo.getPlayerMilestones(uuid)
                    val achievedCount = milestoneEntries.count { it.achieved }
                    val milestonesResponse =
                        PlayerMilestonesResponse(
                            milestones = milestoneEntries,
                            achievedCount = achievedCount,
                            totalCount = MilestoneType.entries.size,
                        )

                    PublicProfileResponse(publicPlayer, levels, statsResponse, milestonesResponse)
                }

            if (result == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Player not found"))
            } else {
                call.respond(result)
            }
        }
    }
}
