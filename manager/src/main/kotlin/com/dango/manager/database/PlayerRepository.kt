package com.dango.manager.database

import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.time.Clock

class PlayerRepository {
    companion object {
        private val AMOUNT_RANGE = -1_000_000_000_000L..1_000_000_000_000L
    }

    private fun queryBalance(uuid: String): Long =
        Players
            .selectAll()
            .where { Players.uuid eq uuid }
            .singleOrNull()
            ?.get(Players.balance) ?: 0L

    fun count(): Long = Players.selectAll().count()

    fun listAll(): List<ResultRow> = Players.selectAll().toList()

    fun upsert(
        uuid: String,
        name: String,
    ) {
        val now = Clock.System.now()
        val existing = Players.selectAll().where { Players.uuid eq uuid }.singleOrNull()

        if (existing == null) {
            Players.insert {
                it[Players.uuid] = uuid
                it[Players.name] = name
                it[Players.balance] = 0
                it[Players.createdAt] = now
                it[Players.lastLogin] = now
            }
        } else {
            Players.update({ Players.uuid eq uuid }) {
                it[Players.name] = name
                it[Players.lastLogin] = now
            }
        }
    }

    fun findByUuid(uuid: String) = Players.selectAll().where { Players.uuid eq uuid }.singleOrNull()

    fun findByName(name: String) = Players.selectAll().where { Players.name eq name }.firstOrNull()

    fun getBalance(uuid: String): Long = queryBalance(uuid)

    fun setTitle(
        uuid: String,
        title: String?,
    ): Boolean =
        Players.update({ Players.uuid eq uuid }) {
            it[Players.title] = title
        } > 0

    fun transfer(
        fromUuid: String,
        toUuid: String,
        amount: Long,
        reason: String,
        serverName: String? = null,
    ): Triple<Boolean, Long, Long> {
        require(amount in AMOUNT_RANGE) { "Amount out of range" }

        // アトミックに送金元の残高を減算（残高不足なら0行更新）
        val fromUpdated =
            Players.update({ (Players.uuid eq fromUuid) and (Players.balance greaterEq amount) }) {
                it[Players.balance] = Players.balance minus amount
            }
        if (fromUpdated == 0) {
            val currentBalance = queryBalance(fromUuid)
            return Triple(false, currentBalance, 0L)
        }

        // アトミックに送金先の残高を加算
        Players.update({ Players.uuid eq toUuid }) {
            it[Players.balance] = Players.balance plus amount
        }

        val newFromBalance = queryBalance(fromUuid)
        val newToBalance = queryBalance(toUuid)

        val now = Clock.System.now()
        EconomyTransactions.insert {
            it[EconomyTransactions.timestamp] = now
            it[EconomyTransactions.playerUuid] = fromUuid
            it[EconomyTransactions.amount] = -amount
            it[EconomyTransactions.balanceAfter] = newFromBalance
            it[EconomyTransactions.reason] = reason
            it[EconomyTransactions.serverName] = serverName
        }
        EconomyTransactions.insert {
            it[EconomyTransactions.timestamp] = now
            it[EconomyTransactions.playerUuid] = toUuid
            it[EconomyTransactions.amount] = amount
            it[EconomyTransactions.balanceAfter] = newToBalance
            it[EconomyTransactions.reason] = reason
            it[EconomyTransactions.serverName] = serverName
        }

        return Triple(true, newFromBalance, newToBalance)
    }

    fun updateBalance(
        uuid: String,
        amount: Long,
        reason: String,
        serverName: String? = null,
    ): Boolean {
        require(amount in AMOUNT_RANGE) { "Amount out of range" }

        val updatedRows =
            if (amount < 0) {
                // 減算時: 残高が足りる場合のみアトミックに更新
                Players.update({ (Players.uuid eq uuid) and (Players.balance greaterEq -amount) }) {
                    it[Players.balance] = Players.balance plus amount
                }
            } else {
                // 加算時: 常に成功
                Players.update({ Players.uuid eq uuid }) {
                    it[Players.balance] = Players.balance plus amount
                }
            }
        if (updatedRows == 0) return false

        val newBalance = queryBalance(uuid)
        EconomyTransactions.insert {
            it[EconomyTransactions.timestamp] = Clock.System.now()
            it[EconomyTransactions.playerUuid] = uuid
            it[EconomyTransactions.amount] = amount
            it[EconomyTransactions.balanceAfter] = newBalance
            it[EconomyTransactions.reason] = reason
            it[EconomyTransactions.serverName] = serverName
        }

        return true
    }

    fun getTransactionHistory(
        uuid: String,
        limit: Int = 20,
    ): List<ResultRow> =
        EconomyTransactions
            .selectAll()
            .where { EconomyTransactions.playerUuid eq uuid }
            .orderBy(EconomyTransactions.timestamp, SortOrder.DESC)
            .limit(limit)
            .toList()
}
