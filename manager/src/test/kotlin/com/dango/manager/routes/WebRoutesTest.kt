package com.dango.manager.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.dango.common.api.TransactionHistoryResponse
import com.dango.common.api.TransferResponse
import com.dango.manager.auth.AuthConfig
import com.dango.manager.database.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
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

class WebRoutesTest {
    private lateinit var playerRepo: PlayerRepository
    private lateinit var statsRepo: StatsRepository
    private lateinit var serverRepo: ServerRepository
    private lateinit var memberRepo: MemberRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        System.setProperty("TESTING", "true")
        Database.connect("jdbc:h2:mem:test_web_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                EconomyTransactions,
                Servers,
                ServerMembers,
                BlockStats,
                MobKillStats,
                PlaytimeStats,
                BlockPlaceStats,
                PlayerRanks,
                PlayerMilestones,
            )
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "player1"
                it[name] = "Player1"
                it[balance] = 10000
                it[createdAt] = now
                it[lastLogin] = now
            }
            Players.insert {
                it[uuid] = "player2"
                it[name] = "Player2"
                it[balance] = 5000
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        playerRepo = PlayerRepository()
        statsRepo = StatsRepository()
        serverRepo = ServerRepository()
        memberRepo = MemberRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                PlayerMilestones,
                PlayerRanks,
                BlockPlaceStats,
                PlaytimeStats,
                MobKillStats,
                BlockStats,
                ServerMembers,
                Servers,
                EconomyTransactions,
                Players,
            )
        }
    }

    private fun generateJwt(uuid: String): String =
        JWT
            .create()
            .withIssuer(AuthConfig.jwtIssuer)
            .withAudience(AuthConfig.jwtAudience)
            .withClaim("uuid", uuid)
            .sign(Algorithm.HMAC256(AuthConfig.jwtSecret))

    private fun ApplicationTestBuilder.setupApp() {
        application {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(Authentication) {
                jwt("web") {
                    realm = "dango"
                    verifier(
                        JWT
                            .require(Algorithm.HMAC256(AuthConfig.jwtSecret))
                            .withIssuer(AuthConfig.jwtIssuer)
                            .withAudience(AuthConfig.jwtAudience)
                            .build(),
                    )
                    validate { credential ->
                        val uuid = credential.payload.getClaim("uuid")?.asString()
                        if (uuid != null) JWTPrincipal(credential.payload) else null
                    }
                }
            }
            routing {
                authenticate("web") {
                    route("/api/web") {
                        webRoutes(playerRepo, statsRepo, serverRepo, memberRepo, "/tmp/test-server-data")
                    }
                }
            }
        }
    }

    @Test
    fun `GET me-transactions returns transaction history`() =
        testApplication {
            setupApp()

            transaction {
                playerRepo.updateBalance("player1", 100, "報酬1", "server1")
                playerRepo.updateBalance("player1", -50, "購入", "server1")
            }

            val response =
                client.get("/api/web/me/transactions") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransactionHistoryResponse.serializer(), response.bodyAsText())
            assertEquals(2, result.transactions.size)
            assertEquals(-50L, result.transactions[0].amount)
            assertEquals(100L, result.transactions[1].amount)
        }

    @Test
    fun `GET me-transactions respects limit parameter`() =
        testApplication {
            setupApp()

            transaction {
                repeat(5) { i ->
                    playerRepo.updateBalance("player1", 100, "報酬$i")
                }
            }

            val response =
                client.get("/api/web/me/transactions?limit=3") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransactionHistoryResponse.serializer(), response.bodyAsText())
            assertEquals(3, result.transactions.size)
        }

    @Test
    fun `GET me-transactions requires auth`() =
        testApplication {
            setupApp()
            val response = client.get("/api/web/me/transactions")
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }

    @Test
    fun `POST me-transfer succeeds with valid request`() =
        testApplication {
            setupApp()

            val response =
                client.post("/api/web/me/transfer") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                    contentType(ContentType.Application.Json)
                    setBody("""{"toName":"Player2","amount":1000}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransferResponse.serializer(), response.bodyAsText())
            assertTrue(result.success)
            assertEquals(9000L, result.fromBalance)
            assertEquals(6000L, result.toBalance)
        }

    @Test
    fun `POST me-transfer fails with insufficient balance`() =
        testApplication {
            setupApp()

            val response =
                client.post("/api/web/me/transfer") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                    contentType(ContentType.Application.Json)
                    setBody("""{"toName":"Player2","amount":99999}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransferResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
            assertTrue(result.message.contains("Insufficient") || result.message.contains("残高"))
        }

    @Test
    fun `POST me-transfer fails when sending to self`() =
        testApplication {
            setupApp()

            val response =
                client.post("/api/web/me/transfer") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                    contentType(ContentType.Application.Json)
                    setBody("""{"toName":"Player1","amount":100}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransferResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
        }

    @Test
    fun `POST me-transfer fails with unknown recipient`() =
        testApplication {
            setupApp()

            val response =
                client.post("/api/web/me/transfer") {
                    header(HttpHeaders.Authorization, "Bearer ${generateJwt("player1")}")
                    contentType(ContentType.Application.Json)
                    setBody("""{"toName":"UnknownPlayer","amount":100}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransferResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
        }

    @Test
    fun `POST me-transfer requires auth`() =
        testApplication {
            setupApp()
            val response =
                client.post("/api/web/me/transfer") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"toName":"Player2","amount":100}""")
                }
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }
}
