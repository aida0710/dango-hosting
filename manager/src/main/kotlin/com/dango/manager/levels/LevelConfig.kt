package com.dango.manager.levels

import com.dango.common.models.LevelType
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

object LevelConfig {
    data class CategoryConfig(
        val scaleFactor: Double,
        val growthRate: Double,
    )

    val categoryConfigs: Map<LevelType, CategoryConfig> =
        mapOf(
            LevelType.MINER to CategoryConfig(8.0, 2.0),
            LevelType.BUILDER to CategoryConfig(7.0, 2.0),
            LevelType.SLAYER to CategoryConfig(0.5, 2.0),
            LevelType.CITIZEN to CategoryConfig(30.0, 2.0),
            LevelType.MERCHANT to CategoryConfig(0.1, 2.0),
        )

    const val MAX_LEVEL = 150

    fun requiredTotal(
        level: Int,
        type: LevelType,
    ): Long {
        val config = categoryConfigs[type] ?: return Long.MAX_VALUE
        return max(1L, ceil(config.scaleFactor * level.toDouble().pow(config.growthRate)).toLong())
    }

    fun levelUpReward(level: Int): Long = level * 100L
}
