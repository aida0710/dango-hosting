package com.dango.velocity

import com.dango.common.api.*
import com.dango.common.client.BaseManagerClient
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import org.slf4j.Logger

class ManagerClient(
    baseUrl: String,
    apiKey: String,
    private val logger: Logger,
) : BaseManagerClient(baseUrl, apiKey) {
    override fun logWarning(message: String) {
        logger.warn(message)
    }

    // --- Velocity固有: ヘルスチェック ---

    suspend fun isServerHealthy(name: String): Boolean =
        try {
            val response = client.get("$baseUrl/internal/servers/$name/health")
            if (response.status.isSuccess()) {
                val body = response.body<Map<String, Boolean>>()
                body["healthy"] == true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

    // --- Velocity固有: プレイヤー登録 ---

    suspend fun registerPlayer(
        uuid: String,
        name: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/players/register") {
                    contentType(ContentType.Application.Json)
                    setBody(RegisterPlayerRequest(uuid = uuid, name = name))
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logger.warn("プレイヤー {} の登録に失敗: {}", uuid, e.message)
            false
        }

    // --- Velocity固有: 残高操作 ---

    suspend fun updateBalance(
        uuid: String,
        amount: Long,
        reason: String,
        serverName: String? = null,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/players/$uuid/balance") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        BalanceUpdateRequest(
                            amount = amount,
                            reason = reason,
                            serverName = serverName,
                        ),
                    )
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logger.warn("プレイヤー {} の残高更新に失敗: {}", uuid, e.message)
            false
        }

    suspend fun transferBalance(
        fromUuid: String,
        toUuid: String,
        amount: Long,
        reason: String,
        serverName: String? = null,
    ): TransferResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/players/transfer") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        TransferRequest(
                            fromUuid = fromUuid,
                            toUuid = toUuid,
                            amount = amount,
                            reason = reason,
                            serverName = serverName,
                        ),
                    )
                }
            if (response.status.isSuccess()) response.body<TransferResponse>() else null
        } catch (e: Exception) {
            logger.warn("残高送金に失敗 ({} → {}): {}", fromUuid, toUuid, e.message)
            null
        }

    // --- Velocity固有: ネットワークBAN ---

    suspend fun banPlayer(
        uuid: String,
        bannedBy: String,
        reason: String,
        durationSeconds: Long? = null,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/bans/network") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        NetworkBanRequest(
                            playerUuid = uuid,
                            bannedBy = bannedBy,
                            reason = reason,
                            durationSeconds = durationSeconds,
                        ),
                    )
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logger.warn("プレイヤー {} のBANに失敗: {}", uuid, e.message)
            false
        }

    suspend fun unbanPlayer(uuid: String): Boolean =
        try {
            val response = client.delete("$baseUrl/internal/bans/network/$uuid")
            response.status.isSuccess()
        } catch (e: Exception) {
            logger.warn("プレイヤー {} のBAN解除に失敗: {}", uuid, e.message)
            false
        }

    suspend fun checkNetworkBan(uuid: String): NetworkBanCheckResponse? =
        try {
            val response = client.get("$baseUrl/internal/bans/network/$uuid")
            if (response.status.isSuccess()) response.body<NetworkBanCheckResponse>() else null
        } catch (e: Exception) {
            logger.warn("プレイヤー {} のネットワークBANチェックに失敗: {}", uuid, e.message)
            null
        }
}
