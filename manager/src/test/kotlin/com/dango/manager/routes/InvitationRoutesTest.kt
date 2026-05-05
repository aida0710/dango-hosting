package com.dango.manager.routes

import com.dango.common.api.CreateInvitationRequest
import com.dango.common.api.InvitationListResponse
import com.dango.common.models.ServerRole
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
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*

private fun Application.invitationTestModule(
    invitationRepo: InvitationRepository,
    memberRepo: MemberRepository,
) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    routing {
        route("/api") {
            invitationRoutes(invitationRepo, memberRepo)
        }
    }
}

class InvitationRoutesTest {
    private lateinit var invitationRepo: InvitationRepository
    private lateinit var memberRepo: MemberRepository
    private lateinit var playerRepo: PlayerRepository

    companion object {
        private const val OWNER_UUID = "inv-owner-uuid"
        private const val MEMBER_UUID = "inv-member-uuid"
        private const val INVITEE_UUID = "inv-invitee-uuid"
        private const val SERVER_NAME = "inv-server"
    }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:invitation_routes_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(
                Players,
                Servers,
                ServerMembers,
                ServerInvitations,
                EconomyTransactions,
                PlayerMilestones,
            )
        }
        invitationRepo = InvitationRepository()
        memberRepo = MemberRepository()
        playerRepo = PlayerRepository()

        transaction {
            playerRepo.upsert(OWNER_UUID, "Owner")
            playerRepo.upsert(MEMBER_UUID, "Member")
            playerRepo.upsert(INVITEE_UUID, "Invitee")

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
            memberRepo.addMember(SERVER_NAME, MEMBER_UUID, ServerRole.MEMBER)
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(PlayerMilestones, EconomyTransactions, ServerInvitations, ServerMembers, Servers, Players)
        }
    }

    private fun ApplicationTestBuilder.configureTestApp() {
        application { invitationTestModule(invitationRepo, memberRepo) }
    }

    private fun ApplicationTestBuilder.jsonClient() =
        createClient {
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun `POST invitations で非OWNER非ADMINは403`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/invitations?inviter_uuid=$MEMBER_UUID") {
                    header("X-Player-UUID", MEMBER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(CreateInvitationRequest(inviteeUuid = INVITEE_UUID))
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `POST invitations でOWNERは201`() =
        testApplication {
            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/servers/$SERVER_NAME/invitations?inviter_uuid=$OWNER_UUID") {
                    header("X-Player-UUID", OWNER_UUID)
                    contentType(ContentType.Application.Json)
                    setBody(CreateInvitationRequest(inviteeUuid = INVITEE_UUID))
                }
            assertEquals(HttpStatusCode.Created, response.status)
        }

    @Test
    fun `POST accept で別プレイヤーは403`() =
        testApplication {
            val invitationId =
                transaction { invitationRepo.create(SERVER_NAME, OWNER_UUID, INVITEE_UUID, ServerRole.MEMBER) }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/invitations/$invitationId/accept") {
                    header("X-Player-UUID", MEMBER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `POST accept で招待されたプレイヤーは成功`() =
        testApplication {
            val invitationId =
                transaction { invitationRepo.create(SERVER_NAME, OWNER_UUID, INVITEE_UUID, ServerRole.MEMBER) }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/invitations/$invitationId/accept") {
                    header("X-Player-UUID", INVITEE_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.bodyAsText().contains("Invitation accepted"))
        }

    @Test
    fun `POST decline で別プレイヤーは403`() =
        testApplication {
            val invitationId =
                transaction { invitationRepo.create(SERVER_NAME, OWNER_UUID, INVITEE_UUID, ServerRole.MEMBER) }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/invitations/$invitationId/decline") {
                    header("X-Player-UUID", MEMBER_UUID)
                }
            assertEquals(HttpStatusCode.Forbidden, response.status)
        }

    @Test
    fun `POST decline で招待されたプレイヤーは成功`() =
        testApplication {
            val invitationId =
                transaction { invitationRepo.create(SERVER_NAME, OWNER_UUID, INVITEE_UUID, ServerRole.MEMBER) }

            configureTestApp()
            val client = jsonClient()

            val response =
                client.post("/api/invitations/$invitationId/decline") {
                    header("X-Player-UUID", INVITEE_UUID)
                }
            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.bodyAsText().contains("Invitation declined"))
        }

    @Test
    fun `GET invitations で招待一覧取得`() =
        testApplication {
            transaction { invitationRepo.create(SERVER_NAME, OWNER_UUID, INVITEE_UUID, ServerRole.MEMBER) }

            configureTestApp()
            val client = jsonClient()

            val response = client.get("/api/players/$INVITEE_UUID/invitations")
            if (response.status != HttpStatusCode.OK) {
                fail("Expected 200 OK but got ${response.status}: ${response.bodyAsText()}")
            }

            val body = response.body<InvitationListResponse>()
            assertEquals(1, body.invitations.size)
            assertEquals(SERVER_NAME, body.invitations[0].serverName)
            assertEquals(INVITEE_UUID, body.invitations[0].inviteeUuid)
        }
}
