package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class MyPageResponse(
    val player: PlayerResponse,
    val levels: List<LevelInfo>,
    val stats: PlayerStatsResponse,
    val milestones: PlayerMilestonesResponse? = null,
)
