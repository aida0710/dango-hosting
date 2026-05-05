package com.dango.manager.database

import com.dango.common.models.InvitationStatus
import com.dango.common.models.ServerRole
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.time.Clock

class InvitationRepository {
    fun create(
        serverName: String,
        inviterUuid: String,
        inviteeUuid: String,
        role: ServerRole,
    ): Int =
        ServerInvitations.insert {
            it[ServerInvitations.serverName] = serverName
            it[ServerInvitations.inviterUuid] = inviterUuid
            it[ServerInvitations.inviteeUuid] = inviteeUuid
            it[ServerInvitations.role] = role.name
            it[ServerInvitations.status] = InvitationStatus.PENDING.name
            it[ServerInvitations.createdAt] = Clock.System.now()
        }[ServerInvitations.id]

    fun findById(id: Int) = ServerInvitations.selectAll().where { ServerInvitations.id eq id }.singleOrNull()

    fun findPendingForPlayer(inviteeUuid: String) =
        ServerInvitations
            .innerJoin(Players, { ServerInvitations.inviterUuid }, { Players.uuid })
            .selectAll()
            .where {
                (ServerInvitations.inviteeUuid eq inviteeUuid) and
                    (ServerInvitations.status eq InvitationStatus.PENDING.name)
            }.toList()

    fun updateStatus(
        id: Int,
        status: InvitationStatus,
    ) {
        ServerInvitations.update({ ServerInvitations.id eq id }) {
            it[ServerInvitations.status] = status.name
        }
    }

    fun hasPendingInvitation(
        serverName: String,
        inviteeUuid: String,
    ): Boolean =
        ServerInvitations
            .selectAll()
            .where {
                (ServerInvitations.serverName eq serverName) and
                    (ServerInvitations.inviteeUuid eq inviteeUuid) and
                    (ServerInvitations.status eq InvitationStatus.PENDING.name)
            }.count() > 0
}
