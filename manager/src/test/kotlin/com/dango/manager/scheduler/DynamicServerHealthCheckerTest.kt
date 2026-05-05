package com.dango.manager.scheduler

import com.dango.common.models.GameMode
import com.dango.common.models.ServerStatus
import com.dango.common.models.ServerTemplate
import com.dango.manager.database.*
import com.dango.manager.util.MinecraftPingResult
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*
import kotlin.time.Clock

class DynamicServerHealthCheckerTest {
    private lateinit var serverRepo: ServerRepository

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:dynamic_health_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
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
            )
        }
        serverRepo = ServerRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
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

    private fun createPlayer(
        uuid: String,
        name: String,
    ) {
        val now = Clock.System.now()
        transaction {
            Players.insert {
                it[Players.uuid] = uuid
                it[Players.name] = name
                it[Players.createdAt] = now
                it[Players.lastLogin] = now
            }
        }
    }

    private fun createServer(
        name: String,
        ownerUuid: String,
        status: ServerStatus,
        port: Int,
    ) {
        transaction {
            Servers.insert {
                it[Servers.name] = name
                it[Servers.ownerUuid] = ownerUuid
                it[Servers.template] = ServerTemplate.VANILLA.name
                it[Servers.gamemode] = GameMode.SURVIVAL.name
                it[Servers.port] = port
                it[Servers.status] = status.name
                it[Servers.maxPlayers] = 10
                it[Servers.createdAt] = Clock.System.now()
            }
        }
    }

    @Test
    fun `check pings running servers with mc- prefix hostname`() {
        createPlayer("uuid-1", "Player1")
        createServer("myserver", "uuid-1", ServerStatus.RUNNING, 25580)

        val pingedHosts = mutableListOf<Pair<String, Int>>()
        val checker =
            DynamicServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { host, port, _ ->
                    pingedHosts.add(host to port)
                    MinecraftPingResult(onlinePlayers = 5, maxPlayers = 20)
                },
            )

        checker.checkNow()

        assertEquals(1, pingedHosts.size)
        assertEquals("mc-myserver" to 25565, pingedHosts[0])
        val health = checker.getHealth("myserver")
        assertNotNull(health)
        assertTrue(health.online)
        assertEquals(5, health.onlinePlayers)
        assertEquals(20, health.maxPlayers)
    }

    @Test
    fun `check skips non-running servers`() {
        createPlayer("uuid-1", "Player1")
        createServer("stopped-server", "uuid-1", ServerStatus.STOPPED, 25581)

        val pingedHosts = mutableListOf<String>()
        val checker =
            DynamicServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { host, _, _ ->
                    pingedHosts.add(host)
                    MinecraftPingResult(onlinePlayers = 1, maxPlayers = 20)
                },
            )

        checker.checkNow()

        assertTrue(pingedHosts.isEmpty())
        assertNull(checker.getHealth("stopped-server"))
    }

    @Test
    fun `check marks server offline when ping fails`() {
        createPlayer("uuid-1", "Player1")
        createServer("offline-server", "uuid-1", ServerStatus.RUNNING, 25582)

        val checker =
            DynamicServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { _, _, _ -> null },
            )

        checker.checkNow()

        val health = checker.getHealth("offline-server")
        assertNotNull(health)
        assertFalse(health.online)
        assertEquals(0, health.onlinePlayers)
    }

    @Test
    fun `check pings all running servers`() {
        createPlayer("uuid-1", "Player1")
        createPlayer("uuid-2", "Player2")
        createServer("server-a", "uuid-1", ServerStatus.RUNNING, 25583)
        createServer("server-b", "uuid-2", ServerStatus.RUNNING, 25584)
        createServer("server-c", "uuid-1", ServerStatus.STOPPED, 25585)

        val pingedHosts = mutableListOf<String>()
        val checker =
            DynamicServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { host, _, _ ->
                    pingedHosts.add(host)
                    MinecraftPingResult(onlinePlayers = 3, maxPlayers = 10)
                },
            )

        checker.checkNow()

        assertEquals(2, pingedHosts.size)
        assertTrue(pingedHosts.contains("mc-server-a"))
        assertTrue(pingedHosts.contains("mc-server-b"))
        assertNull(checker.getHealth("server-c"))
    }

    @Test
    fun `check removes cache entry when server is no longer running`() {
        createPlayer("uuid-1", "Player1")
        createServer("temp-server", "uuid-1", ServerStatus.RUNNING, 25586)

        val checker =
            DynamicServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { _, _, _ ->
                    MinecraftPingResult(onlinePlayers = 2, maxPlayers = 10)
                },
            )

        // 初回チェック: キャッシュにエントリあり
        checker.checkNow()
        assertNotNull(checker.getHealth("temp-server"))

        // サーバーを停止状態に変更
        transaction {
            serverRepo.updateStatus("temp-server", ServerStatus.STOPPED)
        }

        // 再チェック: RUNNINGでなくなったのでキャッシュから削除される
        checker.checkNow()
        assertNull(checker.getHealth("temp-server"))
    }
}
