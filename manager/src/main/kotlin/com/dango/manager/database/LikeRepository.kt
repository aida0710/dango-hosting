package com.dango.manager.database

import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.time.Clock

class LikeRepository {
    fun toggleLike(
        playerUuid: String,
        serverName: String,
    ): Boolean {
        val existing =
            ServerLikes
                .selectAll()
                .where { (ServerLikes.playerUuid eq playerUuid) and (ServerLikes.serverName eq serverName) }
                .singleOrNull()

        return if (existing != null) {
            ServerLikes.deleteWhere {
                (ServerLikes.playerUuid eq playerUuid) and (ServerLikes.serverName eq serverName)
            }
            false
        } else {
            ServerLikes.insert {
                it[ServerLikes.playerUuid] = playerUuid
                it[ServerLikes.serverName] = serverName
                it[createdAt] = Clock.System.now()
            }
            true
        }
    }

    fun getLikeCount(serverName: String): Long =
        ServerLikes
            .selectAll()
            .where { ServerLikes.serverName eq serverName }
            .count()

    fun isLikedBy(
        playerUuid: String,
        serverName: String,
    ): Boolean =
        ServerLikes
            .selectAll()
            .where { (ServerLikes.playerUuid eq playerUuid) and (ServerLikes.serverName eq serverName) }
            .any()

    fun getLikeCounts(serverNames: List<String>): Map<String, Long> {
        if (serverNames.isEmpty()) return emptyMap()
        return serverNames.associateWith { name ->
            ServerLikes
                .selectAll()
                .where { ServerLikes.serverName eq name }
                .count()
        }
    }
}
