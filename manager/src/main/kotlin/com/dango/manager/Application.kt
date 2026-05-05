package com.dango.manager

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.dango.common.api.ErrorResponse
import com.dango.manager.auth.*
import com.dango.manager.database.*
import com.dango.manager.docker.DockerService
import com.dango.manager.routes.*
import com.dango.manager.scheduler.ArchiveScheduler
import com.dango.manager.scheduler.AutoStopScheduler
import com.dango.manager.scheduler.DynamicServerHealthChecker
import com.dango.manager.scheduler.StaticServerHealthChecker
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.security.MessageDigest
import kotlin.time.Duration.Companion.seconds

private val logger = LoggerFactory.getLogger("com.dango.manager.Application")

@Suppress("LongMethod")
fun main() {
    val dbUrl = System.getenv("DB_URL") ?: "jdbc:postgresql://localhost:5432/dango"
    val dbUser = System.getenv("DB_USER") ?: "dango"
    val dbPassword = System.getenv("DB_PASSWORD") ?: "dango"
    val dockerHost = System.getenv("DOCKER_HOST") ?: "unix:///var/run/docker.sock"
    val dockerNetwork = System.getenv("DOCKER_NETWORK") ?: "dango-net"
    val serverDataDir = System.getenv("SERVER_DATA_DIR") ?: "/data/servers"
    val velocitySecret = System.getenv("VELOCITY_SECRET") ?: ""
    val patchesHostDir = System.getenv("PATCHES_HOST_DIR") ?: ""
    val paperPluginJar = System.getenv("PAPER_PLUGIN_JAR") ?: ""
    val serverDataLocalDir = System.getenv("SERVER_DATA_LOCAL_DIR") ?: "/server-data"
    val localDataDir = System.getenv("LOCAL_DATA_DIR") ?: "/data/servers"
    val archiveDir = System.getenv("ARCHIVE_DIR") ?: "/data/archives"
    DatabaseFactory.init(dbUrl, dbUser, dbPassword)

    val serverTokenService = ServerTokenService(AuthConfig.internalApiKey)
    val minecraftOps = System.getenv("MINECRAFT_OPS") ?: ""
    val worldEditJar = System.getenv("WORLDEDIT_JAR") ?: ""
    val dockerService =
        DockerService(
            dockerHost = dockerHost,
            dataDir = serverDataDir,
            networkName = dockerNetwork,
            velocitySecret = velocitySecret,
            patchesHostDir = patchesHostDir,
            paperPluginJar = paperPluginJar,
            internalApiKey = AuthConfig.internalApiKey,
            minecraftOps = minecraftOps,
            worldEditJar = worldEditJar,
        )
    val serverRepo = ServerRepository()
    val playerRepo = PlayerRepository()
    val logRepo = LogRepository()
    val rankRepo = RankRepository()
    val banRepo = BanRepository()
    val memberRepo = MemberRepository()
    val invitationRepo = InvitationRepository()
    val statsRepo = StatsRepository()
    val shopRepo = ShopRepository()
    val milestoneRepo = MilestoneRepository()
    val likeRepo = LikeRepository()
    val playerSettingsRepo = PlayerSettingsRepository()
    val bonusCodeRepo = BonusCodeRepository(playerRepo)
    val authCodeManager = AuthCodeManager()
    val autoStopScheduler = AutoStopScheduler(serverRepo, dockerService, logRepo)
    val archiveScheduler = ArchiveScheduler(serverRepo, dockerService, logRepo, localDataDir, archiveDir)
    val healthChecker = StaticServerHealthChecker(serverRepo)
    val dynamicHealthChecker = DynamicServerHealthChecker(serverRepo)

    embeddedServer(Netty, port = 8080) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    encodeDefaults = true
                },
            )
        }
        install(StatusPages) {
            exception<Throwable> { call, cause ->
                logger.error("未処理の例外", cause)
                call.respond(
                    io.ktor.http.HttpStatusCode.InternalServerError,
                    ErrorResponse("internal_error", "An internal error occurred"),
                )
            }
        }
        install(RateLimit) {
            register(RateLimitName("auth")) {
                rateLimiter(limit = 5, refillPeriod = 60.seconds)
                requestKey { call ->
                    call.request.local.remoteAddress
                }
            }
        }
        install(Authentication) {
            bearer("internal") {
                authenticate { credential ->
                    val tokenBytes = credential.token.toByteArray(Charsets.UTF_8)
                    val keyBytes = AuthConfig.internalApiKey.toByteArray(Charsets.UTF_8)
                    if (MessageDigest.isEqual(tokenBytes, keyBytes)) {
                        UserIdPrincipal("internal-service")
                    } else {
                        val serverName = serverTokenService.verifyServerToken(credential.token)
                        if (serverName != null) UserIdPrincipal("dynamic-server:$serverName") else null
                    }
                }
            }
            jwt("web") {
                realm = "dango"
                verifier(
                    JWT
                        .require(Algorithm.HMAC256(AuthConfig.jwtSecret))
                        .withIssuer(AuthConfig.jwtIssuer)
                        .withAudience(AuthConfig.jwtAudience)
                        .build(),
                )
                validate { credential ->
                    val uuid = credential.payload.getClaim("uuid")?.asString()
                    if (uuid != null) JWTPrincipal(credential.payload) else null
                }
                challenge { _, _ ->
                    call.respond(HttpStatusCode.Unauthorized, ErrorResponse("unauthorized", "認証が必要です"))
                }
            }
        }
        routing {
            get("/health") { call.respondText("OK") }
            route("/api") {
                // Public API — 認証不要（読み取りのみ）
                route("/public") {
                    serverRoutesPublic(
                        serverRepo,
                        memberRepo,
                        healthChecker,
                        likeRepo,
                        dynamicHealthChecker,
                    )
                    leaderboardRoutes(statsRepo, playerRepo)
                    banRoutesPublic(banRepo)
                    playerRoutesPublic(playerRepo, statsRepo, milestoneRepo)
                }
                // Auth API — 認証不要（認証フロー用）
                route("/auth") {
                    rateLimit(RateLimitName("auth")) {
                        publicAuthRoutes(authCodeManager)
                    }
                }
                // Internal API — APIキー認証
                authenticate("internal") {
                    route("/internal") {
                        serverRoutes(
                            serverRepo,
                            dockerService,
                            logRepo,
                            memberRepo,
                            rankRepo,
                            healthChecker,
                            banRepo,
                            likeRepo,
                            dynamicHealthChecker = dynamicHealthChecker,
                        )
                        playerRoutes(playerRepo, logRepo, rankRepo)
                        logRoutes(logRepo)
                        rankRoutes(rankRepo, playerRepo)
                        memberRoutes(memberRepo)
                        invitationRoutes(invitationRepo, memberRepo)
                        statsRoutes(statsRepo, playerRepo, logRepo, serverRepo, milestoneRepo)
                        shopRoutes(shopRepo, playerRepo, logRepo, milestoneRepo, statsRepo)
                        levelRoutes(statsRepo)
                        milestoneRoutes(milestoneRepo, playerRepo)
                        banRoutes(banRepo, playerRepo, memberRepo)
                        internalAuthRoutes(authCodeManager)
                        codeRoutes(bonusCodeRepo)
                        playerSettingsRoutes(playerSettingsRepo)
                    }
                }
                // Web API — JWT認証（将来のwrite操作用）
                authenticate("web") {
                    route("/web") {
                        webRoutes(
                            playerRepo,
                            statsRepo,
                            serverRepo,
                            memberRepo,
                            serverDataLocalDir,
                            milestoneRepo,
                            likeRepo,
                        )
                    }
                }
            }
        }

        autoStopScheduler.start()
        archiveScheduler.start()
        healthChecker.start()
        dynamicHealthChecker.start()

        // 期限切れ認証コードの定期クリーンアップ
        val cleanupExecutor =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r ->
                Thread(r, "auth-code-cleanup").apply { isDaemon = true }
            }
        cleanupExecutor.scheduleAtFixedRate(
            { authCodeManager.cleanup() },
            60,
            60,
            java.util.concurrent.TimeUnit.SECONDS,
        )

        environment.monitor.subscribe(ApplicationStopped) {
            logger.info("アプリケーションを停止中...")
            cleanupExecutor.shutdown()
            autoStopScheduler.stop()
            archiveScheduler.stop()
            healthChecker.stop()
            dynamicHealthChecker.stop()
        }
    }.start(wait = true)
}
