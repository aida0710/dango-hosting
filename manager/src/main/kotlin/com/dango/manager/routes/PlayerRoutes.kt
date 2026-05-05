@file:Suppress("MatchingDeclarationName")

package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.manager.database.EconomyTransactions
import com.dango.manager.database.LogRepository
import com.dango.manager.database.PlayerRepository
import com.dango.manager.database.Players
import com.dango.manager.database.RankRepository
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Serializable
data class AdminPlayerResponse(
    val uuid: String,
    val name: String,
    val balance: Long,
    val title: String?,
    val rank: String,
    val maxServers: Int,
    val serverCount: Int,
    val createdAt: String,
)

private fun ResultRow.toPlayerResponse() =
    PlayerResponse(
        uuid = this[Players.uuid],
        name = this[Players.name],
        balance = this[Players.balance],
        title = this[Players.title],
        createdAt = this[Players.createdAt].toString(),
    )

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.playerRoutes(
    playerRepo: PlayerRepository,
    logRepo: LogRepository,
    rankRepo: RankRepository,
) {
    route("/players") {
        get {
            val players =
                transaction {
                    val allPlayers = playerRepo.listAll()
                    allPlayers.map { row ->
                        val uuid = row[Players.uuid]
                        val rank = rankRepo.getRank(uuid)
                        val serverCount = rankRepo.countOwnedServers(uuid)
                        AdminPlayerResponse(
                            uuid = row[Players.uuid],
                            name = row[Players.name],
                            balance = row[Players.balance],
                            title = row[Players.title],
                            rank = rank.name,
                            maxServers = rank.maxServers,
                            serverCount = serverCount,
                            createdAt = row[Players.createdAt].toString(),
                        )
                    }
                }
            call.respond(players)
        }

        post("/register") {
            val request = call.receive<RegisterPlayerRequest>()
            val player =
                transaction {
                    playerRepo.upsert(request.uuid, request.name)
                    rankRepo.ensureRank(request.uuid)
                    playerRepo.findByUuid(request.uuid)
                } ?: return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("internal_error", "Player not found after registration"),
                )
            call.respond(player.toPlayerResponse())
        }

        get("/by-name/{name}") {
            val name =
                call.parameters["name"] ?: return@get call.respondText(
                    "Missing player name",
                    status = HttpStatusCode.BadRequest,
                )
            val player =
                transaction { playerRepo.findByName(name) } ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse("not_found", "Player not found"),
                )
            call.respond(player.toPlayerResponse())
        }

        get("/{uuid}") {
            val uuid =
                call.parameters["uuid"] ?: return@get call.respondText(
                    "Missing player UUID",
                    status = HttpStatusCode.BadRequest,
                )
            val player =
                transaction { playerRepo.findByUuid(uuid) } ?: return@get call.respondText(
                    "Player not found",
                    status = HttpStatusCode.NotFound,
                )
            call.respond(player.toPlayerResponse())
        }

        post("/{uuid}/balance") {
            val uuid =
                call.parameters["uuid"] ?: return@post call.respondText(
                    "Missing player UUID",
                    status = HttpStatusCode.BadRequest,
                )
            val request = call.receive<BalanceUpdateRequest>()

            if (request.amount !in -1_000_000_000_000L..1_000_000_000_000L) {
                return@post call.respondText(
                    "Amount out of range",
                    status = HttpStatusCode.BadRequest,
                )
            }

            val result =
                transaction {
                    if (playerRepo.findByUuid(uuid) == null) {
                        return@transaction Triple("not_found", null, null as ResultRow?)
                    }

                    val success =
                        playerRepo.updateBalance(
                            uuid = uuid,
                            amount = request.amount,
                            reason = request.reason,
                            serverName = request.serverName,
                        )

                    if (!success) {
                        return@transaction Triple("insufficient", null, null)
                    }

                    logRepo.log(
                        "balance_update",
                        "Player $uuid balance changed by ${request.amount}: ${request.reason}",
                        playerUuid = uuid,
                        serverName = request.serverName,
                    )

                    Triple(null, null, playerRepo.findByUuid(uuid))
                }

            val (error, _, updated) = result
            when (error) {
                "not_found" -> call.respondText("Player not found", status = HttpStatusCode.NotFound)
                "insufficient" -> call.respondText("Insufficient balance", status = HttpStatusCode.BadRequest)
                else -> {
                    if (updated == null) {
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            ErrorResponse("internal_error", "Player not found after update"),
                        )
                    } else {
                        call.respond(updated.toPlayerResponse())
                    }
                }
            }
        }

        post("/transfer") {
            val request = call.receive<TransferRequest>()

            if (request.amount <= 0) {
                return@post call.respond(TransferResponse(false, "Amount must be positive"))
            }
            if (request.fromUuid == request.toUuid) {
                return@post call.respond(TransferResponse(false, "Cannot transfer to yourself"))
            }

            val result =
                transaction {
                    if (playerRepo.findByUuid(request.fromUuid) == null) {
                        return@transaction TransferResponse(false, "Sender not found")
                    }
                    if (playerRepo.findByUuid(request.toUuid) == null) {
                        return@transaction TransferResponse(false, "Receiver not found")
                    }

                    val (success, fromBalance, toBalance) =
                        playerRepo.transfer(
                            fromUuid = request.fromUuid,
                            toUuid = request.toUuid,
                            amount = request.amount,
                            reason = request.reason,
                            serverName = request.serverName,
                        )

                    if (!success) {
                        return@transaction TransferResponse(false, "Insufficient balance", fromBalance = fromBalance)
                    }

                    logRepo.log(
                        "transfer",
                        "Transfer ${request.amount} from ${request.fromUuid} to ${request.toUuid}: ${request.reason}",
                        playerUuid = request.fromUuid,
                        serverName = request.serverName,
                    )

                    TransferResponse(true, "Transfer successful", fromBalance, toBalance)
                }

            call.respond(result)
        }

        post("/{uuid}/title") {
            val uuid =
                call.parameters["uuid"]
                    ?: return@post call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)
            val request = call.receive<SetTitleRequest>()

            if (request.title.length > 8) {
                return@post call.respond(TitleResponse(false, "称号は8文字以内で設定してください"))
            }
            if (request.title.isBlank()) {
                return@post call.respond(TitleResponse(false, "称号を入力してください"))
            }

            val result =
                transaction {
                    if (playerRepo.findByUuid(uuid) == null) {
                        return@transaction TitleResponse(false, "プレイヤーが見つかりません")
                    }

                    val cost = 500L
                    val success = playerRepo.updateBalance(uuid, -cost, "称号設定: ${request.title}")
                    if (!success) {
                        return@transaction TitleResponse(false, "残高が不足しています（必要: $cost）")
                    }

                    playerRepo.setTitle(uuid, request.title)
                    val newBalance = playerRepo.getBalance(uuid)
                    TitleResponse(true, "称号を「${request.title}」に設定しました", request.title, newBalance)
                }

            call.respond(result)
        }

        get("/{uuid}/transactions") {
            val uuid =
                call.parameters["uuid"]
                    ?: return@get call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)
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

        delete("/{uuid}/title") {
            val uuid =
                call.parameters["uuid"]
                    ?: return@delete call.respondText("Missing uuid", status = HttpStatusCode.BadRequest)
            transaction { playerRepo.setTitle(uuid, null) }
            call.respond(TitleResponse(true, "称号を削除しました"))
        }
    }
}
