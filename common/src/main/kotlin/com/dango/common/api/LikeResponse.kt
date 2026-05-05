package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class ToggleLikeRequest(
    val playerUuid: String,
)

@Serializable
data class ToggleLikeResponse(
    val liked: Boolean,
    val likeCount: Long,
)

@Serializable
data class LikeStatusResponse(
    val liked: Boolean,
)
