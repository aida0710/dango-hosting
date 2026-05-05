package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class ShopItemResponse(
    val id: Int,
    val itemId: String,
    val buyPrice: Long? = null,
    val sellPrice: Long? = null,
    val category: String,
)

@Serializable
data class ShopItemListResponse(
    val items: List<ShopItemResponse>,
)

@Serializable
data class ShopTransactionRequest(
    val playerUuid: String,
    val itemId: String,
    val quantity: Int = 1,
    val serverName: String? = null,
)

@Serializable
data class ShopTransactionResponse(
    val success: Boolean,
    val message: String,
    val newBalance: Long = 0,
)
