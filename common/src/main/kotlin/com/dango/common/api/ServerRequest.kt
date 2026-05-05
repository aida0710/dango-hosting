package com.dango.common.api

import com.dango.common.models.AccessMode
import com.dango.common.models.Difficulty
import com.dango.common.models.GameMode
import com.dango.common.models.ServerRole
import com.dango.common.models.ServerTemplate
import kotlinx.serialization.Serializable

@Serializable
data class CreateServerRequest(
    val name: String,
    val ownerUuid: String,
    val template: ServerTemplate,
    val gamemode: GameMode,
    val maxPlayers: Int = 10,
)

@Serializable
data class ServerSettingsRequest(
    val accessMode: AccessMode? = null,
    val guestGamemode: GameMode? = null,
    val password: String? = null,
    val allowGuestStart: Boolean? = null,
    val difficulty: Difficulty? = null,
)

@Serializable
data class AccessCheckResponse(
    val allowed: Boolean,
    val role: ServerRole? = null,
    val gamemode: GameMode? = null,
    val reason: String? = null,
)
