package com.dango.manager.database

import com.dango.common.api.ServerSettingsRequest
import com.dango.common.models.GameMode
import com.dango.common.models.ServerStatus
import com.dango.common.models.ServerTemplate
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.*
import org.mindrot.jbcrypt.BCrypt
import kotlin.time.Clock

class ServerRepository {
    companion object {
        private const val PORT_RANGE_START = 25580
        private const val PORT_RANGE_END = 25629
    }

    fun create(
        name: String,
        ownerUuid: String,
        template: ServerTemplate,
        gamemode: GameMode,
        maxPlayers: Int = 10,
    ): Int? {
        val port = allocatePort() ?: return null
        val now = Clock.System.now()

        return Servers.insert {
            it[Servers.name] = name
            it[Servers.ownerUuid] = ownerUuid
            it[Servers.template] = template.name
            it[Servers.gamemode] = gamemode.name
            it[Servers.port] = port
            it[Servers.status] = ServerStatus.CREATING.name
            it[Servers.maxPlayers] = maxPlayers
            it[Servers.createdAt] = now
        }[Servers.id]
    }

    fun findByName(name: String) = Servers.selectAll().where { Servers.name eq name }.singleOrNull()

    fun findByOwner(ownerUuid: String) = Servers.selectAll().where { Servers.ownerUuid eq ownerUuid }.toList()

    fun findRunning() = Servers.selectAll().where { Servers.status eq ServerStatus.RUNNING.name }.toList()

    fun listAll() =
        Servers
            .selectAll()
            .orderBy(Servers.lastActive, org.jetbrains.exposed.v1.core.SortOrder.DESC_NULLS_LAST)
            .toList()

    fun listStaticServers() = StaticServers.selectAll().toList()

    fun updateStatus(
        name: String,
        status: ServerStatus,
        containerId: String? = null,
    ) {
        Servers.update({ Servers.name eq name }) {
            it[Servers.status] = status.name
            if (containerId != null) it[Servers.containerId] = containerId
        }
    }

    fun updateLastActive(name: String) {
        Servers.update({ Servers.name eq name }) {
            it[lastActive] = Clock.System.now()
        }
    }

    fun delete(name: String) {
        // 統計データのクリーンアップ
        BlockStats.deleteWhere { BlockStats.serverName eq name }
        MobKillStats.deleteWhere { MobKillStats.serverName eq name }
        PlaytimeStats.deleteWhere { PlaytimeStats.serverName eq name }
        BlockPlaceStats.deleteWhere { BlockPlaceStats.serverName eq name }
        // 既存の削除処理
        ServerBans.deleteWhere { ServerBans.serverName eq name }
        ServerLikes.deleteWhere { ServerLikes.serverName eq name }
        ServerInvitations.deleteWhere { ServerInvitations.serverName eq name }
        ServerMembers.deleteWhere { ServerMembers.serverName eq name }
        Servers.deleteWhere { Servers.name eq name }
    }

    fun getPort(name: String): Int? =
        Servers
            .selectAll()
            .where { Servers.name eq name }
            .singleOrNull()
            ?.get(Servers.port)

    fun updateSettings(
        name: String,
        settings: ServerSettingsRequest,
    ) {
        Servers.update({ Servers.name eq name }) {
            settings.accessMode?.let { mode -> it[accessMode] = mode.name }
            settings.guestGamemode?.let { gm -> it[guestGamemode] = gm.name }
            settings.password?.let { pw -> it[password] = BCrypt.hashpw(pw, BCrypt.gensalt()) }
            settings.allowGuestStart?.let { v -> it[allowGuestStart] = v }
            settings.difficulty?.let { d -> it[difficulty] = d.name }
        }
    }

    fun updateWorldBorder(
        name: String,
        radius: Int,
    ) {
        Servers.update({ Servers.name eq name }) {
            it[worldBorderRadius] = radius
        }
    }

    fun checkPassword(
        name: String,
        plainPassword: String,
    ): Boolean {
        val hashed =
            Servers
                .selectAll()
                .where { Servers.name eq name }
                .singleOrNull()
                ?.get(Servers.password) ?: return false
        return BCrypt.checkpw(plainPassword, hashed)
    }

    private fun allocatePort(): Int? {
        val usedPorts =
            Servers
                .select(Servers.port)
                .map { it[Servers.port] }
                .toSet()

        return (PORT_RANGE_START..PORT_RANGE_END).firstOrNull { it !in usedPorts }
    }
}
