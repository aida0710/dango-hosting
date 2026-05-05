@file:Suppress("SwallowedException")

package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.*
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.auth.requireServerAccess
import com.dango.manager.database.*
import com.dango.manager.docker.DockerService
import com.dango.manager.docker.ServerConfig
import com.dango.manager.scheduler.DynamicServerHealthChecker
import com.dango.manager.scheduler.StaticServerHealthChecker
import com.dango.manager.util.ServerArchiver
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("ServerRoutes")
private val NAME_REGEX = Regex("^[a-zA-Z0-9_-]{1,32}$")

private fun checkServerAccess(
    server: ResultRow,
    name: String,
    playerUuid: String,
    password: String?,
    memberRepo: MemberRepository,
    banRepo: BanRepository? = null,
): AccessCheckResponse {
    // サーバーBANチェック
    if (banRepo != null && banRepo.isServerBanned(name, playerUuid)) {
        return AccessCheckResponse(
            allowed = false,
            reason = "You are banned from this server.",
        )
    }

    val serverGamemode = GameMode.valueOf(server[Servers.gamemode])

    // 既にメンバーかチェック
    val memberRole = memberRepo.getRole(name, playerUuid)
    if (memberRole != null) {
        val gamemodeOverride =
            memberRepo
                .getMember(name, playerUuid)
                ?.get(ServerMembers.gamemodeOverride)
        var effectiveGamemode =
            if (gamemodeOverride != null) {
                GameMode.valueOf(gamemodeOverride)
            } else {
                serverGamemode
            }
        // クリエイティブサーバー以外ではクリエイティブモードを許可しない
        if (effectiveGamemode == GameMode.CREATIVE && serverGamemode != GameMode.CREATIVE) {
            effectiveGamemode = serverGamemode
        }
        return AccessCheckResponse(
            allowed = true,
            role = memberRole,
            gamemode = effectiveGamemode,
        )
    }

    val accessMode = AccessMode.valueOf(server[Servers.accessMode])
    var guestGamemode = GameMode.valueOf(server[Servers.guestGamemode])
    // クリエイティブサーバー以外ではゲストにクリエイティブを許可しない
    if (guestGamemode == GameMode.CREATIVE && serverGamemode != GameMode.CREATIVE) {
        guestGamemode = serverGamemode
    }

    return when (accessMode) {
        AccessMode.PRIVATE ->
            AccessCheckResponse(
                allowed = false,
                reason = "This server is invite-only.",
            )

        AccessMode.PUBLIC ->
            AccessCheckResponse(
                allowed = true,
                role = ServerRole.GUEST,
                gamemode = guestGamemode,
            )

        AccessMode.PASSWORD -> {
            val serverPassword = server[Servers.password]
            if (password != null &&
                serverPassword != null &&
                org.mindrot.jbcrypt.BCrypt.checkpw(
                    password,
                    serverPassword,
                )
            ) {
                AccessCheckResponse(
                    allowed = true,
                    role = ServerRole.GUEST,
                    gamemode = guestGamemode,
                )
            } else {
                AccessCheckResponse(
                    allowed = false,
                    reason = "Incorrect password. Use /dango join <name> <password>",
                )
            }
        }
    }
}

private fun resolveOwnerName(ownerUuid: String): String? =
    Players
        .selectAll()
        .where { Players.uuid eq ownerUuid }
        .singleOrNull()
        ?.get(Players.name)

private fun ResultRow.toServerResponse(
    likeCount: Long = 0,
    playerCount: Int = 0,
) = ServerResponse(
    id = this[Servers.id],
    name = this[Servers.name],
    ownerUuid = this[Servers.ownerUuid],
    template = ServerTemplate.valueOf(this[Servers.template]),
    gamemode = GameMode.valueOf(this[Servers.gamemode]),
    port = this[Servers.port],
    status = ServerStatus.valueOf(this[Servers.status]),
    maxPlayers = this[Servers.maxPlayers],
    playerCount = playerCount,
    accessMode = AccessMode.valueOf(this[Servers.accessMode]),
    guestGamemode = GameMode.valueOf(this[Servers.guestGamemode]),
    allowGuestStart = this[Servers.allowGuestStart],
    difficulty = Difficulty.valueOf(this[Servers.difficulty]),
    ownerName = resolveOwnerName(this[Servers.ownerUuid]),
    createdAt = this[Servers.createdAt].toString(),
    lastActive = this[Servers.lastActive]?.toString(),
    likeCount = likeCount,
)

