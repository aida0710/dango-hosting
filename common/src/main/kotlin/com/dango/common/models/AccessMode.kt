package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class AccessMode {
    PRIVATE,
    PUBLIC,
    PASSWORD,
}
