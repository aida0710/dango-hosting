package com.dango.manager.routes

import com.dango.common.api.TransactionHistoryResponse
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

class PlayerRoutesTest {
    private lateinit var playerRepo: PlayerRepository
    private lateinit var logRepo: LogRepository
    private lateinit var rankRepo: RankRepository
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:test_player_routes;DB_CLOSE_DELAY=-1;", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, EconomyTransactions, Logs, PlayerRanks)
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
        }
        playerRepo = PlayerRepository()
        logRepo = LogRepository()
        rankRepo = RankRepository()
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(PlayerRanks, Logs, EconomyTransactions, Players)
        }
    }

    @Test
    fun `GET transactions returns transaction history`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { playerRoutes(playerRepo, logRepo, rankRepo) }
            }

            transaction {
                playerRepo.updateBalance("player1", 100, "報酬1", "server1")
                playerRepo.updateBalance("player1", -50, "購入", "server1")
            }

            val response = client.get("/api/players/player1/transactions")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransactionHistoryResponse.serializer(), response.bodyAsText())
            assertEquals(2, result.transactions.size)
            // 最新順
            assertEquals(-50L, result.transactions[0].amount)
            assertEquals(100L, result.transactions[1].amount)
        }

    @Test
    fun `GET transactions respects limit parameter`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { playerRoutes(playerRepo, logRepo, rankRepo) }
            }

            transaction {
                repeat(5) { i ->
                    playerRepo.updateBalance("player1", 100, "報酬$i")
                }
            }

            val response = client.get("/api/players/player1/transactions?limit=3")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransactionHistoryResponse.serializer(), response.bodyAsText())
            assertEquals(3, result.transactions.size)
        }

    @Test
    fun `GET transactions returns empty for unknown player`() =
        testApplication {
            install(ContentNegotiation) { json() }
            routing {
                route("/api") { playerRoutes(playerRepo, logRepo, rankRepo) }
            }

            val response = client.get("/api/players/unknown-uuid/transactions")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = json.decodeFromString(TransactionHistoryResponse.serializer(), response.bodyAsText())
            assertTrue(result.transactions.isEmpty())
        }
}
