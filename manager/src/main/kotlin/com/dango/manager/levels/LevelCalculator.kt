package com.dango.manager.levels

import com.dango.common.models.LevelType
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object LevelCalculator {
    fun calculateLevel(
        type: LevelType,
        value: Long,
    ): Int {
        val config = LevelConfig.categoryConfigs[type] ?: return 1
        if (value <= 0) return 1
        val level = floor((value.toDouble() / config.scaleFactor).pow(1.0 / config.growthRate)).toInt()
        return max(1, min(LevelConfig.MAX_LEVEL, level))
    }

    fun getNextThreshold(
        type: LevelType,
        currentLevel: Int,
    ): Long? {
        if (currentLevel >= LevelConfig.MAX_LEVEL) return null
        return LevelConfig.requiredTotal(currentLevel + 1, type)
    }
}
