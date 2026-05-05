package com.dango.manager.scheduler

import com.dango.manager.database.*
import com.dango.manager.util.MinecraftPingResult
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

class StaticServerHealthCheckerTest {
    private lateinit var serverRepo: ServerRepository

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

    @Test
    fun `check uses server name directly as hostname`() {
        transaction {
            StaticServers.insert {
                it[name] = "lobby"
                it[port] = 25565
                it[serverType] = "paper"
            }
        }

        val pingedHosts = mutableListOf<String>()
        val checker =
            StaticServerHealthChecker(
                serverRepo = serverRepo,
                pingFn = { host, port, _ ->
                    pingedHosts.add(host)
                    MinecraftPingResult(onlinePlayers = 1, maxPlayers = 20)
                },
            )

        checker.checkNow()

        assertEquals(listOf("lobby"), pingedHosts)
        val health = checker.getHealth("lobby")
        assertNotNull(health)
        assertTrue(health.online)
        assertEquals(1, health.onlinePlayers)
    }
}
