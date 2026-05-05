package com.dango.manager.database

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock

class StatsRepositoryTest {
    private lateinit var statsRepo: StatsRepository

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_stats;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, BlockStats, MobKillStats, PlaytimeStats, BlockPlaceStats, EconomyTransactions)
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "test-uuid"
                it[name] = "TestPlayer"
                it[balance] = 0
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        statsRepo = StatsRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(EconomyTransactions, BlockPlaceStats, PlaytimeStats, MobKillStats, BlockStats, Players)
        }
    }

    @Test
    fun `addBlockStats inserts new record`() {
        transaction {
            statsRepo.addBlockStats("test-uuid", "server1", mapOf("minecraft:diamond_ore" to 5))
            val stats = statsRepo.getBlockStats("test-uuid")
            assertEquals(5L, stats["minecraft:diamond_ore"])
        }
    }

    @Test
    fun `addBlockStats accumulates on existing record`() {
        transaction {
            statsRepo.addBlockStats("test-uuid", "server1", mapOf("minecraft:diamond_ore" to 3))
            statsRepo.addBlockStats("test-uuid", "server1", mapOf("minecraft:diamond_ore" to 7))
            val stats = statsRepo.getBlockStats("test-uuid")
            assertEquals(10L, stats["minecraft:diamond_ore"])
        }
    }

    @Test
    fun `addMobKillStats inserts and accumulates`() {
        transaction {
            statsRepo.addMobKillStats("test-uuid", "server1", mapOf("minecraft:zombie" to 2))
            statsRepo.addMobKillStats("test-uuid", "server1", mapOf("minecraft:zombie" to 3))
            val stats = statsRepo.getMobKillStats("test-uuid")
            assertEquals(5L, stats["minecraft:zombie"])
        }
    }

    @Test
    fun `addPlaytime accumulates seconds`() {
        transaction {
            statsRepo.addPlaytime("test-uuid", "server1", 60)
            statsRepo.addPlaytime("test-uuid", "server1", 120)
            val byServer = statsRepo.getPlaytimeByServer("test-uuid")
            assertEquals(180L, byServer["server1"])
        }
    }

    @Test
    fun `getTotalPlaytime sums across servers`() {
        transaction {
            statsRepo.addPlaytime("test-uuid", "server1", 100)
            statsRepo.addPlaytime("test-uuid", "server2", 200)
            assertEquals(300L, statsRepo.getTotalPlaytime("test-uuid"))
        }
    }

    @Test
    fun `addBlockPlaceStats inserts new record`() {
        transaction {
            statsRepo.addBlockPlaceStats("test-uuid", "server1", mapOf("minecraft:stone" to 10))
            val stats = statsRepo.getBlockPlaceStats("test-uuid")
            assertEquals(10L, stats["minecraft:stone"])
        }
    }

    @Test
    fun `addBlockPlaceStats accumulates on existing record`() {
        transaction {
            statsRepo.addBlockPlaceStats("test-uuid", "server1", mapOf("minecraft:stone" to 5))
            statsRepo.addBlockPlaceStats("test-uuid", "server1", mapOf("minecraft:stone" to 15))
            val stats = statsRepo.getBlockPlaceStats("test-uuid")
            assertEquals(20L, stats["minecraft:stone"])
        }
    }

    @Test
    fun `getTotalBlockPlaces sums all blocks`() {
        transaction {
            statsRepo.addBlockPlaceStats("test-uuid", "server1", mapOf("minecraft:stone" to 10, "minecraft:dirt" to 5))
            statsRepo.addBlockPlaceStats("test-uuid", "server2", mapOf("minecraft:stone" to 20))
            assertEquals(35L, statsRepo.getTotalBlockPlaces("test-uuid"))
        }
    }

    @Test
    fun `getTotalBlocks sums all mined blocks`() {
        transaction {
            statsRepo.addBlockStats("test-uuid", "server1", mapOf("minecraft:diamond_ore" to 3))
            statsRepo.addBlockStats("test-uuid", "server2", mapOf("minecraft:iron_ore" to 7))
            assertEquals(10L, statsRepo.getTotalBlocks("test-uuid"))
        }
    }

    @Test
    fun `getTotalMobKills sums all kills`() {
        transaction {
            statsRepo.addMobKillStats("test-uuid", "server1", mapOf("minecraft:zombie" to 5))
            statsRepo.addMobKillStats("test-uuid", "server2", mapOf("minecraft:skeleton" to 3))
            assertEquals(8L, statsRepo.getTotalMobKills("test-uuid"))
        }
    }
}
