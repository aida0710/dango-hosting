package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class BatchStatsEntry(
    val playerUuid: String,
    val blocks: Map<String, Int> = emptyMap(),
    val mobKills: Map<String, Int> = emptyMap(),
    val blockPlaces: Map<String, Int> = emptyMap(),
)

@Serializable
data class BatchStatsRequest(
    val serverName: String,
    val entries: List<BatchStatsEntry>,
)

@Serializable
data class RewardEntry(
    val playerUuid: String,
    val amount: Long,
    val details: String,
)

@Serializable
data class BatchStatsResponse(
    val rewards: List<RewardEntry>,
)

@Serializable
data class PlaytimeUpdateRequest(
    val playerUuid: String,
    val serverName: String,
    val seconds: Long,
)

@Serializable
data class PlayerStatsResponse(
    val playerUuid: String,
    val blocks: Map<String, Long> = emptyMap(),
    val mobKills: Map<String, Long> = emptyMap(),
    val blockPlaces: Map<String, Long> = emptyMap(),
    val playtimeSeconds: Long = 0,
    val playtimeByServer: Map<String, Long> = emptyMap(),
)
