package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.*
import com.dango.manager.database.*
import com.dango.manager.docker.DockerService
import com.dango.manager.docker.ServerConfig
import com.dango.manager.scheduler.DynamicServerHealthChecker
import com.dango.manager.scheduler.StaticServerHealthChecker
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

private fun Application.testModule(
    serverRepo: ServerRepository,
    dockerService: DockerService,
    logRepo: LogRepository,
    memberRepo: MemberRepository,
    rankRepo: RankRepository,
    healthChecker: StaticServerHealthChecker,
    banRepo: BanRepository = BanRepository(),
) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        route("/api") {
            serverRoutes(serverRepo, dockerService, logRepo, memberRepo, rankRepo, healthChecker, banRepo)
        }
    }
}

class ServerRoutesTest {
    private lateinit var serverRepo: ServerRepository
    private lateinit var logRepo: LogRepository
    private lateinit var playerRepo: PlayerRepository
    private lateinit var memberRepo: MemberRepository
    private lateinit var rankRepo: RankRepository
    private lateinit var banRepo: BanRepository
    private lateinit var dockerService: DockerService
    private lateinit var healthChecker: StaticServerHealthChecker

    companion object {
        private const val TEST_OWNER_UUID = "test-uuid-1"
        private const val TEST_PLAYER_NAME = "TestPlayer"
        private const val TEST_BANNED_UUID = "test-banned-uuid"
        private const val TEST_BANNED_NAME = "BannedPlayer"
        private const val NON_OWNER_UUID = "non-owner-uuid"
        private const val NON_OWNER_NAME = "NonOwner"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:routes_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                Servers,
                StaticServers,
                Logs,
                EconomyTransactions,
                ServerMembers,
                PlayerRanks,
                NetworkBans,
                ServerBans,
                ServerLikes,
            )
        }
        serverRepo = ServerRepository()
        logRepo = LogRepository()
        playerRepo = PlayerRepository()
        memberRepo = MemberRepository()
        rankRepo = RankRepository()
        banRepo = BanRepository()
        transaction {
            playerRepo.upsert(TEST_OWNER_UUID, TEST_PLAYER_NAME)
            playerRepo.upsert(TEST_BANNED_UUID, TEST_BANNED_NAME)
            playerRepo.upsert(NON_OWNER_UUID, NON_OWNER_NAME)
        }

        dockerService = mockk<DockerService>()
        healthChecker = StaticServerHealthChecker(serverRepo)
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(
                ServerLikes,
                ServerBans,
                NetworkBans,
                PlayerRanks,
                ServerMembers,
                EconomyTransactions,
                Logs,
                Servers,
                StaticServers,
                Players,
            )
        }
    }

    private fun ApplicationTestBuilder.configureTestApp() {
        application {
            testModule(serverRepo, dockerService, logRepo, memberRepo, rankRepo, healthChecker, banRepo)
        }
    }

    private fun ApplicationTestBuilder.jsonClient() =
        createClient {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun `GET servers returns empty list initially`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response = client.get("/api/servers")
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<ServerListResponse>()
            assertTrue(body.servers.isEmpty(), "Expected empty server list initially")
        }

    @Test
    fun `POST servers creates a server with mocked Docker`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            configureTestApp()
            val client = jsonClient()

            val request =
                CreateServerRequest(
                    name = "test-server",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                    maxPlayers = 20,
                )

            val response =
                client.post("/api/servers") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }

            assertEquals(HttpStatusCode.Created, response.status)

            val created = response.body<ServerResponse>()
            assertEquals("test-server", created.name)
            assertEquals(TEST_OWNER_UUID, created.ownerUuid)
            assertEquals(ServerTemplate.VANILLA, created.template)
            assertEquals(GameMode.SURVIVAL, created.gamemode)
            assertEquals(ServerStatus.RUNNING, created.status)
            assertEquals(20, created.maxPlayers)
            assertTrue(created.port in 25580..25629)

            verify { dockerService.createAndStart(any<ServerConfig>()) }
        }

    @Test
    fun `サーバーBANされたプレイヤーはアクセス拒否される`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            configureTestApp()
            val client = jsonClient()

            // パブリックサーバーを作成
            val createRequest =
                CreateServerRequest(
                    name = "test-ban-server",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                )
            client.post("/api/servers") {
                contentType(ContentType.Application.Json)
                setBody(createRequest)
            }

            // 設定をPUBLICに変更
            transaction {
                serverRepo.updateSettings("test-ban-server", ServerSettingsRequest(accessMode = AccessMode.PUBLIC))
            }

            // 通常はアクセス可
            val normalAccess = client.get("/api/servers/test-ban-server/access?player_uuid=$TEST_BANNED_UUID")
            assertEquals(HttpStatusCode.OK, normalAccess.status)
            val normalBody = normalAccess.body<AccessCheckResponse>()
            assertTrue(normalBody.allowed)

            // サーバーBANを適用
            transaction {
                banRepo.banFromServer("test-ban-server", TEST_BANNED_UUID, TEST_OWNER_UUID, "テストBAN")
            }

            // BANされたプレイヤーはアクセス拒否
            val bannedAccess = client.get("/api/servers/test-ban-server/access?player_uuid=$TEST_BANNED_UUID")
            assertEquals(HttpStatusCode.OK, bannedAccess.status)
            val bannedBody = bannedAccess.body<AccessCheckResponse>()
            assertFalse(bannedBody.allowed)
        }

    @Test
    fun `GET servers returns created server after POST`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            configureTestApp()
            val client = jsonClient()

            // まず空であることを確認
            val emptyResponse = client.get("/api/servers")
            assertEquals(HttpStatusCode.OK, emptyResponse.status)
            val emptyBody = emptyResponse.body<ServerListResponse>()
            assertTrue(emptyBody.servers.isEmpty(), "Expected empty list before creating a server")

            // サーバーを作成
            val request =
                CreateServerRequest(
                    name = "my-survival",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                )
            val createResponse =
                client.post("/api/servers") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            assertEquals(HttpStatusCode.Created, createResponse.status)

            // GETで作成したサーバーが返されることを確認
            val listResponse = client.get("/api/servers")
            assertEquals(HttpStatusCode.OK, listResponse.status)

            val listBody = listResponse.body<ServerListResponse>()
            assertEquals(1, listBody.servers.size, "Expected exactly one server after creation")

            val server = listBody.servers.first()
            assertEquals("my-survival", server.name)
            assertEquals(TEST_OWNER_UUID, server.ownerUuid)
            assertEquals(ServerTemplate.VANILLA, server.template)
            assertEquals(GameMode.SURVIVAL, server.gamemode)
            assertEquals(ServerStatus.RUNNING, server.status)
            assertEquals(10, server.maxPlayers)
            assertTrue(server.port in 25580..25629)
        }

    /** サーバーを作成しnon-ownerをMEMBERとして追加するヘルパー */
    private fun createServerWithMember(serverName: String) {
        every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"
        transaction {
            serverRepo.create(
                name = serverName,
                ownerUuid = TEST_OWNER_UUID,
                template = ServerTemplate.VANILLA,
                gamemode = GameMode.SURVIVAL,
            )
            serverRepo.updateStatus(serverName, ServerStatus.RUNNING, "mock-container-id")
            memberRepo.addMember(serverName, TEST_OWNER_UUID, ServerRole.OWNER)
            memberRepo.addMember(serverName, NON_OWNER_UUID, ServerRole.MEMBER)
        }
    }

    @Test
    fun `POST stop で非OWNERは403`() =
        testApplication {
            createServerWithMember("auth-stop-server")
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/auth-stop-server/stop") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `POST start でallowGuestStart有効時は非OWNERも起動可能`() =
        testApplication {
            createServerWithMember("auth-start-server")
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/auth-start-server/start") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun `POST start でallowGuestStart無効時もMEMBERは起動可能`() =
        testApplication {
            createServerWithMember("auth-start-member")
            transaction {
                serverRepo.updateSettings("auth-start-member", ServerSettingsRequest(allowGuestStart = false))
            }
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/auth-start-member/start") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun `POST start でallowGuestStart無効時は非メンバーは403`() =
        testApplication {
            createServerWithMember("auth-start-ng")
            transaction {
                serverRepo.updateSettings("auth-start-ng", ServerSettingsRequest(allowGuestStart = false))
            }
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/auth-start-ng/start") {
                    header("X-Player-UUID", "unknown-uuid")
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `DELETE servers で非OWNERは403`() =
        testApplication {
            createServerWithMember("auth-delete-server")
            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/servers/auth-delete-server") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `PUT settings で難易度をHARDに変更できる`() =
        testApplication {
            createServerWithMember("difficulty-server")
            configureTestApp()
            val client = jsonClient()

            // OWNERがHARDに変更
            val response =
                client.put("/api/servers/difficulty-server/settings") {
                    header("X-Player-UUID", TEST_OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(ServerSettingsRequest(difficulty = Difficulty.HARD))
                }
            assertEquals(HttpStatusCode.OK, response.status)

            val updated = response.body<ServerResponse>()
            assertEquals(Difficulty.HARD, updated.difficulty)
        }

    @Test
    fun `サーバー作成時のデフォルト難易度はNORMAL`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            configureTestApp()
            val client = jsonClient()

            val request =
                CreateServerRequest(
                    name = "default-difficulty",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                )
            val response =
                client.post("/api/servers") {
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
            assertEquals(HttpStatusCode.Created, response.status)

            val created = response.body<ServerResponse>()
            assertEquals(Difficulty.NORMAL, created.difficulty)
        }

    @Test
    fun `GET servers playerCountがDynamicServerHealthCheckerから取得される`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            val dynamicHealthChecker =
                DynamicServerHealthChecker(
                    serverRepo = serverRepo,
                    pingFn = { _, _, _ ->
                        com.dango.manager.util
                            .MinecraftPingResult(onlinePlayers = 7, maxPlayers = 20)
                    },
                )

            application {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
                routing {
                    route("/api/public") {
                        serverRoutesPublic(
                            serverRepo,
                            memberRepo,
                            healthChecker,
                            dynamicHealthChecker = dynamicHealthChecker,
                        )
                    }
                }
            }
            val client = jsonClient()

            // サーバーを作成してRUNNINGにする
            transaction {
                serverRepo.create(
                    name = "player-count-test",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                )
                serverRepo.updateStatus("player-count-test", ServerStatus.RUNNING, "mock-container-id")
            }

            // DynamicServerHealthCheckerにcacheさせる
            dynamicHealthChecker.checkNow()

            val response = client.get("/api/public/servers")
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<ServerListResponse>()
            assertEquals(1, body.servers.size)
            assertEquals(7, body.servers.first().playerCount)
        }

    @Test
    fun `GET servers internal APIでもplayerCountが返される`() =
        testApplication {
            every { dockerService.createAndStart(any<ServerConfig>()) } returns "mock-container-id"

            val dynamicHealthChecker =
                DynamicServerHealthChecker(
                    serverRepo = serverRepo,
                    pingFn = { _, _, _ ->
                        com.dango.manager.util
                            .MinecraftPingResult(onlinePlayers = 3, maxPlayers = 20)
                    },
                )

            application {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
                routing {
                    route("/api") {
                        serverRoutes(
                            serverRepo,
                            dockerService,
                            logRepo,
                            memberRepo,
                            rankRepo,
                            healthChecker,
                            banRepo,
                            dynamicHealthChecker = dynamicHealthChecker,
                        )
                    }
                }
            }
            val client = jsonClient()

            transaction {
                serverRepo.create(
                    name = "internal-pc-test",
                    ownerUuid = TEST_OWNER_UUID,
                    template = ServerTemplate.VANILLA,
                    gamemode = GameMode.SURVIVAL,
                )
                serverRepo.updateStatus("internal-pc-test", ServerStatus.RUNNING, "mock-container-id")
            }

            dynamicHealthChecker.checkNow()

            val response = client.get("/api/servers")
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<ServerListResponse>()
            assertEquals(1, body.servers.size)
            assertEquals(3, body.servers.first().playerCount)
        }

    @Test
    fun `PUT settings でMEMBERは403、ADMINは成功`() =
        testApplication {
            createServerWithMember("auth-settings-server")
            configureTestApp()
            val client = jsonClient()

            // MEMBERは403
            val forbiddenResponse =
                client.put("/api/servers/auth-settings-server/settings") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(ServerSettingsRequest(accessMode = AccessMode.PUBLIC))
                }
            assertEquals(HttpStatusCode.Forbidden, forbiddenResponse.status)

            // ADMINに昇格
            transaction {
                memberRepo.updateRole("auth-settings-server", NON_OWNER_UUID, ServerRole.ADMIN)
            }

            // ADMINは200
            val successResponse =
                client.put("/api/servers/auth-settings-server/settings") {
                    header("X-Player-UUID", NON_OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(ServerSettingsRequest(accessMode = AccessMode.PUBLIC))
                }
            assertEquals(HttpStatusCode.OK, successResponse.status)
        }
}
