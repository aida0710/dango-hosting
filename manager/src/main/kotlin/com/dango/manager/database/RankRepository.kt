package com.dango.manager.database

import com.dango.common.models.Rank
import com.dango.common.models.ServerStatus
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class RankRepository {
    private fun findRankRow(playerUuid: String) =
        PlayerRanks.selectAll().where { PlayerRanks.playerUuid eq playerUuid }.singleOrNull()

    private fun ensureRankRow(playerUuid: String) {
        if (findRankRow(playerUuid) == null) {
            PlayerRanks.insert {
                it[PlayerRanks.playerUuid] = playerUuid
                it[rank] = Rank.FREE.name
                it[maxServers] = Rank.FREE.maxServers
            }
        }
    }

    private fun queryMaxServers(playerUuid: String): Int =
        findRankRow(playerUuid)?.get(PlayerRanks.maxServers) ?: Rank.FREE.maxServers

    private fun queryOwnedServerCount(playerUuid: String): Int =
        Servers
            .selectAll()
            .where {
                (Servers.ownerUuid eq playerUuid) and (Servers.status neq ServerStatus.FAILED.name)
            }.count()
            .toInt()

    fun ensureRank(playerUuid: String) {
        ensureRankRow(playerUuid)
    }

    fun getRank(playerUuid: String): Rank {
        val row = findRankRow(playerUuid)
        return row?.let { Rank.valueOf(it[PlayerRanks.rank]) } ?: Rank.FREE
    }

    fun getMaxServers(playerUuid: String): Int = queryMaxServers(playerUuid)

    fun setRank(
        playerUuid: String,
        rank: Rank,
    ) {
        ensureRankRow(playerUuid)
        PlayerRanks.update({ PlayerRanks.playerUuid eq playerUuid }) {
            it[PlayerRanks.rank] = rank.name
            it[maxServers] = rank.maxServers
        }
    }

    fun countOwnedServers(playerUuid: String): Int = queryOwnedServerCount(playerUuid)

    fun canCreateServer(playerUuid: String): Boolean {
        val max = queryMaxServers(playerUuid)
        val current = queryOwnedServerCount(playerUuid)
        return current < max
    }
}
