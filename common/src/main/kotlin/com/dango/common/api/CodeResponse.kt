package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class RedeemCodeRequest(
    val playerUuid: String,
    val code: String,
)

@Serializable
data class BonusItemResponse(
    val materialId: String,
    val amount: Int,
    val displayName: String? = null,
)

@Serializable
data class RedeemCodeResponse(
    val success: Boolean,
    val message: String,
    val currency: Long = 0,
    val items: List<BonusItemResponse> = emptyList(),
)
