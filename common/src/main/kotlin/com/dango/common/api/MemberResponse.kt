package com.dango.common.api

import com.dango.common.models.GameMode
import com.dango.common.models.ServerRole
import kotlinx.serialization.Serializable

@Serializable
data class MemberResponse(
    val serverName: String,
    val playerUuid: String,
    val playerName: String,
    val role: ServerRole,
    val gamemodeOverride: GameMode? = null,
)

@Serializable
data class MemberListResponse(
    val members: List<MemberResponse>,
)

@Serializable
data class AddMemberRequest(
    val playerUuid: String,
    val role: ServerRole,
)

@Serializable
data class UpdateMemberRequest(
    val role: ServerRole,
)
