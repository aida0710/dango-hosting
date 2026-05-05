package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class PlayerResponse(
    val uuid: String,
    val name: String,
    val balance: Long,
    val title: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class BalanceUpdateRequest(
    val amount: Long,
    val reason: String,
    val serverName: String? = null,
)

@Serializable
data class RegisterPlayerRequest(
    val uuid: String,
    val name: String,
)

@Serializable
data class TransferRequest(
    val fromUuid: String,
    val toUuid: String,
    val amount: Long,
    val reason: String,
    val serverName: String? = null,
)

@Serializable
data class TransferResponse(
    val success: Boolean,
    val message: String,
    val fromBalance: Long? = null,
    val toBalance: Long? = null,
)

@Serializable
data class TransactionHistoryEntry(
    val id: Long,
    val amount: Long,
    val balanceAfter: Long,
    val reason: String,
    val serverName: String? = null,
    val timestamp: String,
)

@Serializable
data class TransactionHistoryResponse(
    val transactions: List<TransactionHistoryEntry>,
)

@Serializable
data class WebTransferRequest(
    val toName: String,
    val amount: Long,
)
