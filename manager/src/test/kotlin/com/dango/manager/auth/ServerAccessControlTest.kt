package com.dango.manager.auth

import com.dango.common.api.BatchStatsEntry
import com.dango.common.api.BatchStatsRequest
import com.dango.manager.database.*
import com.dango.manager.routes.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock

class ServerAccessControlTest {
    private lateinit var statsRepo: StatsRepository
    private lateinit var playerRepo: PlayerRepository
    private lateinit var logRepo: LogRepository
    private lateinit var shopRepo: ShopRepository
    private lateinit var rankRepo: RankRepository
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private const val INTERNAL_TOKEN = "internal-service-key"
        private const val DYNAMIC_TOKEN = "dynamic-mc-testserver"
        private const val OTHER_DYNAMIC_TOKEN = "dynamic-mc-otherserver"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_access_control;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                EconomyTransactions,
                Logs,
                BlockStats,
                MobKillStats,
                PlaytimeStats,
                BlockPlaceStats,
                Servers,
                ServerMembers,
                PlayerRanks,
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
            Servers.insert {
                it[name] = "testserver"
                it[ownerUuid] = "player1"
                it[template] = "VANILLA"
                it[gamemode] = "SURVIVAL"
                it[port] = 25580
                it[status] = "RUNNING"
                it[maxPlayers] = 10
                it[accessMode] = "PUBLIC"
                it[guestGamemode] = "SURVIVAL"
                it[createdAt] = now
            }
        }
        statsRepo = StatsRepository()
        playerRepo = PlayerRepository()
        logRepo = LogRepository()
        shopRepo = ShopRepository()
        rankRepo = RankRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                PlayerRanks,
                ServerMembers,
                Servers,
                BlockPlaceStats,
                PlaytimeStats,
                MobKillStats,
                BlockStats,
                Logs,
                EconomyTransactions,
                Players,
            )
        }
    }

    private fun ApplicationTestBuilder.setupApp() {
        install(ContentNegotiation) { json() }
        install(Authentication) {
            bearer("test-internal") {
                authenticate { credential ->
                    when {
                        credential.token == INTERNAL_TOKEN -> UserIdPrincipal("internal-service")
                        credential.token == DYNAMIC_TOKEN -> UserIdPrincipal("dynamic-server:mc-testserver")
                        credential.token == OTHER_DYNAMIC_TOKEN -> UserIdPrincipal("dynamic-server:mc-otherserver")
                        else -> null
                    }
                }
            }
        }
        routing {
            authenticate("test-internal") {
                route("/api/internal") {
                    statsRoutes(statsRepo, playerRepo, logRepo)
                    shopRoutes(shopRepo, playerRepo, logRepo)
                    playerRoutes(playerRepo, logRepo, rankRepo)
                    rankRoutes(rankRepo, playerRepo)
                    logRoutes(logRepo)
                    levelRoutes(statsRepo)
                    banRoutes(BanRepository(), playerRepo, MemberRepository())
                    memberRoutes(MemberRepository())
                }
            }
        }
    }

    // --- DynamicServer can access its own stats ---

    @Test
    fun `DynamicServerPrincipal can POST stats batch for own server`() =
        testApplication {
            setupApp()
            val request =
                BatchStatsRequest(
                    serverName = "mc-testserver",
                    entries =
                        listOf(
                            BatchStatsEntry(playerUuid = "player1", blocks = mapOf("minecraft:stone" to 1)),
                        ),
                )
            val response =
                client.post("/api/internal/stats/batch") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun `DynamicServerPrincipal cannot POST stats batch for other server`() =
        testApplication {
            setupApp()
            val request =
                BatchStatsRequest(
                    serverName = "mc-otherserver",
                    entries =
                        listOf(
                            BatchStatsEntry(playerUuid = "player1", blocks = mapOf("minecraft:stone" to 1)),
                        ),
                )
            val response =
                client.post("/api/internal/stats/batch") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    // --- DynamicServer can access player routes ---

    @Test
    fun `DynamicServerPrincipal can access player routes`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/internal/players/player1") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    // --- DynamicServer cannot access ban routes ---

    @Test
    fun `DynamicServerPrincipal cannot access ban routes`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/internal/bans/network/player1") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    // --- DynamicServer can access rank routes ---

    @Test
    fun `DynamicServerPrincipal can access rank routes`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/internal/players/player1/rank") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    // --- DynamicServer cannot access log routes ---

    @Test
    fun `DynamicServerPrincipal cannot access log routes`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/internal/logs") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    // --- DynamicServer cannot access level routes ---

    @Test
    fun `DynamicServerPrincipal cannot access level routes`() =
        testApplication {
            setupApp()
            val response =
                client.get("/api/internal/levels/player/player1") {
                    header("Authorization", "Bearer $DYNAMIC_TOKEN")
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    // --- InternalServicePrincipal has full access ---

    @Test
    fun `InternalServicePrincipal can access all routes`() =
        testApplication {
            setupApp()

            val statsRequest =
                BatchStatsRequest(
                    serverName = "mc-anyserver",
                    entries =
                        listOf(
                            BatchStatsEntry(playerUuid = "player1", blocks = mapOf("minecraft:stone" to 1)),
                        ),
                )
            val statsResponse =
                client.post("/api/internal/stats/batch") {
                    header("Authorization", "Bearer $INTERNAL_TOKEN")
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), statsRequest))
                }
            assertEquals(HttpStatusCode.OK, statsResponse.status)

            val playerResponse =
                client.get("/api/internal/players/player1") {
                    header("Authorization", "Bearer $INTERNAL_TOKEN")
                }
            assertEquals(HttpStatusCode.OK, playerResponse.status)

            val logResponse =
                client.get("/api/internal/logs") {
                    header("Authorization", "Bearer $INTERNAL_TOKEN")
                }
            assertEquals(HttpStatusCode.OK, logResponse.status)
        }

    // --- Unauthenticated request is rejected ---

    @Test
    fun `unauthenticated request is rejected`() =
        testApplication {
            setupApp()
            val response = client.get("/api/internal/players/player1")
            assertEquals(HttpStatusCode.Unauthorized, response.status)
        }
}
