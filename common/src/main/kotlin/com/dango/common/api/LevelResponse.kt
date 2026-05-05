package com.dango.common.api

import com.dango.common.models.LevelType
import kotlinx.serialization.Serializable

@Serializable
data class LevelInfo(
    val type: LevelType,
    val level: Int,
    val currentValue: Long,
    val nextLevelValue: Long?,
    val displayName: String,
)

@Serializable
data class PlayerLevelsResponse(
    val playerUuid: String,
    val levels: List<LevelInfo>,
)

@Serializable
data class LeaderboardEntry(
    val playerUuid: String,
    val playerName: String,
    val level: Int,
    val value: Long,
)

@Serializable
data class LeaderboardResponse(
    val category: String,
    val entries: List<LeaderboardEntry>,
)
