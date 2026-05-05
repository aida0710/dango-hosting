package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class PublicPlayerResponse(
    val uuid: String,
    val name: String,
    val title: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class PublicProfileResponse(
    val player: PublicPlayerResponse,
    val levels: List<LevelInfo>,
    val stats: PlayerStatsResponse,
    val milestones: PlayerMilestonesResponse? = null,
)
