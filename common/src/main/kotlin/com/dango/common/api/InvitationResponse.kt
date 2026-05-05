package com.dango.common.api

import com.dango.common.models.InvitationStatus
import com.dango.common.models.ServerRole
import kotlinx.serialization.Serializable

@Serializable
data class InvitationResponse(
    val id: Int,
    val serverName: String,
    val inviterUuid: String,
    val inviterName: String,
    val inviteeUuid: String,
    val role: ServerRole,
    val status: InvitationStatus,
)

@Serializable
data class InvitationListResponse(
    val invitations: List<InvitationResponse>,
)

@Serializable
data class CreateInvitationRequest(
    val inviteeUuid: String,
    val role: ServerRole = ServerRole.MEMBER,
)
