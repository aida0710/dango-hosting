package com.dango.manager.database

import com.dango.common.models.GameMode
import com.dango.common.models.ServerRole
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class MemberRepository {
    private fun findMemberRow(
        serverName: String,
        playerUuid: String,
    ) = ServerMembers
        .selectAll()
        .where {
            (ServerMembers.serverName eq serverName) and (ServerMembers.playerUuid eq playerUuid)
        }.singleOrNull()

    fun addMember(
        serverName: String,
        playerUuid: String,
        role: ServerRole,
        gamemodeOverride: GameMode? = null,
    ) {
        ServerMembers.insert {
            it[ServerMembers.serverName] = serverName
            it[ServerMembers.playerUuid] = playerUuid
            it[ServerMembers.role] = role.name
            it[ServerMembers.gamemodeOverride] = gamemodeOverride?.name
        }
    }

    fun removeMember(
        serverName: String,
        playerUuid: String,
    ) {
        ServerMembers.deleteWhere {
            (ServerMembers.serverName eq serverName) and (ServerMembers.playerUuid eq playerUuid)
        }
    }

    fun getMember(
        serverName: String,
        playerUuid: String,
    ) = findMemberRow(serverName, playerUuid)

    fun getRole(
        serverName: String,
        playerUuid: String,
    ): ServerRole? = findMemberRow(serverName, playerUuid)?.let { ServerRole.valueOf(it[ServerMembers.role]) }

    fun listMembers(serverName: String) =
        (ServerMembers innerJoin Players)
            .selectAll()
            .where { ServerMembers.serverName eq serverName }
            .toList()

    fun updateRole(
        serverName: String,
        playerUuid: String,
        role: ServerRole,
    ) {
        ServerMembers.update({
            (ServerMembers.serverName eq serverName) and (ServerMembers.playerUuid eq playerUuid)
        }) {
            it[ServerMembers.role] = role.name
        }
    }

    fun isMember(
        serverName: String,
        playerUuid: String,
    ): Boolean = findMemberRow(serverName, playerUuid) != null
}
