package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class PlayerSettingsResponse(
    val showMenuItem: Boolean = true,
)

@Serializable
data class PlayerSettingsUpdateRequest(
    val showMenuItem: Boolean? = null,
)
