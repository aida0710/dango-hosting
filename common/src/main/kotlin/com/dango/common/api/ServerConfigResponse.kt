package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class ServerConfigResponse(
    val serverName: String,
    val worldBorderRadius: Int = 8000,
)

@Serializable
data class WorldBorderUpdateRequest(
    val radius: Int,
)
