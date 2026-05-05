package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class SetTitleRequest(
    val title: String,
)

@Serializable
data class TitleResponse(
    val success: Boolean,
    val message: String,
    val title: String? = null,
    val newBalance: Long? = null,
)
