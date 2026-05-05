package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.api.MilestoneType
import com.dango.common.models.GameMode
import com.dango.common.models.ServerTemplate
import com.dango.manager.database.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

class StatsRoutesTest {
    private lateinit var statsRepo: StatsRepository
    private lateinit var playerRepo: PlayerRepository
    private lateinit var logRepo: LogRepository
    private lateinit var serverRepo: ServerRepository
    private lateinit var milestoneRepo: MilestoneRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_stats_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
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
                PlayerMilestones,
            )
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "player1"
                it[name] = "Player1"
                it[balance] = 0
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        statsRepo = StatsRepository()
        playerRepo = PlayerRepository()
        logRepo = LogRepository()
        serverRepo = ServerRepository()
        milestoneRepo = MilestoneRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                PlayerMilestones,
                BlockPlaceStats,
                PlaytimeStats,
                MobKillStats,
                BlockStats,
                Logs,
                EconomyTransactions,
                Players,
                Servers,
            )
        }
    }

    @Test
    fun `POST batch stats returns rewards`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = mapOf("minecraft:diamond_ore" to 2),
                                mobKills = mapOf("minecraft:zombie" to 3),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            val result = json.decodeFromString(BatchStatsResponse.serializer(), response.bodyAsText())
            assertEquals(1, result.rewards.size)
            assertEquals("player1", result.rewards[0].playerUuid)
            // レベルアップ: 討伐者Lv2 (+200) = 200（採掘/討伐直接報酬は撤廃済み）
            assertEquals(200L, result.rewards[0].amount)
        }

    @Test
    fun `POST playtime updates time`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo)
                }
            }

            val request =
                PlaytimeUpdateRequest(
                    playerUuid = "player1",
                    serverName = "test-server",
                    seconds = 300,
                )

            val response =
                client.post("/api/stats/playtime") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(PlaytimeUpdateRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun `POST batch stats updates server lastActive`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo)
                }
            }

            // サーバーを作成し、lastActiveを15分前に設定（AutoStopの閾値超え）
            val fifteenMinutesAgo = Clock.System.now() - 15.minutes
            transaction {
                serverRepo.create("test-server", "player1", ServerTemplate.VANILLA, GameMode.SURVIVAL)
                Servers.update({ Servers.name eq "test-server" }) { stmt ->
                    stmt[lastActive] = fifteenMinutesAgo
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = mapOf("minecraft:stone" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            // lastActiveが更新されていることを確認
            val server = transaction { serverRepo.findByName("test-server") }
            assertNotNull(server)
            val lastActive = server[Servers.lastActive]
            assertNotNull(lastActive)
            assertTrue(lastActive > fifteenMinutesAgo, "lastActive should be updated to a recent time")
        }

    @Test
    fun `GET player stats returns aggregated data`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo)
                }
            }

            transaction {
                statsRepo.addBlockStats("player1", "s1", mapOf("minecraft:diamond_ore" to 5))
                statsRepo.addMobKillStats("player1", "s1", mapOf("minecraft:zombie" to 3))
                statsRepo.addPlaytime("player1", "s1", 600)
            }

            val response = client.get("/api/stats/player/player1")
            assertEquals(HttpStatusCode.OK, response.status)

            val result = json.decodeFromString(PlayerStatsResponse.serializer(), response.bodyAsText())
            assertEquals(5L, result.blocks["minecraft:diamond_ore"])
            assertEquals(3L, result.mobKills["minecraft:zombie"])
            assertEquals(600L, result.playtimeSeconds)
        }

    @Test
    fun `POST batch stats でウィザー討伐マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = emptyMap(),
                                mobKills = mapOf("minecraft:wither" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            // マイルストーンが達成されていることを確認
            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.KILL_WITHER))
            }
        }

    @Test
    fun `POST batch stats でエンダードラゴン討伐マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = emptyMap(),
                                mobKills = mapOf("minecraft:ender_dragon" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.KILL_ENDER_DRAGON))
            }
        }

    @Test
    fun `POST batch stats でボス討伐マイルストーンは重複達成しない`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            // 事前に達成済み
            transaction { milestoneRepo.achieve("player1", MilestoneType.KILL_WITHER) }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = emptyMap(),
                                mobKills = mapOf("minecraft:wither" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            // 残高が増えていないことを確認（事前達成済みなので報酬なし）
            transaction {
                assertEquals(0L, playerRepo.getBalance("player1"))
            }
        }

    @Test
    fun `POST batch stats でエルダーガーディアン討伐マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = emptyMap(),
                                mobKills = mapOf("minecraft:elder_guardian" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.KILL_ELDER_GUARDIAN))
            }
        }

    @Test
    fun `POST batch stats でウォーデン討伐マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = emptyMap(),
                                mobKills = mapOf("minecraft:warden" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.KILL_WARDEN))
            }
        }

    @Test
    fun `POST batch stats でダイヤモンド採掘マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = mapOf("minecraft:diamond_ore" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.MINE_DIAMOND))
            }
        }

    @Test
    fun `POST batch stats で古代の残骸採掘マイルストーンが達成される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") {
                    statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                }
            }

            val request =
                BatchStatsRequest(
                    serverName = "test-server",
                    entries =
                        listOf(
                            BatchStatsEntry(
                                playerUuid = "player1",
                                blocks = mapOf("minecraft:ancient_debris" to 1),
                            ),
                        ),
                )

            val response =
                client.post("/api/stats/batch") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(BatchStatsRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            transaction {
                assertTrue(milestoneRepo.isAchieved("player1", MilestoneType.MINE_ANCIENT_DEBRIS))
            }
        }
}
