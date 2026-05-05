package com.dango.manager.database

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.time.Clock
import kotlin.time.Instant

class LogRepository {
    fun log(
        logType: String,
        message: String,
        playerUuid: String? = null,
        serverName: String? = null,
        metadata: String? = null,
    ) {
        Logs.insert {
            it[Logs.timestamp] = Clock.System.now()
            it[Logs.logType] = logType
            it[Logs.playerUuid] = playerUuid
            it[Logs.serverName] = serverName
            it[Logs.message] = message
            it[Logs.metadata] = metadata
        }
    }

    fun search(
        logType: String? = null,
        playerUuid: String? = null,
        since: Instant? = null,
        limit: Int = 100,
    ): List<ResultRow> {
        val query = Logs.selectAll()
        if (logType != null) query.andWhere { Logs.logType eq logType }
        if (playerUuid != null) query.andWhere { Logs.playerUuid eq playerUuid }
        if (since != null) query.andWhere { Logs.timestamp greaterEq since }
        return query.limit(limit).toList()
    }
}
