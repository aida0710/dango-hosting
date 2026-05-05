@file:Suppress("MatchingDeclarationName")

package com.dango.manager.routes

import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.database.LogRepository
import com.dango.manager.database.Logs
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.time.Instant

@Serializable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val logType: String,
    val playerUuid: String?,
    val serverName: String?,
    val message: String,
)

private fun ResultRow.toLogEntry() =
    LogEntry(
        id = this[Logs.id],
        timestamp = this[Logs.timestamp].toString(),
        logType = this[Logs.logType],
        playerUuid = this[Logs.playerUuid],
        serverName = this[Logs.serverName],
        message = this[Logs.message],
    )

fun Route.logRoutes(logRepo: LogRepository) {
    route("/logs") {
        get {
            if (call.rejectDynamicServer()) return@get
            val type = call.parameters["type"]
            val player = call.parameters["player"]
            val sinceParam = call.parameters["since"]
            val limitParam = call.parameters["limit"]

            val since = sinceParam?.let { Instant.parse(it) }
            val limit = limitParam?.toIntOrNull() ?: 100

            val logs =
                transaction {
                    logRepo
                        .search(
                            logType = type,
                            playerUuid = player,
                            since = since,
                            limit = limit,
                        ).map { it.toLogEntry() }
                }

            call.respond(logs)
        }
    }
}
