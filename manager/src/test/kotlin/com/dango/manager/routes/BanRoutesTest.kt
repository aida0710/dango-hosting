package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.ServerRole
import com.dango.manager.database.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

private fun Application.banTestModule(
    banRepo: BanRepository,
    playerRepo: PlayerRepository,
    memberRepo: MemberRepository,
) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        route("/api") {
            route("/internal") {
                banRoutes(banRepo, playerRepo, memberRepo)
            }
            route("/public") {
                banRoutesPublic(banRepo)
            }
        }
    }
}

class BanRoutesTest {
    private lateinit var banRepo: BanRepository
    private lateinit var playerRepo: PlayerRepository
    private lateinit var memberRepo: MemberRepository

    companion object {
        private const val PLAYER_UUID = "ban-route-player-1"
        private const val PLAYER_NAME = "BanTestPlayer"
        private const val ADMIN_UUID = "ban-route-admin"
        private const val MEMBER_UUID = "ban-route-member"
        private const val MEMBER_NAME = "MemberPlayer"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:ban_routes_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, Servers, ServerMembers, NetworkBans, ServerBans)
        }
        banRepo = BanRepository()
        playerRepo = PlayerRepository()
        memberRepo = MemberRepository()
        transaction {
            playerRepo.upsert(PLAYER_UUID, PLAYER_NAME)
            playerRepo.upsert(MEMBER_UUID, MEMBER_NAME)
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(ServerBans, NetworkBans, ServerMembers, Servers, Players)
        }
    }

    private fun ApplicationTestBuilder.configureTestApp() {
        application { banTestModule(banRepo, playerRepo, memberRepo) }
    }

    private fun ApplicationTestBuilder.jsonClient() =
        createClient {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    // === Cycle 5: ネットワークBAN内部API ===

    @Test
    fun `POST bans-network でBANを作成できる`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/internal/bans/network") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        NetworkBanRequest(
                            playerUuid = PLAYER_UUID,
                            bannedBy = ADMIN_UUID,
                            reason = "テスト理由",
                        ),
                    )
                }
            assertEquals(HttpStatusCode.Created, response.status)
            val body = response.body<NetworkBanResponse>()
            assertEquals(PLAYER_UUID, body.playerUuid)
            assertEquals(PLAYER_NAME, body.playerName)
            assertEquals("テスト理由", body.reason)
            assertTrue(body.active)
        }

    @Test
    fun `POST bans-network で存在しないプレイヤーは404`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/internal/bans/network") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        NetworkBanRequest(
                            playerUuid = "non-existent-uuid",
                            bannedBy = ADMIN_UUID,
                            reason = "テスト理由",
                        ),
                    )
                }
            assertEquals(HttpStatusCode.NotFound, response.status)
        }

    @Test
    fun `GET bans-network-uuid でBAN状態を取得できる`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            // BANを作成
            client.post("/api/internal/bans/network") {
                contentType(ContentType.Application.Json)
                setBody(
                    NetworkBanRequest(
                        playerUuid = PLAYER_UUID,
                        bannedBy = ADMIN_UUID,
                        reason = "テスト理由",
                    ),
                )
            }

            val response = client.get("/api/internal/bans/network/$PLAYER_UUID")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<NetworkBanCheckResponse>()
            assertTrue(body.banned)
            assertEquals("テスト理由", body.reason)
        }

    @Test
    fun `DELETE bans-network-uuid でBAN解除できる`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            // BANを作成
            client.post("/api/internal/bans/network") {
                contentType(ContentType.Application.Json)
                setBody(
                    NetworkBanRequest(
                        playerUuid = PLAYER_UUID,
                        bannedBy = ADMIN_UUID,
                        reason = "テスト理由",
                    ),
                )
            }

            val deleteResponse = client.delete("/api/internal/bans/network/$PLAYER_UUID")
            assertEquals(HttpStatusCode.OK, deleteResponse.status)

            // BAN解除後は banned=false
            val checkResponse = client.get("/api/internal/bans/network/$PLAYER_UUID")
            val body = checkResponse.body<NetworkBanCheckResponse>()
            assertFalse(body.banned)
        }

    @Test
    fun `BANされていないプレイヤーはbannedがfalse`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response = client.get("/api/internal/bans/network/$PLAYER_UUID")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<NetworkBanCheckResponse>()
            assertFalse(body.banned)
        }

    // === Cycle 6: サーバーBAN内部API ===

    @Test
    fun `POST bans-servers-name でサーバーBANできる`() =
        testApplication {
            createTestServerWithOwner("test-server")
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/internal/bans/servers/test-server") {
                    header("X-Player-UUID", ADMIN_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(
                        ServerBanRequest(
                            playerUuid = PLAYER_UUID,
                            bannedBy = ADMIN_UUID,
                            reason = "サーバーBAN理由",
                        ),
                    )
                }
            assertEquals(HttpStatusCode.Created, response.status)
        }

    @Test
    fun `DELETE bans-servers-name-uuid でサーバーBAN解除できる`() =
        testApplication {
            createTestServerWithOwner("test-server")
            configureTestApp()
            val client = jsonClient()

            // サーバーBAN作成
            client.post("/api/internal/bans/servers/test-server") {
                header("X-Player-UUID", ADMIN_UUID)
                contentType(ContentType.Application.Json)
                setBody(
                    ServerBanRequest(
                        playerUuid = PLAYER_UUID,
                        bannedBy = ADMIN_UUID,
                        reason = "サーバーBAN理由",
                    ),
                )
            }

            val deleteResponse =
                client.delete("/api/internal/bans/servers/test-server/$PLAYER_UUID") {
                    header("X-Player-UUID", ADMIN_UUID)
                }
            assertEquals(HttpStatusCode.OK, deleteResponse.status)
        }

    @Test
    fun `GET bans-servers-name でBANリスト取得できる`() =
        testApplication {
            createTestServerWithOwner("test-server")
            configureTestApp()
            val client = jsonClient()

            // サーバーBAN作成
            client.post("/api/internal/bans/servers/test-server") {
                header("X-Player-UUID", ADMIN_UUID)
                contentType(ContentType.Application.Json)
                setBody(
                    ServerBanRequest(
                        playerUuid = PLAYER_UUID,
                        bannedBy = ADMIN_UUID,
                        reason = "サーバーBAN理由",
                    ),
                )
            }

            val response = client.get("/api/internal/bans/servers/test-server")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<ServerBanListResponse>()
            assertEquals(1, body.bans.size)
        }

    // === Cycle 7: 公開API ===

    @Test
    fun `GET public bans でネットワークBANリスト取得できる`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            // BANを作成
            transaction {
                banRepo.banPlayer(PLAYER_UUID, ADMIN_UUID, "公開リストテスト")
            }

            val response = client.get("/api/public/bans")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<NetworkBanListResponse>()
            assertEquals(1, body.bans.size)
        }

    @Test
    fun `GET public bans-servers-name でサーバーBANリスト取得できる`() =
        testApplication {
            createTestServer("test-server")
            configureTestApp()
            val client = jsonClient()

            // サーバーBANを作成
            transaction {
                banRepo.banFromServer("test-server", PLAYER_UUID, ADMIN_UUID, "公開サーバーBANリストテスト")
            }

            val response = client.get("/api/public/bans/servers/test-server")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<ServerBanListResponse>()
            assertEquals(1, body.bans.size)
        }

    // === 権限チェックテスト ===

    @Test
    fun `POST bans-servers で非OWNER非ADMINは403`() =
        testApplication {
            createTestServerWithMember("auth-ban-server")
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/internal/bans/servers/auth-ban-server") {
                    header("X-Player-UUID", MEMBER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(
                        ServerBanRequest(
                            playerUuid = PLAYER_UUID,
                            bannedBy = MEMBER_UUID,
                            reason = "テスト",
                        ),
                    )
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `DELETE bans-servers-uuid で非OWNER非ADMINは403`() =
        testApplication {
            createTestServerWithMember("auth-unban-server")
            // BANを作成（ADMIN_UUIDで）
            transaction {
                banRepo.banFromServer("auth-unban-server", PLAYER_UUID, ADMIN_UUID, "テスト")
            }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/internal/bans/servers/auth-unban-server/$PLAYER_UUID") {
                    header("X-Player-UUID", MEMBER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    private fun createTestServer(name: String) {
        transaction {
            Servers.insert {
                it[Servers.name] = name
                it[ownerUuid] = PLAYER_UUID
                it[template] = "VANILLA"
                it[gamemode] = "SURVIVAL"
                it[port] = 25580
                it[status] = "RUNNING"
                it[createdAt] =
                    kotlin.time.Clock.System
                        .now()
                it[accessMode] = "PUBLIC"
            }
        }
    }

    private fun createTestServerWithOwner(name: String) {
        transaction {
            playerRepo.upsert(ADMIN_UUID, "AdminPlayer")
        }
        createTestServer(name)
        transaction {
            memberRepo.addMember(name, ADMIN_UUID, ServerRole.OWNER)
        }
    }

    private fun createTestServerWithMember(name: String) {
        createTestServer(name)
        transaction {
            memberRepo.addMember(name, PLAYER_UUID, ServerRole.OWNER)
            memberRepo.addMember(name, MEMBER_UUID, ServerRole.MEMBER)
        }
    }
}
