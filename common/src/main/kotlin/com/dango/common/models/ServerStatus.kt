package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class ServerStatus {
    CREATING,
    RUNNING,
    STOPPED,
    FAILED,
}
