package com.dango.manager.routes

import com.dango.common.api.AddMemberRequest
import com.dango.common.api.MemberListResponse
import com.dango.common.api.UpdateMemberRequest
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
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private fun Application.memberTestModule(memberRepo: MemberRepository) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        route("/api") {
            memberRoutes(memberRepo)
        }
    }
}

class MemberRoutesTest {
    private lateinit var memberRepo: MemberRepository
    private lateinit var playerRepo: PlayerRepository

    companion object {
        private const val OWNER_UUID = "owner-uuid"
        private const val ADMIN_UUID = "admin-uuid"
        private const val MEMBER_UUID = "member-uuid"
        private const val NEW_PLAYER_UUID = "new-player-uuid"
        private const val SERVER_NAME = "test-server"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:member_routes_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, Servers, ServerMembers)
        }
        memberRepo = MemberRepository()
        playerRepo = PlayerRepository()

        transaction {
            playerRepo.upsert(OWNER_UUID, "Owner")
            playerRepo.upsert(ADMIN_UUID, "Admin")
            playerRepo.upsert(MEMBER_UUID, "Member")
            playerRepo.upsert(NEW_PLAYER_UUID, "NewPlayer")

            Servers.insert {
                it[name] = SERVER_NAME
                it[ownerUuid] = OWNER_UUID
                it[template] = "VANILLA"
                it[gamemode] = "SURVIVAL"
                it[port] = 25580
                it[status] = "RUNNING"
                it[createdAt] =
                    kotlin.time.Clock.System
                        .now()
                it[accessMode] = "PRIVATE"
            }

            memberRepo.addMember(SERVER_NAME, OWNER_UUID, ServerRole.OWNER)
            memberRepo.addMember(SERVER_NAME, ADMIN_UUID, ServerRole.ADMIN)
            memberRepo.addMember(SERVER_NAME, MEMBER_UUID, ServerRole.MEMBER)
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(ServerMembers, Servers, Players)
        }
    }

    private fun ApplicationTestBuilder.configureTestApp() {
        application { memberTestModule(memberRepo) }
    }

    private fun ApplicationTestBuilder.jsonClient() =
        createClient {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun `GET members でメンバー一覧取得`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response = client.get("/api/servers/$SERVER_NAME/members")
            assertEquals(HttpStatusCode.OK, response.status)

            val body = response.body<MemberListResponse>()
            assertEquals(3, body.members.size)
        }

    @Test
    fun `POST members で非OWNER非ADMINは403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", MEMBER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.MEMBER))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `POST members でOWNERは201`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.MEMBER))
                }
            assertEquals(HttpStatusCode.Created, response.status)
        }

    @Test
    fun `DELETE members で非OWNER非ADMINは403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/servers/$SERVER_NAME/members/$MEMBER_UUID") {
                    header("X-Player-UUID", MEMBER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    // === 権限昇格防止テスト（POST） ===

    @Test
    fun `ADMINがOWNERロールでメンバー追加すると403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", ADMIN_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.OWNER))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `ADMINがADMINロールでメンバー追加すると403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", ADMIN_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.ADMIN))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `ADMINがMEMBERロールでメンバー追加すると201`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", ADMIN_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.MEMBER))
                }
            assertEquals(HttpStatusCode.Created, response.status)
        }

    @Test
    fun `OWNERがOWNERロールでメンバー追加すると403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.OWNER))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `OWNERがADMINロールでメンバー追加すると201`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/members") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(AddMemberRequest(playerUuid = NEW_PLAYER_UUID, role = ServerRole.ADMIN))
                }
            assertEquals(HttpStatusCode.Created, response.status)
        }

    // === 権限昇格防止テスト（DELETE） ===

    @Test
    fun `ADMINがOWNERを削除すると403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/servers/$SERVER_NAME/members/$OWNER_UUID") {
                    header("X-Player-UUID", ADMIN_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `ADMINがADMINを削除すると403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            // 別のADMINを追加
            val otherAdminUuid = "other-admin-uuid"
            transaction {
                playerRepo.upsert(otherAdminUuid, "OtherAdmin")
                memberRepo.addMember(SERVER_NAME, otherAdminUuid, ServerRole.ADMIN)
            }

            val response =
                client.delete("/api/servers/$SERVER_NAME/members/$otherAdminUuid") {
                    header("X-Player-UUID", ADMIN_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `ADMINがMEMBERを削除すると200`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/servers/$SERVER_NAME/members/$MEMBER_UUID") {
                    header("X-Player-UUID", ADMIN_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun `OWNERがADMINを削除すると200`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.delete("/api/servers/$SERVER_NAME/members/$ADMIN_UUID") {
                    header("X-Player-UUID", OWNER_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
        }

    // === 権限昇格防止テスト（PUT） ===

    @Test
    fun `PUTでOWNERロールへの変更は403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.put("/api/servers/$SERVER_NAME/members/$MEMBER_UUID") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(UpdateMemberRequest(role = ServerRole.OWNER))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `PUT members で非OWNERは403、OWNERは成功`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            // ADMINが試みる → 403
            val forbiddenResponse =
                client.put("/api/servers/$SERVER_NAME/members/$MEMBER_UUID") {
                    header("X-Player-UUID", ADMIN_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(UpdateMemberRequest(role = ServerRole.ADMIN))
                }
            assertEquals(HttpStatusCode.Forbidden, forbiddenResponse.status)

            // OWNERが試みる → 200
            val successResponse =
                client.put("/api/servers/$SERVER_NAME/members/$MEMBER_UUID") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(UpdateMemberRequest(role = ServerRole.ADMIN))
                }
            assertEquals(HttpStatusCode.OK, successResponse.status)
        }
}
