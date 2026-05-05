package com.dango.manager.routes

import com.dango.common.api.RankResponse
import com.dango.common.api.RankUpdateRequest
import com.dango.common.models.Rank
import com.dango.manager.database.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

private fun Application.rankTestModule(
    rankRepo: RankRepository,
    playerRepo: PlayerRepository,
) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        route("/api") {
            rankRoutes(rankRepo, playerRepo)
        }
    }
}

class RankRoutesTest {
    private lateinit var rankRepo: RankRepository
    private lateinit var playerRepo: PlayerRepository

    companion object {
        private const val PLAYER_UUID = "rank-player-uuid"
        private const val PLAYER_NAME = "RankPlayer"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:rank_routes_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, Servers, PlayerRanks, EconomyTransactions, PlayerMilestones)
        }
        rankRepo = RankRepository()
        playerRepo = PlayerRepository()
        transaction {
            playerRepo.upsert(PLAYER_UUID, PLAYER_NAME)
            // 残高10000に設定
            playerRepo.updateBalance(PLAYER_UUID, 10000, "初期残高")
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(PlayerMilestones, EconomyTransactions, PlayerRanks, Servers, Players)
        }
    }

    private fun ApplicationTestBuilder.configureTestApp() {
        application { rankTestModule(rankRepo, playerRepo) }
    }

    private fun ApplicationTestBuilder.jsonClient() =
        createClient {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun `GET rank でランク情報取得`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response = client.get("/api/players/$PLAYER_UUID/rank")
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<RankResponse>()
            assertEquals(Rank.FREE, body.rank)
            assertEquals(1, body.maxServers)
            assertEquals(0, body.currentServers)
        }

    @Test
    fun `POST rank purchaseUpgrade 残高十分で成功`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/players/$PLAYER_UUID/rank") {
                    contentType(ContentType.Application.Json)
                    setBody(RankUpdateRequest(purchaseUpgrade = true))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<RankResponse>()
            assertEquals(Rank.PREMIUM, body.rank)
            assertEquals(3, body.maxServers)

            // 残高確認: 10000 - 5000 + 100(マイルストーン報酬) = 5100
            val balance = transaction { playerRepo.getBalance(PLAYER_UUID) }
            assertEquals(5100L, balance)
        }

    @Test
    fun `POST rank purchaseUpgrade 残高不足で400`() =
        testApplication {
            // 残高を100に設定
            transaction {
                playerRepo.updateBalance(PLAYER_UUID, -9900, "残高減少")
            }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/players/$PLAYER_UUID/rank") {
                    contentType(ContentType.Application.Json)
                    setBody(RankUpdateRequest(purchaseUpgrade = true))
                }
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertTrue(response.bodyAsText().contains("Insufficient balance"))
        }

    @Test
    fun `POST rank purchaseUpgrade 最大ランクで409 Conflict`() =
        testApplication {
            // VIP（最大ランク）に設定
            transaction {
                playerRepo.updateBalance(PLAYER_UUID, 90000, "大量残高")
                rankRepo.ensureRank(PLAYER_UUID)
                rankRepo.setRank(PLAYER_UUID, Rank.VIP)
            }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/players/$PLAYER_UUID/rank") {
                    contentType(ContentType.Application.Json)
                    setBody(RankUpdateRequest(purchaseUpgrade = true))
                }
            assertEquals(HttpStatusCode.Conflict, response.status)
            assertTrue(response.bodyAsText().contains("max rank"))
        }

    @Test
    fun `POST rank purchaseUpgrade=false でNo action 400`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/players/$PLAYER_UUID/rank") {
                    contentType(ContentType.Application.Json)
                    setBody(RankUpdateRequest(purchaseUpgrade = false))
                }
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertTrue(response.bodyAsText().contains("No action specified"))
        }
}
