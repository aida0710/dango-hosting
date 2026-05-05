package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class Difficulty {
    PEACEFUL,
    EASY,
    NORMAL,
    HARD,
}
