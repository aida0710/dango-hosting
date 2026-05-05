package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.ServerRole
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.database.BanRepository
import com.dango.manager.database.MemberRepository
import com.dango.manager.database.NetworkBans
import com.dango.manager.database.PlayerRepository
import com.dango.manager.database.Players
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.banRoutes(
    banRepo: BanRepository,
    playerRepo: PlayerRepository,
    memberRepo: MemberRepository,
) {
    route("/bans") {
        // ネットワークBAN
        route("/network") {
            get {
                if (call.rejectDynamicServer()) return@get
                val bans = transaction { banRepo.listNetworkBans(activeOnly = true) }
                call.respond(NetworkBanListResponse(bans))
            }

            post {
                if (call.rejectDynamicServer()) return@post
                val request = call.receive<NetworkBanRequest>()

                val result =
                    transaction {
                        val reqUuid = request.playerUuid
                        val reqName = request.playerName
                        val playerUuid =
                            when {
                                !reqUuid.isNullOrBlank() -> {
                                    if (playerRepo.findByUuid(reqUuid) == null) {
                                        return@transaction null to "not_found"
                                    }
                                    reqUuid
                                }
                                !reqName.isNullOrBlank() -> {
                                    val player =
                                        playerRepo.findByName(reqName)
                                            ?: return@transaction null to "not_found"
                                    player[Players.uuid]
                                }
                                else -> return@transaction null to "bad_request"
                            }
                        val banId =
                            banRepo.banPlayer(
                                playerUuid = playerUuid,
                                bannedBy = request.bannedBy,
                                reason = request.reason,
                                durationSeconds = request.durationSeconds,
                            )
                        val banResponse = banRepo.getBanById(banId)
                        banResponse to null
                    }

                val (banResponse, error) = result
                when {
                    error == "bad_request" ->
                        call.respond(
                            HttpStatusCode.BadRequest,
                            ErrorResponse("bad_request", "playerUuid or playerName is required"),
                        )

                    error == "not_found" ->
                        call.respond(
                            HttpStatusCode.NotFound,
                            ErrorResponse("not_found", "Player not found"),
                        )

                    banResponse == null ->
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            ErrorResponse("internal_error", "BAN created but not found"),
                        )

                    else -> call.respond(HttpStatusCode.Created, banResponse)
                }
            }

            get("/{uuid}") {
                if (call.rejectDynamicServer()) return@get
                val uuid =
                    call.parameters["uuid"] ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "Missing uuid"),
                    )
                val ban = transaction { banRepo.getActiveBan(uuid) }
                if (ban != null) {
                    call.respond(
                        NetworkBanCheckResponse(
                            banned = true,
                            reason = ban[NetworkBans.reason],
                            expiresAt = ban[NetworkBans.expiresAt]?.toString(),
                        ),
                    )
                } else {
                    call.respond(NetworkBanCheckResponse(banned = false))
                }
            }

            delete("/{uuid}") {
                if (call.rejectDynamicServer()) return@delete
                val uuid =
                    call.parameters["uuid"] ?: return@delete call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "Missing uuid"),
                    )
                transaction { banRepo.unbanPlayer(uuid) }
                call.respond(HttpStatusCode.OK)
            }
        }

        // サーバーBAN
        route("/servers/{name}") {
            post {
                if (call.rejectDynamicServer()) return@post
                val serverName =
                    call.parameters["name"] ?: return@post call.respondText(
                        "Missing server name",
                        status = HttpStatusCode.BadRequest,
                    )
                val callerUuid =
                    call.playerUuid()
                        ?: return@post call.respond(
                            HttpStatusCode.BadRequest,
                            ErrorResponse("bad_request", "X-Player-UUID header is required"),
                        )
                val request = call.receive<ServerBanRequest>()

                val result =
                    transaction {
                        val role = memberRepo.getRole(serverName, callerUuid)
                        if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                            return@transaction false
                        }
                        banRepo.banFromServer(
                            serverName = serverName,
                            playerUuid = request.playerUuid,
                            bannedBy = request.bannedBy,
                            reason = request.reason,
                        )
                        true
                    }

                if (!result) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "OWNERまたはADMIN権限が必要です"))
                } else {
                    call.respond(HttpStatusCode.Created)
                }
            }

            delete("/{uuid}") {
                if (call.rejectDynamicServer()) return@delete
                val serverName =
                    call.parameters["name"] ?: return@delete call.respondText(
                        "Missing server name",
                        status = HttpStatusCode.BadRequest,
                    )
                val callerUuid =
                    call.playerUuid()
                        ?: return@delete call.respond(
                            HttpStatusCode.BadRequest,
                            ErrorResponse("bad_request", "X-Player-UUID header is required"),
                        )
                val uuid =
                    call.parameters["uuid"] ?: return@delete call.respondText(
                        "Missing uuid",
                        status = HttpStatusCode.BadRequest,
                    )

                val result =
                    transaction {
                        val role = memberRepo.getRole(serverName, callerUuid)
                        if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                            return@transaction false
                        }
                        banRepo.unbanFromServer(serverName, uuid)
                        true
                    }

                if (!result) {
                    call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "OWNERまたはADMIN権限が必要です"))
                } else {
                    call.respond(HttpStatusCode.OK)
                }
            }

            get {
                if (call.rejectDynamicServer()) return@get
                val serverName =
                    call.parameters["name"] ?: return@get call.respondText(
                        "Missing server name",
                        status = HttpStatusCode.BadRequest,
                    )
                val bans = transaction { banRepo.listServerBans(serverName) }
                call.respond(ServerBanListResponse(bans))
            }
        }
    }
}

fun Route.banRoutesPublic(banRepo: BanRepository) {
    route("/bans") {
        get {
            val bans = transaction { banRepo.listNetworkBans(activeOnly = true) }
            call.respond(NetworkBanListResponse(bans))
        }

        get("/servers/{name}") {
            val serverName =
                call.parameters["name"] ?: return@get call.respondText(
                    "Missing server name",
                    status = HttpStatusCode.BadRequest,
                )
            val bans = transaction { banRepo.listServerBans(serverName, activeOnly = true) }
            call.respond(ServerBanListResponse(bans))
        }
    }
}
