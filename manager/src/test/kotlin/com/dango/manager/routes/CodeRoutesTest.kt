package com.dango.manager.routes

import com.dango.common.api.RedeemCodeResponse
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
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CodeRoutesTest {
    private val playerRepo = PlayerRepository()
    private val bonusCodeRepo = BonusCodeRepository(playerRepo)
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_code_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.drop(PlayerMilestones, CodeRedemptions, EconomyTransactions, Players)
            SchemaUtils.create(Players, EconomyTransactions, CodeRedemptions, PlayerMilestones)
        }
        transaction {
            playerRepo.upsert("uuid-1", "TestPlayer")
        }
    }

    @Test
    fun `POST codes redeem - 有効なコード`() =
        testApplication {
            install(ContentNegotiation) { json(json) }
            routing { codeRoutes(bonusCodeRepo) }
            val response =
                client.post("/codes/redeem") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"playerUuid":"uuid-1","code":"WELCOME2026"}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = json.decodeFromString(RedeemCodeResponse.serializer(), response.bodyAsText())
            assertTrue(body.success)
            assertTrue(body.currency > 0)
        }

    @Test
    fun `POST codes redeem - 無効なコード`() =
        testApplication {
            install(ContentNegotiation) { json(json) }
            routing { codeRoutes(bonusCodeRepo) }
            val response =
                client.post("/codes/redeem") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"playerUuid":"uuid-1","code":"INVALID"}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = json.decodeFromString(RedeemCodeResponse.serializer(), response.bodyAsText())
            assertFalse(body.success)
        }

    @Test
    fun `POST codes redeem - 重複引き換え`() =
        testApplication {
            install(ContentNegotiation) { json(json) }
            routing { codeRoutes(bonusCodeRepo) }
            client.post("/codes/redeem") {
                contentType(ContentType.Application.Json)
                setBody("""{"playerUuid":"uuid-1","code":"WELCOME2026"}""")
            }
            val response =
                client.post("/codes/redeem") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"playerUuid":"uuid-1","code":"WELCOME2026"}""")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = json.decodeFromString(RedeemCodeResponse.serializer(), response.bodyAsText())
            assertFalse(body.success)
        }
}
