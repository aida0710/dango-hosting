package com.dango.manager.routes

import com.dango.common.api.PublicProfileResponse
import com.dango.manager.database.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

class PlayerRoutesPublicTest {
    private lateinit var playerRepo: PlayerRepository
    private lateinit var statsRepo: StatsRepository
    private lateinit var milestoneRepo: MilestoneRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_player_public;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                BlockStats,
                MobKillStats,
                PlaytimeStats,
                BlockPlaceStats,
                EconomyTransactions,
                PlayerMilestones,
            )
        }
        playerRepo = PlayerRepository()
        statsRepo = StatsRepository()
        milestoneRepo = MilestoneRepository()
        transaction {
            playerRepo.upsert("player-uuid-1", "TestPlayer")
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                PlayerMilestones,
                EconomyTransactions,
                BlockPlaceStats,
                PlaytimeStats,
                MobKillStats,
                BlockStats,
                Players,
            )
        }
    }

    @Test
    fun `GET players by name returns PublicProfileResponse without balance`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/public") { playerRoutesPublic(playerRepo, statsRepo, milestoneRepo) }
            }

            val response = client.get("/api/public/players/TestPlayer")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(PublicProfileResponse.serializer(), response.bodyAsText())
            assertEquals("TestPlayer", result.player.name)
            assertEquals("player-uuid-1", result.player.uuid)
            // PublicPlayerResponse にはbalanceフィールドがない
            assertNotNull(result.stats)
            assertNotNull(result.levels)
        }

    @Test
    fun `GET players by name returns 404 for unknown player`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/public") { playerRoutesPublic(playerRepo, statsRepo, milestoneRepo) }
            }

            val response = client.get("/api/public/players/UnknownPlayer")
            assertEquals(HttpStatusCode.NotFound, response.status)
        }
}
