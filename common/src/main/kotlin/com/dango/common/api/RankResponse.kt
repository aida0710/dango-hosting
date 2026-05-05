package com.dango.common.api

import com.dango.common.models.Rank
import kotlinx.serialization.Serializable

@Serializable
data class RankResponse(
    val playerUuid: String,
    val rank: Rank,
    val maxServers: Int,
    val currentServers: Int,
)

@Serializable
data class RankUpdateRequest(
    val rank: Rank? = null,
    val purchaseUpgrade: Boolean = false,
)
