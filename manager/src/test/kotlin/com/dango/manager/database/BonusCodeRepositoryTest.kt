package com.dango.manager.database

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BonusCodeRepositoryTest {
    private val playerRepo = PlayerRepository()
    private val repo = BonusCodeRepository(playerRepo)

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_bonus_code;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.drop(CodeRedemptions, EconomyTransactions, Players)
            SchemaUtils.create(Players, EconomyTransactions, CodeRedemptions)
        }
        transaction {
            playerRepo.upsert("uuid-1", "TestPlayer")
        }
    }

    @Test
    fun `有効なコードを引き換えできる`() {
        transaction {
            val result = repo.redeemCode("uuid-1", "WELCOME2026")
            assertTrue(result.success)
            assertTrue(result.currency > 0 || result.items.isNotEmpty())
        }
    }

    @Test
    fun `同じコードを2回引き換えできない`() {
        transaction {
            repo.redeemCode("uuid-1", "WELCOME2026")
            val result = repo.redeemCode("uuid-1", "WELCOME2026")
            assertFalse(result.success)
            assertEquals("このコードは既に使用済みです", result.message)
        }
    }

    @Test
    fun `存在しないコードはエラー`() {
        transaction {
            val result = repo.redeemCode("uuid-1", "INVALID_CODE")
            assertFalse(result.success)
            assertEquals("無効なコードです", result.message)
        }
    }

    @Test
    fun `コードは大文字小文字を区別しない`() {
        transaction {
            val result = repo.redeemCode("uuid-1", "welcome2026")
            assertTrue(result.success)
        }
    }

    @Test
    fun `通貨報酬が残高に加算される`() {
        transaction {
            val code = BonusCodeRepository.BONUS_CODES.entries.first { it.value.currency > 0 }
            val result = repo.redeemCode("uuid-1", code.key)
            assertTrue(result.success)
            assertEquals(code.value.currency, result.currency)
            val balance = playerRepo.getBalance("uuid-1")
            assertEquals(code.value.currency, balance)
        }
    }

    @Test
    fun `アイテム報酬がレスポンスに含まれる`() {
        transaction {
            val code = BonusCodeRepository.BONUS_CODES.entries.first { it.value.items.isNotEmpty() }
            val result = repo.redeemCode("uuid-1", code.key)
            assertTrue(result.success)
            assertTrue(result.items.isNotEmpty())
            val item = result.items.first()
            assertNotNull(item.materialId)
            assertTrue(item.amount > 0)
        }
    }
}
