package com.dango.manager.database

import com.dango.common.api.NetworkBanResponse
import com.dango.common.api.ServerBanResponse
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

class BanRepository {
    private fun ResultRow.toNetworkBanResponse(bannedByAlias: Alias<Players>): NetworkBanResponse {
        val bannedByUuid = this[NetworkBans.bannedBy]
        val bannedByName = if (bannedByUuid == "CONSOLE") "CONSOLE" else this.getOrNull(bannedByAlias[Players.name])
        return NetworkBanResponse(
            id = this[NetworkBans.id],
            playerUuid = this[NetworkBans.playerUuid],
            playerName = this[Players.name],
            bannedBy = bannedByUuid,
            bannedByName = bannedByName,
            reason = this[NetworkBans.reason],
            expiresAt = this[NetworkBans.expiresAt]?.toString(),
            createdAt = this[NetworkBans.createdAt].toString(),
            active = this[NetworkBans.active],
        )
    }

    fun banPlayer(
        playerUuid: String,
        bannedBy: String,
        reason: String,
        durationSeconds: Long? = null,
    ): Long {
        val now = Clock.System.now()
        val expiresAt = durationSeconds?.let { now + it.seconds }

        // 既存のアクティブBANを無効化
        NetworkBans.update({
            (NetworkBans.playerUuid eq playerUuid) and (NetworkBans.active eq true)
        }) {
            it[active] = false
        }

        return NetworkBans.insert {
            it[NetworkBans.playerUuid] = playerUuid
            it[NetworkBans.bannedBy] = bannedBy
            it[NetworkBans.reason] = reason
            it[NetworkBans.expiresAt] = expiresAt
            it[NetworkBans.createdAt] = now
            it[NetworkBans.active] = true
        }[NetworkBans.id]
    }

    fun unbanPlayer(playerUuid: String) {
        NetworkBans.update({
            (NetworkBans.playerUuid eq playerUuid) and (NetworkBans.active eq true)
        }) {
            it[active] = false
        }
    }

    fun getActiveBan(playerUuid: String) =
        NetworkBans
            .selectAll()
            .where {
                val now = Clock.System.now()
                (NetworkBans.playerUuid eq playerUuid) and
                    (NetworkBans.active eq true) and
                    (NetworkBans.expiresAt.isNull() or (NetworkBans.expiresAt greaterEq now))
            }.firstOrNull()

    fun getBanById(id: Long): NetworkBanResponse? {
        val bannedByPlayers = Players.alias("banned_by_players")
        return NetworkBans
            .join(Players, JoinType.INNER, onColumn = NetworkBans.playerUuid, otherColumn = Players.uuid)
            .join(
                bannedByPlayers,
                JoinType.LEFT,
                onColumn = NetworkBans.bannedBy,
                otherColumn = bannedByPlayers[Players.uuid],
            ).selectAll()
            .where { NetworkBans.id eq id }
            .firstOrNull()
            ?.toNetworkBanResponse(bannedByPlayers)
    }

    fun listNetworkBans(activeOnly: Boolean = true): List<NetworkBanResponse> {
        val now = Clock.System.now()
        val bannedByPlayers = Players.alias("banned_by_players")
        val query =
            NetworkBans
                .join(Players, JoinType.INNER, onColumn = NetworkBans.playerUuid, otherColumn = Players.uuid)
                .join(
                    bannedByPlayers,
                    JoinType.LEFT,
                    onColumn = NetworkBans.bannedBy,
                    otherColumn = bannedByPlayers[Players.uuid],
                ).selectAll()

        if (activeOnly) {
            query.where {
                (NetworkBans.active eq true) and
                    (NetworkBans.expiresAt.isNull() or (NetworkBans.expiresAt greaterEq now))
            }
        }

        return query.map { it.toNetworkBanResponse(bannedByPlayers) }
    }

    fun banFromServer(
        serverName: String,
        playerUuid: String,
        bannedBy: String,
        reason: String,
    ) {
        // 既存のアクティブBANを無効化
        ServerBans.update({
            (ServerBans.serverName eq serverName) and
                (ServerBans.playerUuid eq playerUuid) and
                (ServerBans.active eq true)
        }) {
            it[active] = false
        }

        ServerBans.insert {
            it[ServerBans.serverName] = serverName
            it[ServerBans.playerUuid] = playerUuid
            it[ServerBans.bannedBy] = bannedBy
            it[ServerBans.reason] = reason
            it[ServerBans.createdAt] = Clock.System.now()
            it[ServerBans.active] = true
        }
    }

    fun unbanFromServer(
        serverName: String,
        playerUuid: String,
    ) {
        ServerBans.update({
            (ServerBans.serverName eq serverName) and
                (ServerBans.playerUuid eq playerUuid) and
                (ServerBans.active eq true)
        }) {
            it[active] = false
        }
    }

    fun isServerBanned(
        serverName: String,
        playerUuid: String,
    ): Boolean =
        ServerBans
            .selectAll()
            .where {
                (ServerBans.serverName eq serverName) and
                    (ServerBans.playerUuid eq playerUuid) and
                    (ServerBans.active eq true)
            }.count() > 0

    fun listServerBans(
        serverName: String,
        activeOnly: Boolean = true,
    ): List<ServerBanResponse> {
        val query =
            ServerBans
                .join(Players, JoinType.INNER, onColumn = ServerBans.playerUuid, otherColumn = Players.uuid)
                .selectAll()
                .where { ServerBans.serverName eq serverName }

        if (activeOnly) {
            query.andWhere { ServerBans.active eq true }
        }

        return query.map { row ->
            ServerBanResponse(
                id = row[ServerBans.id],
                serverName = row[ServerBans.serverName],
                playerUuid = row[ServerBans.playerUuid],
                playerName = row[Players.name],
                bannedBy = row[ServerBans.bannedBy],
                reason = row[ServerBans.reason],
                createdAt = row[ServerBans.createdAt].toString(),
                active = row[ServerBans.active],
            )
        }
    }
}
