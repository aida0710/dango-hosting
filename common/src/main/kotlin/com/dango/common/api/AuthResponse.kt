package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
data class GenerateCodeRequest(
    val playerUuid: String,
    val playerName: String,
)

@Serializable
data class GenerateCodeResponse(
    val code: String,
)

@Serializable
data class VerifyCodeRequest(
    val code: String,
)

@Serializable
data class VerifyCodeResponse(
    val token: String,
    val playerUuid: String,
    val playerName: String,
)

@Serializable
data class MeResponse(
    val playerUuid: String,
    val playerName: String,
)
