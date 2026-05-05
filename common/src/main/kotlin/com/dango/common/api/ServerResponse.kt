package com.dango.common.api

import com.dango.common.models.AccessMode
import com.dango.common.models.Difficulty
import com.dango.common.models.GameMode
import com.dango.common.models.ServerStatus
import com.dango.common.models.ServerTemplate
import kotlinx.serialization.Serializable

@Serializable
data class ServerResponse(
    val id: Int,
    val name: String,
    val ownerUuid: String,
    val template: ServerTemplate,
    val gamemode: GameMode,
    val port: Int,
    val status: ServerStatus,
    val maxPlayers: Int,
    val playerCount: Int = 0,
    val accessMode: AccessMode = AccessMode.PRIVATE,
    val guestGamemode: GameMode = GameMode.ADVENTURE,
    val allowGuestStart: Boolean = true,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val ownerName: String? = null,
    val createdAt: String? = null,
    val lastActive: String? = null,
    val likeCount: Long = 0,
)

@Serializable
data class ServerListResponse(
    val servers: List<ServerResponse>,
    val totalPlayers: Long = 0,
)

@Serializable
data class StaticServerResponse(
    val id: Int,
    val name: String,
    val port: Int,
    val serverType: String,
    val online: Boolean? = null,
    val onlinePlayers: Int? = null,
    val maxPlayers: Int? = null,
)

@Serializable
data class StaticServerListResponse(
    val servers: List<StaticServerResponse>,
)
