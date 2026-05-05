package com.dango.common.client

import com.dango.common.api.*
import com.dango.common.models.GameMode
import com.dango.common.models.ServerRole
import com.dango.common.models.ServerTemplate
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

data class CreateResult(
    val server: ServerResponse? = null,
    val errorMessage: String? = null,
)

sealed class RankUpResult {
    data class Success(
        val response: RankResponse,
    ) : RankUpResult()

    object MaxRank : RankUpResult()

    object InsufficientBalance : RankUpResult()

    object Error : RankUpResult()
}

abstract class BaseManagerClient(
    protected val baseUrl: String,
    private val apiKey: String,
) {
    protected abstract fun logWarning(message: String)

    protected val client =
        HttpClient(CIO) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                    },
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 10_000
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 10_000
            }
            defaultRequest {
                header("Authorization", "Bearer $apiKey")
            }
        }

    // --- Server APIs ---

    suspend fun listServers(): ServerListResponse? =
        try {
            val response = client.get("$baseUrl/internal/servers")
            if (response.status.isSuccess()) response.body<ServerListResponse>() else null
        } catch (e: Exception) {
            logWarning("サーバー一覧の取得に失敗: ${e.message}")
            null
        }

    suspend fun getServer(name: String): ServerResponse? =
        try {
            val response = client.get("$baseUrl/internal/servers/$name")
            if (response.status.isSuccess()) response.body<ServerResponse>() else null
        } catch (e: Exception) {
            logWarning("サーバー $name の取得に失敗: ${e.message}")
            null
        }

    suspend fun createServer(
        name: String,
        ownerUuid: String,
        template: ServerTemplate,
        gamemode: GameMode,
    ): CreateResult =
        try {
            val response =
                client.post("$baseUrl/internal/servers") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        CreateServerRequest(
                            name = name,
                            ownerUuid = ownerUuid,
                            template = template,
                            gamemode = gamemode,
                        ),
                    )
                }
            if (response.status.isSuccess()) {
                CreateResult(server = response.body<ServerResponse>())
            } else {
                val error =
                    try {
                        response.body<ErrorResponse>()
                    } catch (_: Exception) {
                        null
                    }
                CreateResult(errorMessage = error?.message ?: "サーバーの作成に失敗しました")
            }
        } catch (e: Exception) {
            logWarning("サーバー $name の作成に失敗: ${e.message}")
            CreateResult(errorMessage = "サーバーの作成に失敗しました")
        }

    suspend fun stopServer(
        name: String,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/servers/$name/stop") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("サーバー $name の停止に失敗: ${e.message}")
            false
        }

    suspend fun startServer(
        name: String,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/servers/$name/start") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("サーバー $name の起動に失敗: ${e.message}")
            false
        }

    suspend fun deleteServer(
        name: String,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.delete("$baseUrl/internal/servers/$name") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("サーバー $name の削除に失敗: ${e.message}")
            false
        }

    // --- Player APIs ---

    suspend fun getPlayer(uuid: String): PlayerResponse? =
        try {
            val response = client.get("$baseUrl/internal/players/$uuid")
            if (response.status.isSuccess()) response.body<PlayerResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid の取得に失敗: ${e.message}")
            null
        }

    suspend fun getPlayerByName(name: String): PlayerResponse? =
        try {
            val response = client.get("$baseUrl/internal/players/by-name/$name")
            if (response.status.isSuccess()) response.body<PlayerResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー名 $name の取得に失敗: ${e.message}")
            null
        }

    // --- Rank APIs ---

    suspend fun getRank(uuid: String): RankResponse? =
        try {
            val response = client.get("$baseUrl/internal/players/$uuid/rank")
            if (response.status.isSuccess()) response.body<RankResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid のランク取得に失敗: ${e.message}")
            null
        }

    suspend fun purchaseRankUp(uuid: String): RankUpResult =
        try {
            val response =
                client.post("$baseUrl/internal/players/$uuid/rank") {
                    contentType(ContentType.Application.Json)
                    setBody(RankUpdateRequest(purchaseUpgrade = true))
                }
            when {
                response.status.isSuccess() -> RankUpResult.Success(response.body<RankResponse>())
                response.status == HttpStatusCode.Conflict -> RankUpResult.MaxRank
                else -> RankUpResult.InsufficientBalance
            }
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid のランクアップ購入に失敗: ${e.message}")
            RankUpResult.Error
        }

    // --- Member APIs ---

    suspend fun getMembers(serverName: String): MemberListResponse? =
        try {
            val response = client.get("$baseUrl/internal/servers/$serverName/members")
            if (response.status.isSuccess()) response.body<MemberListResponse>() else null
        } catch (e: Exception) {
            logWarning("サーバー $serverName のメンバー取得に失敗: ${e.message}")
            null
        }

    suspend fun removeMember(
        serverName: String,
        uuid: String,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.delete("$baseUrl/internal/servers/$serverName/members/$uuid") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("メンバー $uuid をサーバー $serverName から削除失敗: ${e.message}")
            false
        }

    suspend fun updateMemberRole(
        serverName: String,
        uuid: String,
        role: ServerRole,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.put("$baseUrl/internal/servers/$serverName/members/$uuid") {
                    header("X-Player-UUID", callerUuid)
                    contentType(ContentType.Application.Json)
                    setBody(UpdateMemberRequest(role = role))
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("メンバー $uuid の役割変更に失敗 ($serverName): ${e.message}")
            false
        }

    // --- Invitation APIs ---

    suspend fun createInvitation(
        serverName: String,
        inviterUuid: String,
        inviteeUuid: String,
        role: ServerRole,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/servers/$serverName/invitations") {
                    url { parameters.append("inviter_uuid", inviterUuid) }
                    header("X-Player-UUID", inviterUuid)
                    contentType(ContentType.Application.Json)
                    setBody(CreateInvitationRequest(inviteeUuid = inviteeUuid, role = role))
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("招待作成に失敗 ($inviteeUuid → $serverName): ${e.message}")
            false
        }

    suspend fun getInvitations(uuid: String): InvitationListResponse? =
        try {
            val response = client.get("$baseUrl/internal/players/$uuid/invitations")
            if (response.status.isSuccess()) response.body<InvitationListResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid の招待取得に失敗: ${e.message}")
            null
        }

    suspend fun acceptInvitation(
        id: Int,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/invitations/$id/accept") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("招待 $id の承諾に失敗: ${e.message}")
            false
        }

    suspend fun declineInvitation(
        id: Int,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/invitations/$id/decline") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("招待 $id の辞退に失敗: ${e.message}")
            false
        }

    // --- Access Check ---

    suspend fun checkAccess(
        serverName: String,
        playerUuid: String,
        password: String? = null,
    ): AccessCheckResponse? =
        try {
            val response =
                client.get("$baseUrl/internal/servers/$serverName/access") {
                    url {
                        parameters.append("player_uuid", playerUuid)
                        if (password != null) parameters.append("password", password)
                    }
                }
            if (response.status.isSuccess()) response.body<AccessCheckResponse>() else null
        } catch (e: Exception) {
            logWarning("アクセスチェックに失敗 ($playerUuid / $serverName): ${e.message}")
            null
        }

    // --- Settings ---

    suspend fun updateSettings(
        serverName: String,
        settings: ServerSettingsRequest,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.put("$baseUrl/internal/servers/$serverName/settings") {
                    header("X-Player-UUID", callerUuid)
                    contentType(ContentType.Application.Json)
                    setBody(settings)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("サーバー $serverName の設定更新に失敗: ${e.message}")
            false
        }

    // --- Playtime ---

    suspend fun updatePlaytime(
        playerUuid: String,
        serverName: String,
        seconds: Long,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/stats/playtime") {
                    contentType(ContentType.Application.Json)
                    setBody(PlaytimeUpdateRequest(playerUuid, serverName, seconds))
                }
            response.status == HttpStatusCode.OK
        } catch (e: Exception) {
            logWarning("プレイ時間の更新に失敗 ($playerUuid / $serverName): ${e.message}")
            false
        }

    // --- Title ---

    suspend fun setTitle(
        uuid: String,
        title: String,
    ): TitleResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/players/$uuid/title") {
                    contentType(ContentType.Application.Json)
                    setBody(SetTitleRequest(title))
                }
            if (response.status.isSuccess()) response.body<TitleResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid の称号設定に失敗: ${e.message}")
            null
        }

    suspend fun removeTitle(uuid: String): Boolean =
        try {
            val response = client.delete("$baseUrl/internal/players/$uuid/title")
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid の称号削除に失敗: ${e.message}")
            false
        }

    // --- Auth ---

    suspend fun generateWebCode(
        playerUuid: String,
        playerName: String,
    ): GenerateCodeResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/auth/generate-code") {
                    contentType(ContentType.Application.Json)
                    setBody(GenerateCodeRequest(playerUuid = playerUuid, playerName = playerName))
                }
            if (response.status.isSuccess()) response.body<GenerateCodeResponse>() else null
        } catch (e: Exception) {
            logWarning("Webコード生成に失敗 ($playerUuid): ${e.message}")
            null
        }

    // --- BAN APIs ---

    suspend fun banFromServer(
        serverName: String,
        uuid: String,
        bannedBy: String,
        reason: String,
    ): Boolean =
        try {
            val response =
                client.post("$baseUrl/internal/bans/servers/$serverName") {
                    header("X-Player-UUID", bannedBy)
                    contentType(ContentType.Application.Json)
                    setBody(ServerBanRequest(playerUuid = uuid, bannedBy = bannedBy, reason = reason))
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid のサーバー $serverName BANに失敗: ${e.message}")
            false
        }

    suspend fun unbanFromServer(
        serverName: String,
        uuid: String,
        callerUuid: String,
    ): Boolean =
        try {
            val response =
                client.delete("$baseUrl/internal/bans/servers/$serverName/$uuid") {
                    header("X-Player-UUID", callerUuid)
                }
            response.status.isSuccess()
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid のサーバー $serverName BAN解除に失敗: ${e.message}")
            false
        }

    suspend fun listServerBans(serverName: String): ServerBanListResponse? =
        try {
            val response = client.get("$baseUrl/internal/bans/servers/$serverName")
            if (response.status.isSuccess()) response.body<ServerBanListResponse>() else null
        } catch (e: Exception) {
            logWarning("サーバー $serverName のBANリスト取得に失敗: ${e.message}")
            null
        }

    // --- Transfer ---

    suspend fun transfer(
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
            logWarning("送金に失敗 ($fromUuid → $toUuid): ${e.message}")
            null
        }

    // --- Transaction History ---

    suspend fun getTransactionHistory(
        uuid: String,
        limit: Int = 20,
    ): TransactionHistoryResponse? =
        try {
            val response =
                client.get("$baseUrl/internal/players/$uuid/transactions") {
                    url { parameters.append("limit", limit.toString()) }
                }
            if (response.status.isSuccess()) response.body<TransactionHistoryResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー $uuid の取引履歴取得に失敗: ${e.message}")
            null
        }

    // --- Milestone APIs ---

    suspend fun achieveMilestone(
        playerUuid: String,
        milestone: MilestoneType,
    ): AchieveMilestoneResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/milestones/achieve") {
                    contentType(ContentType.Application.Json)
                    setBody(AchieveMilestoneRequest(playerUuid = playerUuid, milestone = milestone))
                }
            if (response.status.isSuccess()) response.body<AchieveMilestoneResponse>() else null
        } catch (e: Exception) {
            logWarning("マイルストーン達成の記録に失敗 ($playerUuid / $milestone): ${e.message}")
            null
        }

    suspend fun getPlayerMilestones(playerUuid: String): PlayerMilestonesResponse? =
        try {
            val response = client.get("$baseUrl/internal/milestones/player/$playerUuid")
            if (response.status.isSuccess()) response.body<PlayerMilestonesResponse>() else null
        } catch (e: Exception) {
            logWarning("マイルストーン一覧の取得に失敗 ($playerUuid): ${e.message}")
            null
        }

    // --- Like APIs ---

    suspend fun isLiked(
        playerUuid: String,
        serverName: String,
    ): Boolean =
        try {
            val response = client.get("$baseUrl/internal/servers/$serverName/like?player_uuid=$playerUuid")
            if (response.status.isSuccess()) response.body<LikeStatusResponse>().liked else false
        } catch (e: Exception) {
            logWarning("いいね状態の取得に失敗 ($playerUuid / $serverName): ${e.message}")
            false
        }

    suspend fun toggleLike(
        playerUuid: String,
        serverName: String,
    ): ToggleLikeResponse? =
        try {
            val response =
                client.post("$baseUrl/internal/servers/$serverName/like") {
                    contentType(ContentType.Application.Json)
                    setBody(ToggleLikeRequest(playerUuid = playerUuid))
                }
            if (response.status.isSuccess()) response.body<ToggleLikeResponse>() else null
        } catch (e: Exception) {
            logWarning("いいねのトグルに失敗 ($playerUuid / $serverName): ${e.message}")
            null
        }

    // --- Player Settings ---

    suspend fun getPlayerSettings(playerUuid: String): PlayerSettingsResponse? =
        try {
            val response = client.get("$baseUrl/internal/players/$playerUuid/settings")
            if (response.status.isSuccess()) response.body<PlayerSettingsResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー設定の取得に失敗 ($playerUuid): ${e.message}")
            null
        }

    suspend fun updatePlayerSettings(
        playerUuid: String,
        request: PlayerSettingsUpdateRequest,
    ): PlayerSettingsResponse? =
        try {
            val response =
                client.put("$baseUrl/internal/players/$playerUuid/settings") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            if (response.status.isSuccess()) response.body<PlayerSettingsResponse>() else null
        } catch (e: Exception) {
            logWarning("プレイヤー設定の更新に失敗 ($playerUuid): ${e.message}")
            null
        }

    // --- Lifecycle ---

    fun close() {
        client.close()
    }
}
