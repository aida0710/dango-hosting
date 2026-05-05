package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class Rank(
    val maxServers: Int,
    val upgradeCost: Long,
) {
    FREE(1, 0),
    PREMIUM(3, 5000),
    VIP(5, 20000),
    ;

    fun next(): Rank? =
        when (this) {
            FREE -> PREMIUM
            PREMIUM -> VIP
            VIP -> null
        }
}
