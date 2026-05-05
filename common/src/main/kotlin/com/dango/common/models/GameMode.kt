package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class GameMode {
    SURVIVAL,
    ADVENTURE,
    CREATIVE,
    ;

    fun isEconomyEnabled(): Boolean = this == SURVIVAL || this == ADVENTURE
}
