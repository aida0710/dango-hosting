package com.dango.manager.database

import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

class StatsRepository {
    fun addBlockStats(
        playerUuid: String,
        serverName: String,
        blocks: Map<String, Int>,
    ) {
        for ((blockId, amount) in blocks) {
            BlockStats.upsert(
                BlockStats.playerUuid,
                BlockStats.serverName,
                BlockStats.blockId,
                onUpdate = {
                    it[BlockStats.count] = BlockStats.count + insertValue(BlockStats.count)
                },
            ) {
                it[BlockStats.playerUuid] = playerUuid
                it[BlockStats.serverName] = serverName
                it[BlockStats.blockId] = blockId
                it[BlockStats.count] = amount.toLong()
            }
        }
    }

    fun addMobKillStats(
        playerUuid: String,
        serverName: String,
        mobKills: Map<String, Int>,
    ) {
        for ((mobType, amount) in mobKills) {
            MobKillStats.upsert(
                MobKillStats.playerUuid,
                MobKillStats.serverName,
                MobKillStats.mobType,
                onUpdate = {
                    it[MobKillStats.count] = MobKillStats.count + insertValue(MobKillStats.count)
                },
            ) {
                it[MobKillStats.playerUuid] = playerUuid
                it[MobKillStats.serverName] = serverName
                it[MobKillStats.mobType] = mobType
                it[MobKillStats.count] = amount.toLong()
            }
        }
    }

    fun addPlaytime(
        playerUuid: String,
        serverName: String,
        seconds: Long,
    ) {
        PlaytimeStats.upsert(
            PlaytimeStats.playerUuid,
            PlaytimeStats.serverName,
            onUpdate = {
                it[PlaytimeStats.totalSeconds] = PlaytimeStats.totalSeconds + insertValue(PlaytimeStats.totalSeconds)
            },
        ) {
            it[PlaytimeStats.playerUuid] = playerUuid
            it[PlaytimeStats.serverName] = serverName
            it[PlaytimeStats.totalSeconds] = seconds
        }
    }

    fun addBlockPlaceStats(
        playerUuid: String,
        serverName: String,
        blocks: Map<String, Int>,
    ) {
        for ((blockId, amount) in blocks) {
            BlockPlaceStats.upsert(
                BlockPlaceStats.playerUuid,
                BlockPlaceStats.serverName,
                BlockPlaceStats.blockId,
                onUpdate = {
                    it[BlockPlaceStats.count] = BlockPlaceStats.count + insertValue(BlockPlaceStats.count)
                },
            ) {
                it[BlockPlaceStats.playerUuid] = playerUuid
                it[BlockPlaceStats.serverName] = serverName
                it[BlockPlaceStats.blockId] = blockId
                it[BlockPlaceStats.count] = amount.toLong()
            }
        }
    }

    fun getBlockStats(playerUuid: String): Map<String, Long> =
        BlockStats
            .selectAll()
            .where { BlockStats.playerUuid eq playerUuid }
            .associate { it[BlockStats.blockId] to it[BlockStats.count] }

    fun getMobKillStats(playerUuid: String): Map<String, Long> =
        MobKillStats
            .selectAll()
            .where { MobKillStats.playerUuid eq playerUuid }
            .associate { it[MobKillStats.mobType] to it[MobKillStats.count] }

    fun getPlaytimeByServer(playerUuid: String): Map<String, Long> =
        PlaytimeStats
            .selectAll()
            .where { PlaytimeStats.playerUuid eq playerUuid }
            .associate { it[PlaytimeStats.serverName] to it[PlaytimeStats.totalSeconds] }

    fun getBlockPlaceStats(playerUuid: String): Map<String, Long> =
        BlockPlaceStats
            .selectAll()
            .where { BlockPlaceStats.playerUuid eq playerUuid }
            .associate { it[BlockPlaceStats.blockId] to it[BlockPlaceStats.count] }

    fun getTotalBlockPlaces(playerUuid: String): Long {
        val sumCol = BlockPlaceStats.count.sum()
        return BlockPlaceStats
            .select(sumCol)
            .where { BlockPlaceStats.playerUuid eq playerUuid }
            .singleOrNull()
            ?.get(sumCol) ?: 0L
    }

    fun getTotalBlocks(playerUuid: String): Long {
        val sumCol = BlockStats.count.sum()
        return BlockStats
            .select(sumCol)
            .where { BlockStats.playerUuid eq playerUuid }
            .singleOrNull()
            ?.get(sumCol) ?: 0L
    }

    fun getTotalMobKills(playerUuid: String): Long {
        val sumCol = MobKillStats.count.sum()
        return MobKillStats
            .select(sumCol)
            .where { MobKillStats.playerUuid eq playerUuid }
            .singleOrNull()
            ?.get(sumCol) ?: 0L
    }

    fun getTotalTransactions(playerUuid: String): Long =
        EconomyTransactions
            .selectAll()
            .where { EconomyTransactions.playerUuid eq playerUuid }
            .count()

    fun getTotalPlaytime(playerUuid: String): Long {
        val sumCol = PlaytimeStats.totalSeconds.sum()
        return PlaytimeStats
            .select(sumCol)
            .where { PlaytimeStats.playerUuid eq playerUuid }
            .singleOrNull()
            ?.get(sumCol) ?: 0L
    }

    // リーダーボードクエリ
    fun getTopBlockMiners(limit: Int = 10): List<Pair<String, Long>> {
        val sumCol = BlockStats.count.sum()
        return BlockStats
            .select(BlockStats.playerUuid, sumCol)
            .groupBy(BlockStats.playerUuid)
            .orderBy(sumCol to SortOrder.DESC)
            .limit(limit)
            .map { it[BlockStats.playerUuid] to (it[sumCol] ?: 0L) }
    }

    fun getTopMobKillers(limit: Int = 10): List<Pair<String, Long>> {
        val sumCol = MobKillStats.count.sum()
        return MobKillStats
            .select(MobKillStats.playerUuid, sumCol)
            .groupBy(MobKillStats.playerUuid)
            .orderBy(sumCol to SortOrder.DESC)
            .limit(limit)
            .map { it[MobKillStats.playerUuid] to (it[sumCol] ?: 0L) }
    }

    fun getTopBuilders(limit: Int = 10): List<Pair<String, Long>> {
        val sumCol = BlockPlaceStats.count.sum()
        return BlockPlaceStats
            .select(BlockPlaceStats.playerUuid, sumCol)
            .groupBy(BlockPlaceStats.playerUuid)
            .orderBy(sumCol to SortOrder.DESC)
            .limit(limit)
            .map { it[BlockPlaceStats.playerUuid] to (it[sumCol] ?: 0L) }
    }

    fun getTopCitizens(limit: Int = 10): List<Pair<String, Long>> {
        val sumCol = PlaytimeStats.totalSeconds.sum()
        return PlaytimeStats
            .select(PlaytimeStats.playerUuid, sumCol)
            .groupBy(PlaytimeStats.playerUuid)
            .orderBy(sumCol to SortOrder.DESC)
            .limit(limit)
            .map { it[PlaytimeStats.playerUuid] to (it[sumCol] ?: 0L) }
    }

    fun getTopMerchants(limit: Int = 10): List<Pair<String, Long>> {
        val countCol = EconomyTransactions.id.count()
        return EconomyTransactions
            .select(EconomyTransactions.playerUuid, countCol)
            .groupBy(EconomyTransactions.playerUuid)
            .orderBy(countCol to SortOrder.DESC)
            .limit(limit)
            .map { it[EconomyTransactions.playerUuid] to (it[countCol]) }
    }
}
