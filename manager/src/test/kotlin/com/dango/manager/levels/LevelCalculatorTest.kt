package com.dango.manager.levels

import com.dango.common.models.LevelType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LevelCalculatorTest {
    @Test
    fun `level 1 at 0 value`() {
        assertEquals(1, LevelCalculator.calculateLevel(LevelType.MINER, 0))
    }

    @Test
    fun `miner level 1 at 7 blocks`() {
        assertEquals(1, LevelCalculator.calculateLevel(LevelType.MINER, 7))
    }

    @Test
    fun `miner level 1 at 8 blocks`() {
        assertEquals(1, LevelCalculator.calculateLevel(LevelType.MINER, 8))
    }

    @Test
    fun `miner level 2 at 32 blocks`() {
        assertEquals(2, LevelCalculator.calculateLevel(LevelType.MINER, 32))
    }

    @Test
    fun `miner level 10 at 800 blocks`() {
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.MINER, 800))
    }

    @Test
    fun `miner level 80 at 51200 blocks`() {
        assertEquals(80, LevelCalculator.calculateLevel(LevelType.MINER, 51200))
    }

    @Test
    fun `miner capped at 150`() {
        assertEquals(150, LevelCalculator.calculateLevel(LevelType.MINER, 999_999))
    }

    @Test
    fun `slayer level 10 at 50 kills`() {
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.SLAYER, 50))
    }

    @Test
    fun `slayer level 80 at 3200 kills`() {
        assertEquals(80, LevelCalculator.calculateLevel(LevelType.SLAYER, 3200))
    }

    @Test
    fun `citizen level 2 at 120 seconds`() {
        assertEquals(2, LevelCalculator.calculateLevel(LevelType.CITIZEN, 120))
    }

    @Test
    fun `citizen level 80 at 192000 seconds`() {
        assertEquals(80, LevelCalculator.calculateLevel(LevelType.CITIZEN, 192000))
    }

    @Test
    fun `builder uses its own scale factor`() {
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.BUILDER, 700))
    }

    @Test
    fun `merchant uses its own scale factor`() {
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.MERCHANT, 10))
    }

    @Test
    fun `each category has different levels for same value`() {
        val value = 800L
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.MINER, value))
        assertEquals(10, LevelCalculator.calculateLevel(LevelType.BUILDER, value))
        assertEquals(40, LevelCalculator.calculateLevel(LevelType.SLAYER, value))
        assertEquals(5, LevelCalculator.calculateLevel(LevelType.CITIZEN, value))
        assertEquals(89, LevelCalculator.calculateLevel(LevelType.MERCHANT, value))
    }

    @Test
    fun `next threshold returns null at max level`() {
        assertNull(LevelCalculator.getNextThreshold(LevelType.MINER, 150))
    }

    @Test
    fun `next threshold at level 1 for miner`() {
        assertEquals(32L, LevelCalculator.getNextThreshold(LevelType.MINER, 1))
    }

    @Test
    fun `next threshold at level 10 for miner`() {
        assertEquals(968L, LevelCalculator.getNextThreshold(LevelType.MINER, 10))
    }

    @Test
    fun `level up reward scales with level`() {
        assertEquals(200L, LevelConfig.levelUpReward(2))
        assertEquals(500L, LevelConfig.levelUpReward(5))
        assertEquals(1000L, LevelConfig.levelUpReward(10))
    }
}
