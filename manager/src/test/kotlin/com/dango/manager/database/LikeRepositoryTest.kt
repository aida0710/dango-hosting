package com.dango.manager.database

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.*
import kotlin.time.Clock

class LikeRepositoryTest {
    private lateinit var likeRepo: LikeRepository

    @BeforeTest
    fun setup() {
        Database.connect("jdbc:h2:mem:like_test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        transaction {
            SchemaUtils.create(Players, Servers, ServerLikes)
        }
        likeRepo = LikeRepository()

        transaction {
            val now = Clock.System.now()
            Players.insert {
                it[uuid] = "player-1"
                it[name] = "Player1"
                it[createdAt] = now
                it[lastLogin] = now
            }
            Players.insert {
                it[uuid] = "player-2"
                it[name] = "Player2"
                it[createdAt] = now
                it[lastLogin] = now
            }
            Servers.insert {
                it[name] = "server-a"
                it[ownerUuid] = "player-1"
                it[template] = "VANILLA"
                it[gamemode] = "SURVIVAL"
                it[port] = 25566
                it[status] = "RUNNING"
                it[createdAt] = now
            }
            Servers.insert {
                it[name] = "server-b"
                it[ownerUuid] = "player-2"
                it[template] = "VANILLA"
                it[gamemode] = "SURVIVAL"
                it[port] = 25567
                it[status] = "RUNNING"
                it[createdAt] = now
            }
        }
    }

    @AfterTest
    fun teardown() {
        transaction {
            SchemaUtils.drop(ServerLikes, Servers, Players)
        }
    }

    @Test
    fun `toggleLikeでいいねを追加できる`() {
        val liked = transaction { likeRepo.toggleLike("player-1", "server-a") }
        assertTrue(liked)
    }

    @Test
    fun `toggleLikeで再度呼ぶと取り消しになる`() {
        transaction { likeRepo.toggleLike("player-1", "server-a") }
        val liked = transaction { likeRepo.toggleLike("player-1", "server-a") }
        assertFalse(liked)
    }

    @Test
    fun `getLikeCountでいいね数を取得できる`() {
        transaction {
            likeRepo.toggleLike("player-1", "server-a")
            likeRepo.toggleLike("player-2", "server-a")
        }
        val count = transaction { likeRepo.getLikeCount("server-a") }
        assertEquals(2L, count)
    }

    @Test
    fun `isLikedByでいいね済みか判定できる`() {
        transaction { likeRepo.toggleLike("player-1", "server-a") }
        assertTrue(transaction { likeRepo.isLikedBy("player-1", "server-a") })
        assertFalse(transaction { likeRepo.isLikedBy("player-2", "server-a") })
    }

    @Test
    fun `getLikeCountsでバッチ取得できる`() {
        transaction {
            likeRepo.toggleLike("player-1", "server-a")
            likeRepo.toggleLike("player-2", "server-a")
            likeRepo.toggleLike("player-1", "server-b")
        }
        val counts = transaction { likeRepo.getLikeCounts(listOf("server-a", "server-b")) }
        assertEquals(2L, counts["server-a"])
        assertEquals(1L, counts["server-b"])
    }

    @Test
    fun `getLikeCountsで空リストの場合は空マップを返す`() {
        val counts = transaction { likeRepo.getLikeCounts(emptyList()) }
        assertTrue(counts.isEmpty())
    }
}
