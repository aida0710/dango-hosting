package com.dango.manager.database

import com.dango.common.models.GameMode
import com.dango.common.models.ServerStatus
import com.dango.common.models.ServerTemplate
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

class ServerRepositoryTest {
    private lateinit var serverRepo: ServerRepository
    private lateinit var playerRepo: PlayerRepository

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                Servers,
                StaticServers,
                Logs,
                EconomyTransactions,
                ServerMembers,
                ServerInvitations,
                BlockStats,
                MobKillStats,
                PlaytimeStats,
                BlockPlaceStats,
                ServerBans,
                ServerLikes,
            )
        }
        serverRepo = ServerRepository()
        playerRepo = PlayerRepository()
        transaction {
            playerRepo.upsert("test-uuid-1", "TestPlayer")
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                ServerLikes,
                ServerBans,
                BlockPlaceStats,
                PlaytimeStats,
                MobKillStats,
                BlockStats,
                ServerInvitations,
                ServerMembers,
                EconomyTransactions,
                Logs,
                Servers,
                StaticServers,
                Players,
            )
        }
    }

    @Test
    fun `create server allocates port and returns id`() {
        transaction {
            val id = serverRepo.create("my-server", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            assertNotNull(id)

            val server = serverRepo.findByName("my-server")
            assertNotNull(server)
            assertEquals("my-server", server[Servers.name])
            assertEquals(ServerStatus.CREATING.name, server[Servers.status])
            assertTrue(server[Servers.port] in 25580..25629)
        }
    }

    @Test
    fun `create server returns null when ports exhausted`() {
        transaction {
            // ポート範囲: 25580〜25629 = 50ポート
            repeat(50) { i ->
                serverRepo.create("server-$i", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            }
            val result = serverRepo.create("one-too-many", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            assertNull(result)
        }
    }

    @Test
    fun `update status changes server status`() {
        transaction {
            serverRepo.create("my-server", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.updateStatus("my-server", ServerStatus.RUNNING, "container-123")

            val server = serverRepo.findByName("my-server")
            assertNotNull(server)
            assertEquals(ServerStatus.RUNNING.name, server[Servers.status])
            assertEquals("container-123", server[Servers.containerId])
        }
    }

    @Test
    fun `listAll returns servers ordered by lastActive descending`() {
        transaction {
            serverRepo.create("server-a", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.create("server-b", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.create("server-c", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)

            // server-b を最も最近に起動
            serverRepo.updateLastActive("server-a")
            Thread.sleep(50)
            serverRepo.updateLastActive("server-c")
            Thread.sleep(50)
            serverRepo.updateLastActive("server-b")

            val servers = serverRepo.listAll()
            assertEquals(3, servers.size)
            assertEquals("server-b", servers[0][Servers.name])
            assertEquals("server-c", servers[1][Servers.name])
            assertEquals("server-a", servers[2][Servers.name])
        }
    }

    @Test
    fun `listAll puts servers with null lastActive at the end`() {
        transaction {
            serverRepo.create("no-active", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.create("has-active", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)

            serverRepo.updateLastActive("has-active")

            val servers = serverRepo.listAll()
            assertEquals(2, servers.size)
            assertEquals("has-active", servers[0][Servers.name])
            assertEquals("no-active", servers[1][Servers.name])
        }
    }

    @Test
    fun `delete removes server`() {
        transaction {
            serverRepo.create("my-server", "test-uuid-1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.delete("my-server")
            assertNull(serverRepo.findByName("my-server"))
        }
    }
}