@Suppress("LongMethod")
fun Route.serverRoutesPublic(
    serverRepo: ServerRepository,
    memberRepo: MemberRepository,
    healthChecker: StaticServerHealthChecker,
    likeRepo: LikeRepository = LikeRepository(),
    dynamicHealthChecker: DynamicServerHealthChecker? = null,
) {
    get("/static-servers") {
        val servers =
            transaction { serverRepo.listStaticServers() }.map {
                val name = it[StaticServers.name]
                val health = healthChecker.getHealth(name)
                StaticServerResponse(
                    id = it[StaticServers.id],
                    name = name,
                    port = it[StaticServers.port],
                    serverType = it[StaticServers.serverType],
                    online = health?.online,
                    onlinePlayers = health?.onlinePlayers,
                    maxPlayers = health?.maxPlayers,
                )
            }
        call.respond(StaticServerListResponse(servers))
    }

    route("/servers") {
        get {
            val serverList =
                transaction {
                    val rows = serverRepo.listAll()
                    val names = rows.map { it[Servers.name] }
                    val likeCounts = likeRepo.getLikeCounts(names)
                    rows.map {
                        val name = it[Servers.name]
                        val pc = dynamicHealthChecker?.getHealth(name)?.onlinePlayers ?: 0
                        it.toServerResponse(likeCounts[name] ?: 0, playerCount = pc)
                    }
                }
            val totalOnline = serverList.sumOf { it.playerCount }.toLong()
            call.respond(ServerListResponse(serverList, totalOnline))
        }

        get("/{name}") {
            val name =
                call.parameters["name"] ?: return@get call.respondText(
                    "Missing server name",
                    status = HttpStatusCode.BadRequest,
                )
            val result =
                transaction {
                    val server = serverRepo.findByName(name) ?: return@transaction null
                    val count = likeRepo.getLikeCount(name)
                    val pc = dynamicHealthChecker?.getHealth(name)?.onlinePlayers ?: 0
                    server.toServerResponse(count, playerCount = pc)
                }
            if (result == null) {
                call.respondText("Server not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(result)
            }
        }

        get("/{name}/members") {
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

        get("/{name}/access") {
            val name =
                call.parameters["name"] ?: return@get call.respondText(
                    "Missing server name",
                    status = HttpStatusCode.BadRequest,
                )
            val playerUuid =
                call.request.queryParameters["player_uuid"] ?: return@get call.respondText(
                    "Missing player_uuid",
                    status = HttpStatusCode.BadRequest,
                )
            val password = call.request.queryParameters["password"]

            val accessResult =
                transaction {
                    val server = serverRepo.findByName(name) ?: return@transaction null
                    checkServerAccess(server, name, playerUuid, password, memberRepo)
                }

            if (accessResult == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            } else {
                call.respond(accessResult)
            }
        }
    }
}

@Serializable
data class AdminServerResponse(
    val id: Int,
    val name: String,
    val ownerUuid: String,
    val ownerName: String?,
    val template: String,
    val gamemode: String,
    val port: Int,
    val status: String,
    val containerId: String?,
    val maxPlayers: Int,
    val playerCount: Int,
    val createdAt: String,
    val lastActive: String?,
)

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.serverRoutes(
    serverRepo: ServerRepository,
    dockerService: DockerService,
    logRepo: LogRepository,
    memberRepo: MemberRepository,
    rankRepo: RankRepository,
    healthChecker: StaticServerHealthChecker,
    banRepo: BanRepository,
    likeRepo: LikeRepository = LikeRepository(),
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
    playerRepo: PlayerRepository = PlayerRepository(),
    localDataDir: String = System.getenv("LOCAL_DATA_DIR") ?: "/data/servers",
    archiveDir: String = System.getenv("ARCHIVE_DIR") ?: "/data/archives",
    dynamicHealthChecker: DynamicServerHealthChecker? = null,
) {
    get("/static-servers") {
        if (call.rejectDynamicServer()) return@get
        val servers =
            transaction { serverRepo.listStaticServers() }.map {
                val name = it[StaticServers.name]
                val health = healthChecker.getHealth(name)
                StaticServerResponse(
                    id = it[StaticServers.id],
                    name = name,
                    port = it[StaticServers.port],
                    serverType = it[StaticServers.serverType],
                    online = health?.online,
                    onlinePlayers = health?.onlinePlayers,
                    maxPlayers = health?.maxPlayers,
                )
            }
        call.respond(StaticServerListResponse(servers))
    }

    route("/servers") {
        get {
            val servers =
                transaction {
                    serverRepo.listAll().map {
                        val n = it[Servers.name]
                        val pc = dynamicHealthChecker?.getHealth(n)?.onlinePlayers ?: 0
                        it.toServerResponse(playerCount = pc)
                    }
                }
            call.respond(ServerListResponse(servers))
        }

        get("/admin") {
            if (call.rejectDynamicServer()) return@get
            val servers =
                transaction {
                    serverRepo.listAll().map { row ->
                        val name = row[Servers.name]
                        val pc = dynamicHealthChecker?.getHealth(name)?.onlinePlayers ?: 0
                        AdminServerResponse(
                            id = row[Servers.id],
                            name = name,
                            ownerUuid = row[Servers.ownerUuid],
                            ownerName = resolveOwnerName(row[Servers.ownerUuid]),
                            template = row[Servers.template],
                            gamemode = row[Servers.gamemode],
                            port = row[Servers.port],
                            status = row[Servers.status],
                            containerId = row[Servers.containerId],
                            maxPlayers = row[Servers.maxPlayers],
                            playerCount = pc,
                            createdAt = row[Servers.createdAt].toString(),
                            lastActive = row[Servers.lastActive]?.toString(),
                        )
                    }
                }
            call.respond(servers)
        }

        post("/{name}/admin-stop") {
            if (call.rejectDynamicServer()) return@post
            val name =
                call.parameters["name"] ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val server =
                transaction { serverRepo.findByName(name) }
                    ?: return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))

            val containerId =
                server[Servers.containerId]
                    ?: return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "Server has no container"),
                    )

            try {
                dockerService.stop(containerId)
                transaction {
                    serverRepo.updateStatus(name, ServerStatus.STOPPED)
                    logRepo.log("server_stop", "Server $name stopped by admin", serverName = name)
                }
            } catch (e: Exception) {
                return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("server_stop_failed", "Failed to stop server"),
                )
            }

            val updatedResponse =
                transaction { serverRepo.findByName(name)?.toServerResponse() }
                    ?: return@post call.respond(
                        HttpStatusCode.InternalServerError,
                        ErrorResponse("internal_error", "Server not found after update"),
                    )
            call.respond(updatedResponse)
        }

        delete("/{name}/admin-delete") {
            if (call.rejectDynamicServer()) return@delete
            val name =
                call.parameters["name"] ?: return@delete call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val server =
                transaction { serverRepo.findByName(name) }
                    ?: return@delete call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("not_found", "Server not found"),
                    )

            val containerId = server[Servers.containerId]
            if (containerId != null) {
                try {
                    dockerService.stop(containerId)
                } catch (_: Exception) {
                }
                try {
                    dockerService.remove(containerId)
                } catch (_: Exception) {
                }
            }

            ServerArchiver.archive(localDataDir, archiveDir, name)

            transaction {
                serverRepo.delete(name)
                logRepo.log("server_delete", "Server $name deleted by admin", serverName = name)
            }

            call.respondText("Server '$name' deleted", status = HttpStatusCode.OK)
        }

        get("/{name}") {
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            if (!call.requireServerAccess("mc-$name")) return@get
            val response =
                transaction {
                    val pc = dynamicHealthChecker?.getHealth(name)?.onlinePlayers ?: 0
                    serverRepo.findByName(name)?.toServerResponse(playerCount = pc)
                } ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse("not_found", "Server not found"),
                )
            call.respond(response)
        }

        post {
            if (call.rejectDynamicServer()) return@post
            val request = call.receive<CreateServerRequest>()

            if (!NAME_REGEX.matches(request.name)) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        "bad_request",
                        "サーバー名は英数字、ハイフン(-)、アンダースコア(_)のみ使用できます（最大32文字）",
                    ),
                )
            }

            if (request.maxPlayers !in 1..100) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "maxPlayers must be between 1 and 100"),
                )
            }

            // フェーズA: バリデーション＋レコード作成を単一トランザクションで実行
            val port =
                transaction {
                    val existing = serverRepo.findByName(request.name)
                    if (existing != null) {
                        val status = ServerStatus.valueOf(existing[Servers.status])
                        if (status == ServerStatus.FAILED) {
                            // FAILEDレコードは削除して再作成を許可
                            serverRepo.delete(request.name)
                        } else {
                            return@transaction null to "すでに同じ名前のサーバーがあります: ${request.name}"
                        }
                    }

                    if (!rankRepo.canCreateServer(request.ownerUuid)) {
                        val rank = rankRepo.getRank(request.ownerUuid)
                        return@transaction null to
                            "Server limit reached (${rank.maxServers} for ${rank.name} rank). Use /rankup to increase your limit."
                    }

                    val serverId =
                        serverRepo.create(
                            name = request.name,
                            ownerUuid = request.ownerUuid,
                            template = request.template,
                            gamemode = request.gamemode,
                            maxPlayers = request.maxPlayers,
                        )

                    if (serverId == null) {
                        return@transaction null to "No available ports"
                    }

                    val p = serverRepo.getPort(request.name)
                    if (p == null) {
                        return@transaction null to "Failed to get port"
                    }

                    p to null
                }

            val (resolvedPort, error) = port
            if (resolvedPort == null) {
                val statusCode =
                    when {
                        error!!.contains("すでに同じ名前") -> HttpStatusCode.Conflict
                        error.contains("limit reached") -> HttpStatusCode.Forbidden
                        error.contains("No available ports") -> HttpStatusCode.ServiceUnavailable
                        else -> HttpStatusCode.InternalServerError
                    }
                return@post call.respond(statusCode, ErrorResponse("server_create_error", error))
            }

            // フェーズB: トランザクション外でDocker操作を実行
            try {
                val config =
                    ServerConfig(
                        name = request.name,
                        port = resolvedPort,
                        template = request.template,
                        gamemode = request.gamemode,
                        maxPlayers = request.maxPlayers,
                        difficulty = Difficulty.NORMAL,
                    )
                val containerId = dockerService.createAndStart(config)

                // フェーズC: Docker操作後の更新（単一トランザクション）
                transaction {
                    memberRepo.addMember(request.name, request.ownerUuid, ServerRole.OWNER)
                    serverRepo.updateStatus(request.name, ServerStatus.RUNNING, containerId)
                    logRepo.log(
                        "server_create",
                        "Server ${request.name} created and started",
                        serverName = request.name,
                    )
                }
            } catch (e: Exception) {
                logger.error("サーバー作成失敗: ${request.name}", e)
                transaction {
                    serverRepo.updateStatus(request.name, ServerStatus.FAILED)
                    logRepo.log(
                        "server_create_failed",
                        "Server ${request.name} failed to start: ${e.message}",
                        serverName = request.name,
                    )
                }
                return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("server_start_failed", "Failed to start server"),
                )
            }

            val createdResponse =
                transaction { serverRepo.findByName(request.name)?.toServerResponse() }
                    ?: return@post call.respond(
                        HttpStatusCode.InternalServerError,
                        ErrorResponse("internal_error", "Server created but not found"),
                    )
            call.respond(HttpStatusCode.Created, createdResponse)
        }

        post("/{name}/stop") {
            if (call.rejectDynamicServer()) return@post
            val name =
                call.parameters["name"] ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val callerUuid =
                call.playerUuid()
                    ?: return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "X-Player-UUID header is required"),
                    )

            val (role, server) =
                transaction {
                    memberRepo.getRole(name, callerUuid) to serverRepo.findByName(name)
                }
            if (role != ServerRole.OWNER) {
                return@post call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "OWNER権限が必要です"))
            }
            if (server == null) {
                return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            }

            val containerId =
                server[Servers.containerId] ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Server has no container"),
                )

            try {
                dockerService.stop(containerId)
                transaction {
                    serverRepo.updateStatus(name, ServerStatus.STOPPED)
                    logRepo.log("server_stop", "Server $name stopped", serverName = name)
                }
            } catch (e: Exception) {
                logger.error("サーバー停止失敗: $name", e)
                return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("server_stop_failed", "Failed to stop server"),
                )
            }

            val updatedResponse =
                transaction { serverRepo.findByName(name)?.toServerResponse() }
                    ?: return@post call.respond(
                        HttpStatusCode.InternalServerError,
                        ErrorResponse("internal_error", "Server not found after update"),
                    )
            call.respond(updatedResponse)
        }

        post("/{name}/start") {
            if (call.rejectDynamicServer()) return@post
            val name =
                call.parameters["name"] ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val callerUuid =
                call.playerUuid()
                    ?: return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "X-Player-UUID header is required"),
                    )

            val (role, server) =
                transaction {
                    memberRepo.getRole(name, callerUuid) to serverRepo.findByName(name)
                }
            if (server == null) {
                return@post call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            }
            val status = ServerStatus.valueOf(server[Servers.status])
            val allowGuestStart = server[Servers.allowGuestStart]
            // FAILEDサーバーの再起動はメンバーのみ許可
            if (role == null && (status == ServerStatus.FAILED || !allowGuestStart)) {
                return@post call.respond(
                    HttpStatusCode.Forbidden,
                    ErrorResponse("forbidden", "このサーバーはメンバーのみ起動できます"),
                )
            }

            val port = server[Servers.port]
            val template = ServerTemplate.valueOf(server[Servers.template])
            val gamemode = GameMode.valueOf(server[Servers.gamemode])
            val maxPlayers = server[Servers.maxPlayers]
            val difficulty = Difficulty.valueOf(server[Servers.difficulty])

            // 古いコンテナが残っている場合は削除
            val oldContainerId = server[Servers.containerId]
            if (oldContainerId != null) {
                try {
                    dockerService.remove(oldContainerId)
                } catch (_: Exception) {
                    // コンテナが既に存在しない場合は無視
                }
            }

            try {
                val config =
                    ServerConfig(
                        name = name,
                        port = port,
                        template = template,
                        gamemode = gamemode,
                        maxPlayers = maxPlayers,
                        difficulty = difficulty,
                    )
                val containerId = dockerService.createAndStart(config)
                transaction {
                    serverRepo.updateStatus(name, ServerStatus.RUNNING, containerId)
                    serverRepo.updateLastActive(name)
                    logRepo.log("server_start", "Server $name started", serverName = name)
                }
            } catch (e: Exception) {
                logger.error("サーバー起動失敗: $name", e)
                transaction { serverRepo.updateStatus(name, ServerStatus.FAILED) }
                return@post call.respond(
                    HttpStatusCode.InternalServerError,
                    ErrorResponse("server_start_failed", "Failed to start server"),
                )
            }

            val updatedResponse =
                transaction { serverRepo.findByName(name)?.toServerResponse() }
                    ?: return@post call.respond(
                        HttpStatusCode.InternalServerError,
                        ErrorResponse("internal_error", "Server not found after update"),
                    )
            call.respond(updatedResponse)
        }

        delete("/{name}") {
            if (call.rejectDynamicServer()) return@delete
            val name =
                call.parameters["name"] ?: return@delete call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val callerUuid =
                call.playerUuid()
                    ?: return@delete call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "X-Player-UUID header is required"),
                    )

            val (role, server) =
                transaction {
                    memberRepo.getRole(name, callerUuid) to serverRepo.findByName(name)
                }
            if (role != ServerRole.OWNER) {
                return@delete call.respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "OWNER権限が必要です"))
            }
            if (server == null) {
                return@delete call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            }

            val containerId = server[Servers.containerId]
            if (containerId != null) {
                try {
                    dockerService.stop(containerId)
                } catch (_: Exception) {
                    // コンテナは既に停止している可能性あり
                }
                try {
                    dockerService.remove(containerId)
                } catch (_: Exception) {
                    // コンテナは既に削除されている可能性あり
                }
            }

            // ワールドデータをアーカイブしてからDBレコードを削除
            ServerArchiver.archive(localDataDir, archiveDir, name)

            transaction {
                serverRepo.delete(name)
                logRepo.log("server_delete", "Server $name deleted", serverName = name)
            }

            call.respondText("Server '$name' deleted", status = HttpStatusCode.OK)
        }

        put("/{name}/settings") {
            val name =
                call.parameters["name"] ?: return@put call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            if (!call.requireServerAccess("mc-$name")) return@put
            val callerUuid =
                call.playerUuid()
                    ?: return@put call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "X-Player-UUID header is required"),
                    )
            val request = call.receive<ServerSettingsRequest>()

            val result =
                transaction {
                    val role = memberRepo.getRole(name, callerUuid)
                    if (role != ServerRole.OWNER && role != ServerRole.ADMIN) {
                        return@transaction "forbidden" to null as ServerResponse?
                    }
                    val serverRow =
                        serverRepo.findByName(name)
                            ?: return@transaction "not_found" to null
                    // クリエイティブサーバー以外ではゲストモードをクリエイティブに設定不可
                    val serverGamemode = GameMode.valueOf(serverRow[Servers.gamemode])
                    if (request.guestGamemode == GameMode.CREATIVE && serverGamemode != GameMode.CREATIVE) {
                        return@transaction "invalid_gamemode" to null
                    }
                    serverRepo.updateSettings(name, request)
                    null to serverRepo.findByName(name)?.toServerResponse()
                }

            val (error, updatedResponse) = result
            when (error) {
                "forbidden" ->
                    call.respond(
                        HttpStatusCode.Forbidden,
                        ErrorResponse("forbidden", "OWNERまたはADMIN権限が必要です"),
                    )

                "not_found" -> call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
                "invalid_gamemode" ->
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("bad_request", "クリエイティブサーバー以外ではクリエイティブモードに設定できません"),
                    )

                else -> {
                    if (updatedResponse == null) {
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            ErrorResponse("internal_error", "Server not found after update"),
                        )
                    } else {
                        call.respond(updatedResponse)
                    }
                }
            }
        }

        get("/{name}/access") {
            if (call.rejectDynamicServer()) return@get
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val playerUuid =
                call.request.queryParameters["player_uuid"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing player_uuid"),
                )
            val password = call.request.queryParameters["password"]

            val accessResult =
                transaction {
                    val server = serverRepo.findByName(name) ?: return@transaction null
                    checkServerAccess(server, name, playerUuid, password, memberRepo, banRepo)
                }

            if (accessResult == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            } else {
                call.respond(accessResult)
            }
        }

        get("/{name}/health") {
            if (call.rejectDynamicServer()) return@get
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val server =
                transaction { serverRepo.findByName(name) } ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse("not_found", "Server not found"),
                )
            val containerId = server[Servers.containerId]
            val healthy = if (containerId != null) dockerService.isHealthy(containerId) else false
            call.respond(mapOf("healthy" to healthy))
        }

        get("/{name}/config") {
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            if (!call.requireServerAccess("mc-$name")) return@get
            val server =
                transaction { serverRepo.findByName(name) } ?: return@get call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse("not_found", "Server not found"),
                )
            call.respond(
                ServerConfigResponse(
                    serverName = name,
                    worldBorderRadius = server[Servers.worldBorderRadius],
                ),
            )
        }

        put("/{name}/world-border") {
            val name =
                call.parameters["name"] ?: return@put call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            if (!call.requireServerAccess("mc-$name")) return@put
            val request = call.receive<WorldBorderUpdateRequest>()
            if (request.radius !in 100..30000) {
                return@put call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "radius must be between 100 and 30000"),
                )
            }
            transaction {
                serverRepo.findByName(name) ?: return@transaction
                serverRepo.updateWorldBorder(name, request.radius)
            }
            call.respondText("OK")
        }

        get("/{name}/like") {
            val name =
                call.parameters["name"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val playerUuid =
                call.request.queryParameters["player_uuid"] ?: return@get call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing player_uuid"),
                )
            val liked = transaction { likeRepo.isLikedBy(playerUuid, name) }
            call.respond(LikeStatusResponse(liked = liked))
        }

        post("/{name}/like") {
            val name =
                call.parameters["name"] ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("bad_request", "Missing server name"),
                )
            val request = call.receive<ToggleLikeRequest>()

            val result =
                transaction {
                    val server = serverRepo.findByName(name) ?: return@transaction null
                    val liked = likeRepo.toggleLike(request.playerUuid, name)
                    val count = likeRepo.getLikeCount(name)
                    if (liked) {
                        milestoneRepo.achieveWithReward(request.playerUuid, MilestoneType.LIKE_SERVER, playerRepo)
                        val ownerUuid = server[Servers.ownerUuid]
                        if (ownerUuid != request.playerUuid) {
                            milestoneRepo.achieveWithReward(ownerUuid, MilestoneType.RECEIVE_LIKE, playerRepo)
                        }
                    }
                    ToggleLikeResponse(liked = liked, likeCount = count)
                }

            if (result == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "Server not found"))
            } else {
                call.respond(result)
            }
        }
    }
}
