package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.ServerRole
import com.dango.common.models.ServerStatus
import com.dango.manager.database.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.webRoutes(
    playerRepo: PlayerRepository,
    statsRepo: StatsRepository,
    serverRepo: ServerRepository,
    memberRepo: MemberRepository,
    serverDataLocalDir: String,
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
    likeRepo: LikeRepository = LikeRepository(),
) {
    get("/me/transactions") {
        val principal = call.principal<JWTPrincipal>()
        val uuid =
            principal?.payload?.getClaim("uuid")?.asString()
                ?: return@get call.respondText("Unauthorized", status = HttpStatusCode.Unauthorized)

        val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 20

        val history =
            transaction {
                playerRepo.getTransactionHistory(uuid, limit)
            }

        val entries =
            history.map { row ->
                TransactionHistoryEntry(
                    id = row[EconomyTransactions.id],
                    amount = row[EconomyTransactions.amount],
                    balanceAfter = row[EconomyTransactions.balanceAfter],
                    reason = row[EconomyTransactions.reason],
                    serverName = row[EconomyTransactions.serverName],
                    timestamp = row[EconomyTransactions.timestamp].toString(),
                )
            }

        call.respond(TransactionHistoryResponse(transactions = entries))
    }

    post("/me/transfer") {
        val principal = call.principal<JWTPrincipal>()
        val fromUuid =
            principal?.payload?.getClaim("uuid")?.asString()
                ?: return@post call.respondText("Unauthorized", status = HttpStatusCode.Unauthorized)

        val request = call.receive<WebTransferRequest>()

        if (request.amount <= 0) {
            return@post call.respond(TransferResponse(false, "Amount must be positive"))
        }

        val result =
            transaction {
                val fromPlayer =
                    playerRepo.findByUuid(fromUuid)
                        ?: return@transaction TransferResponse(false, "Sender not found")

                val toPlayer =
                    playerRepo.findByName(request.toName)
                        ?: return@transaction TransferResponse(false, "Receiver not found")

                val toUuid = toPlayer[Players.uuid]

                if (fromUuid == toUuid) {
                    return@transaction TransferResponse(false, "Cannot transfer to yourself")
                }

                val (success, fromBalance, toBalance) =
                    playerRepo.transfer(
                        fromUuid = fromUuid,
                        toUuid = toUuid,
                        amount = request.amount,
                        reason = "Web送金: ${fromPlayer[Players.name]} → ${request.toName}",
                    )

                if (!success) {
                    return@transaction TransferResponse(false, "Insufficient balance", fromBalance = fromBalance)
                }

                TransferResponse(true, "Transfer successful", fromBalance, toBalance)
            }

        call.respond(result)
    }

    get("/me/stats") {
        val principal = call.principal<JWTPrincipal>()
        val uuid =
            principal?.payload?.getClaim("uuid")?.asString()
                ?: return@get call.respondText("Unauthorized", status = HttpStatusCode.Unauthorized)

        val result =
            transaction {
                val player = playerRepo.findByUuid(uuid) ?: return@transaction null

                val blocks = statsRepo.getBlockStats(uuid)
                val mobKills = statsRepo.getMobKillStats(uuid)
                val blockPlaces = statsRepo.getBlockPlaceStats(uuid)
                val playtimeByServer = statsRepo.getPlaytimeByServer(uuid)
                val totalPlaytime = statsRepo.getTotalPlaytime(uuid)

                val levels = calculatePlayerLevels(uuid, statsRepo)

                val playerResponse =
                    PlayerResponse(
                        uuid = player[Players.uuid],
                        name = player[Players.name],
                        balance = player[Players.balance],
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

                MyPageResponse(playerResponse, levels, statsResponse, milestonesResponse)
            }

        if (result == null) {
            call.respondText("Player not found", status = HttpStatusCode.NotFound)
        } else {
            call.respond(result)
        }
    }

    get("/servers/{name}/world/download") {
        val principal = call.principal<JWTPrincipal>()
        val uuid =
            principal?.payload?.getClaim("uuid")?.asString()
                ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("unauthorized", "認証が必要です"))

        val name =
            call.parameters["name"]
                ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "サーバー名が必要です"),
                )

        val dbResult =
            transaction {
                val server = serverRepo.findByName(name) ?: return@transaction null to null
                val role = memberRepo.getRole(name, uuid)
                server to role
            }

        val (server, role) = dbResult
        if (server == null) {
            return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "サーバーが見つかりません"))
        }
        if (role != ServerRole.OWNER) {
            return@get call.respond(
                HttpStatusCode.Forbidden,
                ErrorResponse("forbidden", "オーナーのみエクスポートできます"),
            )
        }
        if (server[Servers.status] != ServerStatus.STOPPED.name) {
            return@get call.respond(
                HttpStatusCode.Conflict,
                ErrorResponse("conflict", "サーバーを停止してからエクスポートしてください"),
            )
        }

        val baseDir = File(serverDataLocalDir).toPath().toRealPath()
        val serverDir = File(serverDataLocalDir, name)
        if (!serverDir.toPath().toRealPath().startsWith(baseDir)) {
            return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("bad_request", "不正なサーバー名です"))
        }

        val worldDirs =
            listOf("world", "world_nether", "world_the_end")
                .map { File(serverDir, it) }
                .filter { it.isDirectory }

        if (worldDirs.isEmpty()) {
            return@get call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse("not_found", "ワールドデータが見つかりません"),
            )
        }

        call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"$name-world.zip\"")
        call.respondOutputStream(ContentType.Application.Zip) {
            ZipOutputStream(this).use { zip ->
                for (worldDir in worldDirs) {
                    val basePath = serverDir.toPath()
                    worldDir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val realPath = file.toPath().toRealPath()
                        if (!realPath.startsWith(baseDir)) return@forEach
                        val entryPath = basePath.relativize(file.toPath()).toString()
                        zip.putNextEntry(ZipEntry(entryPath))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    get("/servers/{name}/like-status") {
        val principal = call.principal<JWTPrincipal>()
        val uuid =
            principal?.payload?.getClaim("uuid")?.asString()
                ?: return@get call.respondText("Unauthorized", status = HttpStatusCode.Unauthorized)

        val name =
            call.parameters["name"]
                ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )

        val result =
            transaction {
                val liked = likeRepo.isLikedBy(uuid, name)
                val count = likeRepo.getLikeCount(name)
                ToggleLikeResponse(liked = liked, likeCount = count)
            }

        call.respond(result)
    }
}
