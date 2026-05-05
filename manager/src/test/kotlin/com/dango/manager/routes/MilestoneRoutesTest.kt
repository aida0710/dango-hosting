package com.dango.manager.routes

import com.dango.common.api.AchieveMilestoneRequest
import com.dango.common.api.AchieveMilestoneResponse
import com.dango.common.api.MilestoneType
import com.dango.common.api.PlayerMilestonesResponse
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
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*
import kotlin.time.Clock

class MilestoneRoutesTest {
    private lateinit var milestoneRepo: MilestoneRepository
    private lateinit var playerRepo: PlayerRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_milestone_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, EconomyTransactions, PlayerMilestones)
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "player1"
                it[name] = "Player1"
                it[balance] = 1000
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        milestoneRepo = MilestoneRepository()
        playerRepo = PlayerRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(PlayerMilestones, EconomyTransactions, Players)
        }
    }

    @Test
    fun `POST achieve で新規マイルストーン達成すると報酬付与`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { milestoneRoutes(milestoneRepo, playerRepo) }
            }
            val request = AchieveMilestoneRequest(playerUuid = "player1", milestone = MilestoneType.USE_MONEY)
            val response =
                client.post("/api/milestones/achieve") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(AchieveMilestoneRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(AchieveMilestoneResponse.serializer(), response.bodyAsText())
            assertTrue(result.achieved)
            assertEquals(MilestoneType.USE_MONEY, result.milestone)
            assertEquals(100L, result.reward)

            // 残高が増えていることを確認
            transaction {
                assertEquals(1100L, playerRepo.getBalance("player1"))
            }
        }

    @Test
    fun `POST achieve で既達成マイルストーンは報酬なし`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { milestoneRoutes(milestoneRepo, playerRepo) }
            }
            // 事前に達成
            transaction { milestoneRepo.achieve("player1", MilestoneType.USE_MONEY) }

            val request = AchieveMilestoneRequest(playerUuid = "player1", milestone = MilestoneType.USE_MONEY)
            val response =
                client.post("/api/milestones/achieve") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(AchieveMilestoneRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(AchieveMilestoneResponse.serializer(), response.bodyAsText())
            assertFalse(result.achieved)
            assertEquals(0L, result.reward)
        }

    @Test
    fun `GET player milestones で一覧取得`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { milestoneRoutes(milestoneRepo, playerRepo) }
            }
            transaction { milestoneRepo.achieve("player1", MilestoneType.CREATE_SERVER) }

            val response = client.get("/api/milestones/player/player1")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(PlayerMilestonesResponse.serializer(), response.bodyAsText())
            assertEquals(MilestoneType.entries.size, result.totalCount)
            assertEquals(1, result.achievedCount)
            assertEquals(MilestoneType.entries.size, result.milestones.size)
        }
}
