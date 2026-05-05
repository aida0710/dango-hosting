package com.dango.manager.database

import com.dango.common.api.MilestoneType
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

class MilestoneRepositoryTest {
    private lateinit var milestoneRepo: MilestoneRepository
    private lateinit var playerRepo: PlayerRepository

    companion object {
        private const val PLAYER_UUID = "player-uuid-1"
        private const val PLAYER_NAME = "TestPlayer"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:milestone_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, PlayerMilestones)
        }
        milestoneRepo = MilestoneRepository()
        playerRepo = PlayerRepository()
        transaction {
            playerRepo.upsert(PLAYER_UUID, PLAYER_NAME)
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(PlayerMilestones, Players)
        }
    }

    @Test
    fun `新規マイルストーン達成でtrueを返す`() {
        transaction {
            val result = milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)
            assertTrue(result)
        }
    }

    @Test
    fun `同じマイルストーンの重複達成でfalseを返す`() {
        transaction {
            milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)
            val result = milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)
            assertFalse(result)
        }
    }

    @Test
    fun `達成済みマイルストーンをisAchievedで確認できる`() {
        transaction {
            assertFalse(milestoneRepo.isAchieved(PLAYER_UUID, MilestoneType.USE_MONEY))
            milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)
            assertTrue(milestoneRepo.isAchieved(PLAYER_UUID, MilestoneType.USE_MONEY))
        }
    }

    @Test
    fun `全マイルストーン一覧を取得できる`() {
        transaction {
            milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)
            milestoneRepo.achieve(PLAYER_UUID, MilestoneType.CREATE_SERVER)

            val milestones = milestoneRepo.getPlayerMilestones(PLAYER_UUID)
            assertEquals(MilestoneType.entries.size, milestones.size)

            val achieved = milestones.filter { it.achieved }
            assertEquals(2, achieved.size)

            val useMoneyEntry = milestones.first { it.milestone == MilestoneType.USE_MONEY }
            assertTrue(useMoneyEntry.achieved)
            assertNotNull(useMoneyEntry.achievedAt)
            assertEquals("/moneyコマンドを使った", useMoneyEntry.displayName)

            val visitMasterEntry = milestones.first { it.milestone == MilestoneType.VISIT_MASTER }
            assertFalse(visitMasterEntry.achieved)
            assertNull(visitMasterEntry.achievedAt)
        }
    }

    @Test
    fun `異なるプレイヤーのマイルストーンは独立している`() {
        val player2Uuid = "player-uuid-2"
        transaction {
            playerRepo.upsert(player2Uuid, "Player2")
            milestoneRepo.achieve(PLAYER_UUID, MilestoneType.USE_MONEY)

            assertTrue(milestoneRepo.isAchieved(PLAYER_UUID, MilestoneType.USE_MONEY))
            assertFalse(milestoneRepo.isAchieved(player2Uuid, MilestoneType.USE_MONEY))
        }
    }

    @Test
    fun `新マイルストーン5種が達成できる`() {
        val newMilestones =
            listOf(
                MilestoneType.VISIT_NETHER,
                MilestoneType.VISIT_END,
                MilestoneType.KILL_WITHER,
                MilestoneType.KILL_ENDER_DRAGON,
                MilestoneType.CREATE_FLAT,
            )
        transaction {
            for (milestone in newMilestones) {
                assertTrue(milestoneRepo.achieve(PLAYER_UUID, milestone), "${milestone.name} should be achievable")
                assertTrue(milestoneRepo.isAchieved(PLAYER_UUID, milestone), "${milestone.name} should be achieved")
                assertEquals(100L, milestone.reward, "${milestone.name} reward should be 100")
            }
        }
    }

    @Test
    fun `レベル50-100-150マイルストーンが全て報酬100で達成できる`() {
        val levelMilestones =
            listOf(
                MilestoneType.LEVEL_MINING_50,
                MilestoneType.LEVEL_MINING_100,
                MilestoneType.LEVEL_MINING_150,
                MilestoneType.LEVEL_CITIZEN_50,
                MilestoneType.LEVEL_CITIZEN_100,
                MilestoneType.LEVEL_CITIZEN_150,
                MilestoneType.LEVEL_MERCHANT_50,
                MilestoneType.LEVEL_MERCHANT_100,
                MilestoneType.LEVEL_MERCHANT_150,
                MilestoneType.LEVEL_BUILDER_50,
                MilestoneType.LEVEL_BUILDER_100,
                MilestoneType.LEVEL_BUILDER_150,
                MilestoneType.LEVEL_SLAYER_50,
                MilestoneType.LEVEL_SLAYER_100,
                MilestoneType.LEVEL_SLAYER_150,
            )
        transaction {
            for (milestone in levelMilestones) {
                assertTrue(milestoneRepo.achieve(PLAYER_UUID, milestone), "${milestone.name} should be achievable")
                assertEquals(100L, milestone.reward, "${milestone.name} reward should be 100")
            }
        }
    }

    @Test
    fun `ゲームプレイ系マイルストーン8種が報酬100で達成できる`() {
        val milestones =
            listOf(
                MilestoneType.FIRST_LOGIN,
                MilestoneType.KILL_ELDER_GUARDIAN,
                MilestoneType.KILL_WARDEN,
                MilestoneType.MINE_DIAMOND,
                MilestoneType.MINE_ANCIENT_DEBRIS,
                MilestoneType.USE_PAY,
                MilestoneType.SET_TITLE,
                MilestoneType.RANKUP,
            )
        transaction {
            for (milestone in milestones) {
                assertTrue(milestoneRepo.achieve(PLAYER_UUID, milestone), "${milestone.name} should be achievable")
                assertEquals(100L, milestone.reward, "${milestone.name} reward should be 100")
            }
        }
    }
}
