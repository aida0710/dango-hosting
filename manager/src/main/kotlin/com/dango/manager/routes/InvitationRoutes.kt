package com.dango.manager.routes

import com.dango.common.api.CreateInvitationRequest
import com.dango.common.api.ErrorResponse
import com.dango.common.api.InvitationListResponse
import com.dango.common.api.InvitationResponse
import com.dango.common.api.MilestoneType
import com.dango.common.models.InvitationStatus
import com.dango.common.models.ServerRole
import com.dango.manager.auth.requireServerAccess
import com.dango.manager.database.*
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.invitationRoutes(
    invitationRepo: InvitationRepository,
    memberRepo: MemberRepository,
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
    playerRepo: PlayerRepository = PlayerRepository(),
) {
    post("/servers/{name}/invitations") {
        val name =
            call.parameters["name"] ?: return@post call.respondText(
                "Missing server name",
                status = HttpStatusCode.BadRequest,
            )
        if (!call.requireServerAccess("mc-$name")) return@post
        val callerUuid =
            call.playerUuid()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "X-Player-UUID header is required"),
                )
        val request = call.receive<CreateInvitationRequest>()

        val inviterUuid =
            call.request.queryParameters["inviter_uuid"] ?: return@post call.respondText(
                "Missing inviter_uuid query param",
                status = HttpStatusCode.BadRequest,
            )

        val result =
            transaction {
                val role = memberRepo.getRole(name, callerUuid)
                if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                    return@transaction "forbidden" to 0
                }
                if (memberRepo.isMember(name, request.inviteeUuid)) {
                    return@transaction "already_member" to 0
                }
                if (invitationRepo.hasPendingInvitation(name, request.inviteeUuid)) {
                    return@transaction "already_pending" to 0
                }
                val id = invitationRepo.create(name, inviterUuid, request.inviteeUuid, request.role)
                milestoneRepo.achieveWithReward(inviterUuid, MilestoneType.INVITE_PLAYER, playerRepo)
                "ok" to id
            }

        val (status, id) = result
        when (status) {
            "forbidden" ->
                call.respond(
                    HttpStatusCode.Forbidden,
                    ErrorResponse("forbidden", "OWNERまたはADMIN権限が必要です"),
                )

            "already_member" -> call.respondText("Player is already a member", status = HttpStatusCode.Conflict)
            "already_pending" -> call.respondText("Invitation already pending", status = HttpStatusCode.Conflict)
            else -> call.respondText("Invitation $id created", status = HttpStatusCode.Created)
        }
    }

    get("/players/{uuid}/invitations") {
        val uuid =
            call.parameters["uuid"] ?: return@get call.respondText(
                "Missing UUID",
                status = HttpStatusCode.BadRequest,
            )
        val invitations =
            transaction {
                invitationRepo.findPendingForPlayer(uuid).map {
                    InvitationResponse(
                        id = it[ServerInvitations.id],
                        serverName = it[ServerInvitations.serverName],
                        inviterUuid = it[ServerInvitations.inviterUuid],
                        inviterName = it[Players.name],
                        inviteeUuid = it[ServerInvitations.inviteeUuid],
                        role = ServerRole.valueOf(it[ServerInvitations.role]),
                        status = InvitationStatus.valueOf(it[ServerInvitations.status]),
                    )
                }
            }
        call.respond(InvitationListResponse(invitations))
    }

    post("/invitations/{id}/accept") {
        val id =
            call.parameters["id"]?.toIntOrNull() ?: return@post call.respondText(
                "Invalid invitation ID",
                status = HttpStatusCode.BadRequest,
            )
        val callerUuid =
            call.playerUuid()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "X-Player-UUID header is required"),
                )

        val result =
            transaction {
                val invitation =
                    invitationRepo.findById(id)
                        ?: return@transaction Triple(
                            HttpStatusCode.NotFound,
                            "Invitation not found",
                            null as ErrorResponse?,
                        )
                if (invitation[ServerInvitations.status] != InvitationStatus.PENDING.name) {
                    return@transaction Triple(HttpStatusCode.BadRequest, "Invitation is no longer pending", null)
                }

                val inviteeUuid = invitation[ServerInvitations.inviteeUuid]
                if (callerUuid != inviteeUuid) {
                    return@transaction Triple(
                        HttpStatusCode.Forbidden,
                        null,
                        ErrorResponse("forbidden", "招待されたプレイヤーのみ承諾できます"),
                    )
                }

                val serverName = invitation[ServerInvitations.serverName]
                val role = ServerRole.valueOf(invitation[ServerInvitations.role])

                memberRepo.addMember(serverName, inviteeUuid, role)
                invitationRepo.updateStatus(id, InvitationStatus.ACCEPTED)
                milestoneRepo.achieveWithReward(inviteeUuid, MilestoneType.ACCEPT_INVITATION, playerRepo)
                Triple(HttpStatusCode.OK, "Invitation accepted. You are now a ${role.name} of $serverName", null)
            }

        val (status, message, errorResponse) = result
        if (errorResponse != null) {
            call.respond(status, errorResponse)
        } else {
            call.respondText(message!!, status = status)
        }
    }

    post("/invitations/{id}/decline") {
        val id =
            call.parameters["id"]?.toIntOrNull() ?: return@post call.respondText(
                "Invalid invitation ID",
                status = HttpStatusCode.BadRequest,
            )
        val callerUuid =
            call.playerUuid()
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "X-Player-UUID header is required"),
                )

        val result =
            transaction {
                val invitation =
                    invitationRepo.findById(id)
                        ?: return@transaction Triple(
                            HttpStatusCode.NotFound,
                            "Invitation not found",
                            null as ErrorResponse?,
                        )
                if (invitation[ServerInvitations.status] != InvitationStatus.PENDING.name) {
                    return@transaction Triple(HttpStatusCode.BadRequest, "Invitation is no longer pending", null)
                }

                val inviteeUuid = invitation[ServerInvitations.inviteeUuid]
                if (callerUuid != inviteeUuid) {
                    return@transaction Triple(
                        HttpStatusCode.Forbidden,
                        null,
                        ErrorResponse("forbidden", "招待されたプレイヤーのみ拒否できます"),
                    )
                }

                invitationRepo.updateStatus(id, InvitationStatus.DECLINED)
                Triple(HttpStatusCode.OK, "Invitation declined", null)
            }

        val (status, message, errorResponse) = result
        if (errorResponse != null) {
            call.respond(status, errorResponse)
        } else {
            call.respondText(message!!, status = status)
        }
    }
}
