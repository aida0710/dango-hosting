package com.dango.manager.database

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

class PlayerRepositoryTest {
    private lateinit var playerRepo: PlayerRepository

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_player_repo;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, EconomyTransactions)
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "player1"
                it[name] = "Player1"
                it[balance] = 10000
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        playerRepo = PlayerRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(EconomyTransactions, Players)
        }
    }

    @Test
    fun `getTransactionHistory returns transactions in descending order`() {
        transaction {
            playerRepo.updateBalance("player1", 100, "報酬1", "server1")
            playerRepo.updateBalance("player1", 200, "報酬2", "server2")
            playerRepo.updateBalance("player1", -50, "購入", "server1")

            val history = playerRepo.getTransactionHistory("player1")
            assertEquals(3, history.size)
            // 最新が先頭
            assertEquals(-50L, history[0][EconomyTransactions.amount])
            assertEquals(200L, history[1][EconomyTransactions.amount])
            assertEquals(100L, history[2][EconomyTransactions.amount])
        }
    }

    @Test
    fun `getTransactionHistory respects limit`() {
        transaction {
            repeat(5) { i ->
                playerRepo.updateBalance("player1", 100, "報酬$i")
            }

            val history = playerRepo.getTransactionHistory("player1", limit = 3)
            assertEquals(3, history.size)
        }
    }

    @Test
    fun `getTransactionHistory returns empty list for player with no transactions`() {
        transaction {
            val history = playerRepo.getTransactionHistory("player1")
            assertTrue(history.isEmpty())
        }
    }
}
