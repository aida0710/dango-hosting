package com.dango.paper

import com.dango.common.api.*
import com.dango.common.client.BaseManagerClient
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import java.util.logging.Logger

class ManagerClient(
    baseUrl: String,
    apiKey: String,
    private val logger: Logger? = null,
) : BaseManagerClient(baseUrl, apiKey) {
    override fun logWarning(message: String) {
        logger?.warning(message)
    }

    // --- Paper固有: バッチ統計 ---

    suspend fun sendBatchStats(request: BatchStatsRequest): BatchStatsResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            if (response.status == HttpStatusCode.OK) {
                response.body<BatchStatsResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("バッチ統計の送信に失敗: ${e.message}")
            null
        }

    // --- Paper固有: ショップ ---

    suspend fun getShopItems(): ShopItemListResponse? =
        try {
            val response = client.get("$baseUrl/internal/shop/items")
            if (response.status == HttpStatusCode.OK) {
                response.body<ShopItemListResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("ショップアイテムの取得に失敗: ${e.message}")
            null
        }

    suspend fun buyItem(request: ShopTransactionRequest): ShopTransactionResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/shop/buy") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            if (response.status == HttpStatusCode.OK) {
                response.body<ShopTransactionResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("アイテム ${request.itemId} の購入に失敗: ${e.message}")
            null
        }

    suspend fun sellItem(request: ShopTransactionRequest): ShopTransactionResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/shop/sell") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            if (response.status == HttpStatusCode.OK) {
                response.body<ShopTransactionResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("アイテム ${request.itemId} の売却に失敗: ${e.message}")
            null
        }

    // --- Paper固有: ボーナスコード ---

    suspend fun redeemCode(
        playerUuid: String,
        code: String,
    ): RedeemCodeResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/codes/redeem") {
                    contentType(ContentType.Application.Json)
                    setBody(RedeemCodeRequest(playerUuid = playerUuid, code = code))
                }
            if (response.status == HttpStatusCode.OK) {
                response.body<RedeemCodeResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("ボーナスコードの引き換えに失敗: ${e.message}")
            null
        }

    // --- Paper固有: ヘルスチェック ---

    suspend fun isServerHealthy(name: String): Boolean =
        try {
            val response = client.get("$baseUrl/internal/servers/$name/health")
            if (response.status.isSuccess()) {
                response.body<Map<String, Boolean>>()["healthy"] == true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

    // --- Paper固有: サーバー設定 ---

    suspend fun getServerConfig(serverName: String): ServerConfigResponse? =
        try {
            val response = client.get("$baseUrl/internal/servers/$serverName/config")
            if (response.status == HttpStatusCode.OK) {
                response.body<ServerConfigResponse>()
            } else {
                null
            }
        } catch (e: Exception) {
            logWarning("サーバー設定の取得に失敗 ($serverName): ${e.message}")
            null
        }

    suspend fun updateWorldBorder(
        serverName: String,
        radius: Int,
    ): Boolean =
        try {
            val response =
                client.put("$baseUrl/internal/servers/$serverName/world-border") {
                    contentType(ContentType.Application.Json)
                    setBody(WorldBorderUpdateRequest(radius))
                }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            logWarning("ワールドボーダーの更新に失敗 ($serverName): ${e.message}")
            false
        }
}
