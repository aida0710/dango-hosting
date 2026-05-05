package com.dango.common.models

import kotlinx.serialization.Serializable

@Serializable
enum class LevelType(
    val displayName: String,
) {
    MINER("採掘師"),
    CITIZEN("市民"),
    MERCHANT("商人"),
    BUILDER("建築家"),
    SLAYER("討伐者"),
}
