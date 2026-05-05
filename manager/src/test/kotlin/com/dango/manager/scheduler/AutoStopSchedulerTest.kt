package com.dango.manager.scheduler

import com.dango.common.models.GameMode
import com.dango.common.models.ServerStatus
import com.dango.common.models.ServerTemplate
import com.dango.manager.database.*
import com.dango.manager.docker.DockerService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

class AutoStopSchedulerTest {
    private lateinit var serverRepo: ServerRepository
    private lateinit var logRepo: LogRepository
    private lateinit var dockerService: DockerService

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_auto_stop;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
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
        logRepo = LogRepository()
        dockerService = mockk(relaxed = true)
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

    private fun createRunningServer(
        name: String,
        containerId: String,
        lastActiveMinutesAgo: Long,
    ) {
        transaction {
            if (Players.selectAll().where { Players.uuid eq "owner1" }.count() == 0L) {
                Players.insert {
                    it[uuid] = "owner1"
                    it[Players.name] = "TestOwner"
                    it[balance] = 0
                    it[createdAt] = Clock.System.now()
                    it[lastLogin] = Clock.System.now()
                }
            }
            serverRepo.create(name, "owner1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
            serverRepo.updateStatus(name, ServerStatus.RUNNING)
            Servers.update({ Servers.name eq name }) {
                it[Servers.containerId] = containerId
                it[Servers.lastActive] = Clock.System.now() - lastActiveMinutesAgo.minutes
            }
        }
    }

    @Test
    fun `アイドルタイムアウトを超えたサーバーが停止される`() {
        createRunningServer("idle-server", "container-123", lastActiveMinutesAgo = 35)
        every { dockerService.isRunning("container-123") } returns true

        val scheduler = AutoStopScheduler(serverRepo, dockerService, logRepo, idleTimeoutMinutes = 30)
        scheduler.check()

        verify { dockerService.stop("container-123") }
        val status = transaction { serverRepo.findByName("idle-server")!![Servers.status] }
        assertEquals(ServerStatus.STOPPED.name, status)
    }

    @Test
    fun `タイムアウト未満のサーバーは停止されない`() {
        createRunningServer("active-server", "container-456", lastActiveMinutesAgo = 10)
        every { dockerService.isRunning("container-456") } returns true

        val scheduler = AutoStopScheduler(serverRepo, dockerService, logRepo, idleTimeoutMinutes = 30)
        scheduler.check()

        verify(exactly = 0) { dockerService.stop(any()) }
        val status = transaction { serverRepo.findByName("active-server")!![Servers.status] }
        assertEquals(ServerStatus.RUNNING.name, status)
    }

    @Test
    fun `コンテナが予期せず停止している場合ステータスがSTOPPEDに更新される`() {
        createRunningServer("crashed-server", "container-789", lastActiveMinutesAgo = 5)
        every { dockerService.isRunning("container-789") } returns false

        val scheduler = AutoStopScheduler(serverRepo, dockerService, logRepo, idleTimeoutMinutes = 30)
        scheduler.check()

        verify(exactly = 0) { dockerService.stop(any()) }
        val status = transaction { serverRepo.findByName("crashed-server")!![Servers.status] }
        assertEquals(ServerStatus.STOPPED.name, status)
    }

    @Test
    fun `自動停止時にログが記録される`() {
        createRunningServer("log-server", "container-log", lastActiveMinutesAgo = 40)
        every { dockerService.isRunning("container-log") } returns true

        val scheduler = AutoStopScheduler(serverRepo, dockerService, logRepo, idleTimeoutMinutes = 30)
        scheduler.check()

        val logs =
            transaction {
                Logs.selectAll().where { Logs.logType eq "server_auto_stop" }.toList()
            }
        assertEquals(1, logs.size)
        assertTrue(logs[0][Logs.message].contains("log-server"))
    }

    @Test
    fun `コンテナ予期せず停止時にクラッシュログが記録される`() {
        createRunningServer("crash-log-server", "container-crash", lastActiveMinutesAgo = 5)
        every { dockerService.isRunning("container-crash") } returns false

        val scheduler = AutoStopScheduler(serverRepo, dockerService, logRepo, idleTimeoutMinutes = 30)
        scheduler.check()

        val logs =
            transaction {
                Logs.selectAll().where { Logs.logType eq "server_crash" }.toList()
            }
        assertEquals(1, logs.size)
        assertTrue(logs[0][Logs.message].contains("crash-log-server"))
    }
}
