package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.GameMode
import com.dango.common.models.ServerRole
import com.dango.manager.database.MemberRepository
import com.dango.manager.database.Players
import com.dango.manager.database.ServerMembers
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.memberRoutes(memberRepo: MemberRepository) {
    route("/servers/{name}/members") {
        get {
            val name =
                call.parameters["name"] ?: return@get call.respondText(
                    "Missing server name",
                    status = HttpStatusCode.BadRequest,
                )
            val members =
                transaction {
                    memberRepo.listMembers(name).map {
                        MemberResponse(
                            serverName = it[ServerMembers.serverName],
                            playerUuid = it[ServerMembers.playerUuid],
                            playerName = it[Players.name],
                            role = ServerRole.valueOf(it[ServerMembers.role]),
                            gamemodeOverride = it[ServerMembers.gamemodeOverride]?.let { gm -> GameMode.valueOf(gm) },
                        )
                    }
                }
            call.respond(MemberListResponse(members))
        }

        post {
            val name =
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
            val request = call.receive<AddMemberRequest>()

            val result =
                transaction {
                    val role = memberRepo.getRole(name, callerUuid)
                    if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                        return@transaction "forbidden"
                    }
                    // OWNERロールは付与不可（サーバー作成時のみ）
                    if (request.role == ServerRole.OWNER) {
                        return@transaction "forbidden"
                    }
                    // ADMINはMEMBERのみ付与可能
                    if (role == ServerRole.ADMIN && request.role != ServerRole.MEMBER) {
                        return@transaction "forbidden"
                    }
                    try {
                        memberRepo.addMember(name, request.playerUuid, request.role)
                        "ok"
                    } catch (_: org.jetbrains.exposed.v1.exceptions.ExposedSQLException) {
                        "conflict"
                    }
                }

            when (result) {
                "forbidden" ->
                    call.respond(
                        HttpStatusCode.Forbidden,
                        ErrorResponse("forbidden", "OWNERまたはADMIN権限が必要です"),
                    )

                "conflict" -> call.respondText("Already a member", status = HttpStatusCode.Conflict)
                else -> call.respondText("Member added", status = HttpStatusCode.Created)
            }
        }

        delete("/{uuid}") {
            val name =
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
                    "Missing UUID",
                    status = HttpStatusCode.BadRequest,
                )

            val result =
                transaction {
                    val role = memberRepo.getRole(name, callerUuid)
                    if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                        return@transaction "forbidden"
                    }
                    // ADMINはMEMBERとGUESTのみ削除可能
                    if (role == ServerRole.ADMIN) {
                        val targetRole = memberRepo.getRole(name, uuid)
                        if (targetRole == ServerRole.OWNER || targetRole == ServerRole.ADMIN) {
                            return@transaction "forbidden"
                        }
                    }
                    // OWNERは自分自身を削除不可
                    if (role == ServerRole.OWNER && uuid == callerUuid) {
                        return@transaction "forbidden"
                    }
                    memberRepo.removeMember(name, uuid)
                    "ok"
                }

            if (result == "forbidden") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "権限が不足しています"))
            } else {
                call.respondText("Member removed")
            }
        }

        put("/{uuid}") {
            val name =
                call.parameters["name"] ?: return@put call.respondText(
                    "Missing server name",
                    status = HttpStatusCode.BadRequest,
                )
            val callerUuid =
                call.playerUuid()
                    ?: return@put call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "X-Player-UUID header is required"),
                    )
            val uuid =
                call.parameters["uuid"] ?: return@put call.respondText(
                    "Missing UUID",
                    status = HttpStatusCode.BadRequest,
                )
            val request = call.receive<UpdateMemberRequest>()

            val result =
                transaction {
                    val role = memberRepo.getRole(name, callerUuid)
                    if (role != ServerRole.OWNER) {
                        return@transaction false
                    }
                    // OWNERロールへの変更は禁止
                    if (request.role == ServerRole.OWNER) {
                        return@transaction false
                    }
                    memberRepo.updateRole(name, uuid, request.role)
                    true
                }

            if (!result) {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "OWNER権限が必要です"))
            } else {
                call.respondText("Role updated")
            }
        }
    }
}
