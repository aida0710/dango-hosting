package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class NetworkBanRequest(
    val playerUuid: String? = null,
    val playerName: String? = null,
    val bannedBy: String,
    val reason: String,
    val durationSeconds: Long? = null,
)

@Serializable
data class NetworkBanResponse(
    val id: Long,
    val playerUuid: String,
    val playerName: String,
    val bannedBy: String,
    val bannedByName: String? = null,
    val reason: String,
    val expiresAt: String? = null,
    val createdAt: String,
    val active: Boolean,
)

@Serializable
data class NetworkBanListResponse(
    val bans: List<NetworkBanResponse>,
)

@Serializable
data class NetworkBanCheckResponse(
    val banned: Boolean,
    val reason: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class ServerBanRequest(
    val playerUuid: String,
    val bannedBy: String,
    val reason: String,
)

@Serializable
data class ServerBanResponse(
    val id: Long,
    val serverName: String,
    val playerUuid: String,
    val playerName: String,
    val bannedBy: String,
    val reason: String,
    val createdAt: String,
    val active: Boolean,
)

@Serializable
data class ServerBanListResponse(
    val bans: List<ServerBanResponse>,
)
