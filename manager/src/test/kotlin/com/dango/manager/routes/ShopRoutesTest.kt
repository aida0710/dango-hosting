package com.dango.manager.routes

import com.dango.common.api.ShopItemListResponse
import com.dango.common.api.ShopTransactionRequest
import com.dango.common.api.ShopTransactionResponse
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

class ShopRoutesTest {
    private lateinit var shopRepo: ShopRepository
    private lateinit var playerRepo: PlayerRepository
    private lateinit var logRepo: LogRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_shop_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, EconomyTransactions, Logs)
        }
        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "buyer1"
                it[name] = "Buyer1"
                it[balance] = 5000
                it[createdAt] = now
                it[lastLogin] = now
            }
        }
        shopRepo = ShopRepository()
        playerRepo = PlayerRepository()
        logRepo = LogRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(Logs, EconomyTransactions, Players)
        }
    }

    @Test
    fun `GET items returns all shop items`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val response = client.get("/api/shop/items")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopItemListResponse.serializer(), response.bodyAsText())
            assertEquals(17, result.items.size)
        }

    @Test
    fun `POST buy succeeds with sufficient balance`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:bread", quantity = 2)
            val response =
                client.post("/api/shop/buy") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertTrue(result.success)
            assertEquals(4940L, result.newBalance) // 5000 - 30*2
        }

    @Test
    fun `POST buy fails with insufficient balance`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:diamond", quantity = 2)
            val response =
                client.post("/api/shop/buy") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
            assertEquals("このアイテムは購入できません", result.message)
        }

    @Test
    fun `POST sell succeeds`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:diamond", quantity = 3)
            val response =
                client.post("/api/shop/sell") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertTrue(result.success)
            assertEquals(5060L, result.newBalance) // 5000 + 20*3
        }

    @Test
    fun `POST buy で数量0は拒否される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:bread", quantity = 0)
            val response =
                client.post("/api/shop/buy") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
            assertEquals("数量は1〜10000の範囲で指定してください", result.message)
        }

    @Test
    fun `POST sell で数量10001は拒否される`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:bread", quantity = 10001)
            val response =
                client.post("/api/shop/sell") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
            assertEquals("数量は1〜10000の範囲で指定してください", result.message)
        }

    @Test
    fun `POST sell fails for non-sellable item`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { shopRoutes(shopRepo, playerRepo, logRepo) }
            }
            val request = ShopTransactionRequest(playerUuid = "buyer1", itemId = "minecraft:iron_pickaxe", quantity = 1)
            val response =
                client.post("/api/shop/sell") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ShopTransactionRequest.serializer(), request))
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(ShopTransactionResponse.serializer(), response.bodyAsText())
            assertFalse(result.success)
            assertEquals("このアイテムは売却できません", result.message)
        }
}
