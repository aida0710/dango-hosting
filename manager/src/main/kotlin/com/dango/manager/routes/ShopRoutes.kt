package com.dango.manager.routes

import com.dango.common.api.MilestoneType
import com.dango.common.api.ShopItemListResponse
import com.dango.common.api.ShopTransactionRequest
import com.dango.common.api.ShopTransactionResponse
import com.dango.common.models.LevelType
import com.dango.manager.auth.requireServerAccess
import com.dango.manager.database.*
import com.dango.manager.levels.LevelCalculator
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.shopRoutes(
    shopRepo: ShopRepository,
    playerRepo: PlayerRepository,
    logRepo: LogRepository,
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
    statsRepo: StatsRepository = StatsRepository(),
) {
    route("/shop") {
        get("/items") {
            val category = call.request.queryParameters["category"]
            val items = shopRepo.listItems(category)
            call.respond(ShopItemListResponse(items))
        }

        post("/buy") {
            val request = call.receive<ShopTransactionRequest>()
            if (!call.requireServerAccess(request.serverName)) return@post

            if (request.quantity <= 0 || request.quantity > 10000) {
                call.respond(ShopTransactionResponse(false, "数量は1〜10000の範囲で指定してください"))
                return@post
            }

            val result =
                transaction {
                    if (playerRepo.findByUuid(request.playerUuid) == null) {
                        return@transaction ShopTransactionResponse(false, "プレイヤーが見つかりません")
                    }

                    val item = shopRepo.findByItemId(request.itemId)
                    if (item == null) {
                        return@transaction ShopTransactionResponse(false, "アイテムが見つかりません")
                    }

                    val buyPrice = item.buyPrice
                    if (buyPrice == null) {
                        return@transaction ShopTransactionResponse(false, "このアイテムは購入できません")
                    }

                    val totalCost = buyPrice * request.quantity
                    val success =
                        playerRepo.updateBalance(
                            uuid = request.playerUuid,
                            amount = -totalCost,
                            reason = "ショップ購入: ${request.itemId} x${request.quantity}",
                            serverName = request.serverName,
                        )

                    if (!success) {
                        return@transaction ShopTransactionResponse(false, "残高が不足しています")
                    }

                    logRepo.log(
                        logType = "shop_buy",
                        message =
                            "Player ${request.playerUuid} bought " +
                                "${request.itemId} x${request.quantity} for $totalCost",
                        playerUuid = request.playerUuid,
                        serverName = request.serverName,
                    )

                    // マイルストーン: 商人レベル到達チェック
                    val merchantValue = statsRepo.getTotalTransactions(request.playerUuid)
                    val merchantLevel = LevelCalculator.calculateLevel(LevelType.MERCHANT, merchantValue)
                    val merchantThresholds =
                        listOf(
                            10 to MilestoneType.LEVEL_MERCHANT_10,
                            50 to MilestoneType.LEVEL_MERCHANT_50,
                            100 to MilestoneType.LEVEL_MERCHANT_100,
                            150 to MilestoneType.LEVEL_MERCHANT_150,
                        )
                    for ((threshold, mt) in merchantThresholds) {
                        if (merchantLevel >= threshold) {
                            if (milestoneRepo.achieve(request.playerUuid, mt)) {
                                playerRepo.updateBalance(
                                    request.playerUuid,
                                    mt.reward,
                                    "マイルストーン達成: ${mt.displayName}",
                                )
                            }
                        }
                    }

                    val newBalance = playerRepo.getBalance(request.playerUuid)
                    ShopTransactionResponse(true, "購入しました: ${request.itemId} x${request.quantity}", newBalance)
                }

            call.respond(result)
        }

        post("/sell") {
            val request = call.receive<ShopTransactionRequest>()
            if (!call.requireServerAccess(request.serverName)) return@post

            if (request.quantity <= 0 || request.quantity > 10000) {
                call.respond(ShopTransactionResponse(false, "数量は1〜10000の範囲で指定してください"))
                return@post
            }

            val result =
                transaction {
                    if (playerRepo.findByUuid(request.playerUuid) == null) {
                        return@transaction ShopTransactionResponse(false, "プレイヤーが見つかりません")
                    }

                    val item = shopRepo.findByItemId(request.itemId)
                    if (item == null) {
                        return@transaction ShopTransactionResponse(false, "アイテムが見つかりません")
                    }

                    val sellPrice = item.sellPrice
                    if (sellPrice == null) {
                        return@transaction ShopTransactionResponse(false, "このアイテムは売却できません")
                    }

                    val totalValue = sellPrice * request.quantity
                    val success =
                        playerRepo.updateBalance(
                            uuid = request.playerUuid,
                            amount = totalValue,
                            reason = "ショップ売却: ${request.itemId} x${request.quantity}",
                            serverName = request.serverName,
                        )

                    if (!success) {
                        return@transaction null
                    }

                    logRepo.log(
                        logType = "shop_sell",
                        message =
                            "Player ${request.playerUuid} sold " +
                                "${request.itemId} x${request.quantity} for $totalValue",
                        playerUuid = request.playerUuid,
                        serverName = request.serverName,
                    )

                    // マイルストーン: 商人レベル到達チェック
                    val merchantValue = statsRepo.getTotalTransactions(request.playerUuid)
                    val merchantLevel = LevelCalculator.calculateLevel(LevelType.MERCHANT, merchantValue)
                    val merchantThresholds =
                        listOf(
                            10 to MilestoneType.LEVEL_MERCHANT_10,
                            50 to MilestoneType.LEVEL_MERCHANT_50,
                            100 to MilestoneType.LEVEL_MERCHANT_100,
                            150 to MilestoneType.LEVEL_MERCHANT_150,
                        )
                    for ((threshold, mt) in merchantThresholds) {
                        if (merchantLevel >= threshold) {
                            if (milestoneRepo.achieve(request.playerUuid, mt)) {
                                playerRepo.updateBalance(
                                    request.playerUuid,
                                    mt.reward,
                                    "マイルストーン達成: ${mt.displayName}",
                                )
                            }
                        }
                    }

                    val newBalance = playerRepo.getBalance(request.playerUuid)
                    ShopTransactionResponse(true, "売却しました: ${request.itemId} x${request.quantity}", newBalance)
                }

            if (result == null) {
                call.respond(
                    HttpStatusCode.InternalServerError,
                    ShopTransactionResponse(false, "残高の更新に失敗しました"),
                )
            } else {
                call.respond(result)
            }
        }
    }
}
