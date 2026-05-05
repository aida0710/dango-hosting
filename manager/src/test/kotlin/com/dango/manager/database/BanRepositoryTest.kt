package com.dango.manager.database

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*
import kotlin.time.Clock

class BanRepositoryTest {
    private lateinit var banRepo: BanRepository
    private lateinit var playerRepo: PlayerRepository

    companion object {
        private const val PLAYER_UUID = "player-uuid-1"
        private const val PLAYER_NAME = "TestPlayer"
        private const val PLAYER_UUID_2 = "player-uuid-2"
        private const val PLAYER_NAME_2 = "TestPlayer2"
        private const val ADMIN_UUID = "admin-uuid"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:ban_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, Servers, NetworkBans, ServerBans)
        }
        banRepo = BanRepository()
        playerRepo = PlayerRepository()
        transaction {
            playerRepo.upsert(PLAYER_UUID, PLAYER_NAME)
            playerRepo.upsert(PLAYER_UUID_2, PLAYER_NAME_2)
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(ServerBans, NetworkBans, Servers, Players)
        }
    }

    // === PlayerRepository.findByName ===

    @Test
    fun `findByNameで既存プレイヤーを取得できる`() {
        transaction {
            val player = playerRepo.findByName(PLAYER_NAME)
            assertNotNull(player)
            assertEquals(PLAYER_UUID, player[Players.uuid])
        }
    }

    @Test
    fun `findByNameで存在しない名前はnull`() {
        transaction {
            val player = playerRepo.findByName("NonExistentPlayer")
            assertNull(player)
        }
    }

    // === Cycle 1: ネットワークBAN基本操作 ===

    @Test
    fun `ネットワークBANを作成できる`() {
        transaction {
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "テスト理由")
            val ban = banRepo.getActiveBan(PLAYER_UUID)
            assertNotNull(ban)
            assertEquals(PLAYER_UUID, ban[NetworkBans.playerUuid])
            assertEquals(ADMIN_UUID, ban[NetworkBans.bannedBy])
            assertEquals("テスト理由", ban[NetworkBans.reason])
            assertTrue(ban[NetworkBans.active])
            assertNull(ban[NetworkBans.expiresAt])
        }
    }

    @Test
    fun `BAN解除できる`() {
        transaction {
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "テスト理由")
            assertNotNull(banRepo.getActiveBan(PLAYER_UUID))

            banRepo.unbanPlayer(PLAYER_UUID)
            assertNull(banRepo.getActiveBan(PLAYER_UUID))
        }
    }

    @Test
    fun `BANされていないプレイヤーはnull`() {
        transaction {
            assertNull(banRepo.getActiveBan(PLAYER_UUID))
        }
    }

    // === Cycle 2: 期限付きBAN ===

    @Test
    fun `期限付きBANが期限切れ後にnullを返す`() {
        transaction {
            // 過去に期限切れとなるBANを作成
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "短期BAN", durationSeconds = -1)
            assertNull(banRepo.getActiveBan(PLAYER_UUID))
        }
    }

    @Test
    fun `期限内のBANは有効`() {
        transaction {
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "長期BAN", durationSeconds = 86400)
            val ban = banRepo.getActiveBan(PLAYER_UUID)
            assertNotNull(ban)
            assertNotNull(ban[NetworkBans.expiresAt])
        }
    }

    // === Cycle 3: ネットワークBANリスト ===

    @Test
    fun `ネットワークBANリストを取得できる`() {
        transaction {
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "理由1")
            banRepo.banPlayer(PLAYER_UUID_2, ADMIN_UUID, "理由2")

            val bans = banRepo.listNetworkBans()
            assertEquals(2, bans.size)
        }
    }

    @Test
    fun `activeOnlyでフィルタできる`() {
        transaction {
            banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "理由1")
            banRepo.banPlayer(PLAYER_UUID_2, ADMIN_UUID, "理由2")
            banRepo.unbanPlayer(PLAYER_UUID)

            val activeBans = banRepo.listNetworkBans(activeOnly = true)
            assertEquals(1, activeBans.size)

            val allBans = banRepo.listNetworkBans(activeOnly = false)
            assertEquals(2, allBans.size)
        }
    }

    // === Cycle 4: サーバーBAN ===

    @Test
    fun `サーバーBANを作成できる`() {
        createTestServer("test-server")
        transaction {
            banRepo.banFromServer("test-server", PLAYER_UUID, ADMIN_UUID, "サーバーBAN理由")
            assertTrue(banRepo.isServerBanned("test-server", PLAYER_UUID))
        }
    }

    @Test
    fun `サーバーBAN解除できる`() {
        createTestServer("test-server")
        transaction {
            banRepo.banFromServer("test-server", PLAYER_UUID, ADMIN_UUID, "サーバーBAN理由")
            assertTrue(banRepo.isServerBanned("test-server", PLAYER_UUID))

            banRepo.unbanFromServer("test-server", PLAYER_UUID)
            assertFalse(banRepo.isServerBanned("test-server", PLAYER_UUID))
        }
    }

    @Test
    fun `別サーバーのBANは影響しない`() {
        createTestServer("server-a")
        createTestServer("server-b")
        transaction {
            banRepo.banFromServer("server-a", PLAYER_UUID, ADMIN_UUID, "サーバーAでBAN")
            assertTrue(banRepo.isServerBanned("server-a", PLAYER_UUID))
            assertFalse(banRepo.isServerBanned("server-b", PLAYER_UUID))
        }
    }

    @Test
    fun `サーバーBANリストを取得できる`() {
        createTestServer("test-server")
        transaction {
            banRepo.banFromServer("test-server", PLAYER_UUID, ADMIN_UUID, "理由1")
            banRepo.banFromServer("test-server", PLAYER_UUID_2, ADMIN_UUID, "理由2")

            val bans = banRepo.listServerBans("test-server")
            assertEquals(2, bans.size)
        }
    }

    private fun createTestServer(name: String) {
        transaction {
            val port = 25580 + Servers.selectAll().count().toInt()
            Servers.insert {
                it[Servers.name] = name
                it[Servers.ownerUuid] = PLAYER_UUID
                it[Servers.template] = "VANILLA"
                it[Servers.gamemode] = "SURVIVAL"
                it[Servers.port] = port
                it[Servers.status] = "RUNNING"
                it[Servers.createdAt] = Clock.System.now()
                it[Servers.accessMode] = "PUBLIC"
            }
        }
    }
}
