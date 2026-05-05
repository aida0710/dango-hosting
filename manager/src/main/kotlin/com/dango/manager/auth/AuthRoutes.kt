package com.dango.manager.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.dango.common.api.*
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.util.*

fun Route.internalAuthRoutes(authCodeManager: AuthCodeManager) {
    route("/auth") {
        post("/generate-code") {
            val request = call.receive<GenerateCodeRequest>()
            val code = authCodeManager.generateCode(request.playerUuid, request.playerName)
            call.respond(GenerateCodeResponse(code = code))
        }
    }
}

fun Route.publicAuthRoutes(authCodeManager: AuthCodeManager) {
    post("/verify-code") {
        val request = call.receive<VerifyCodeRequest>()
        val pending =
            authCodeManager.verifyCode(request.code)
                ?: return@post call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse("invalid_code", "Invalid or expired code"),
                )

        val token =
            JWT
                .create()
                .withIssuer(AuthConfig.jwtIssuer)
                .withAudience(AuthConfig.jwtAudience)
                .withClaim("uuid", pending.playerUuid)
                .withClaim("name", pending.playerName)
                .withExpiresAt(Date(System.currentTimeMillis() + AuthConfig.jwtExpireHours * 3600_000))
                .sign(Algorithm.HMAC256(AuthConfig.jwtSecret))

        call.respond(
            VerifyCodeResponse(
                token = token,
                playerUuid = pending.playerUuid,
                playerName = pending.playerName,
            ),
        )
    }

    get("/me") {
        val authHeader = call.request.header("Authorization")
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return@get call.respond(
                HttpStatusCode.Unauthorized,
                ErrorResponse("unauthorized", "Missing or invalid Authorization header"),
            )
        }
        val token = authHeader.removePrefix("Bearer ")
        try {
            val verifier =
                JWT
                    .require(Algorithm.HMAC256(AuthConfig.jwtSecret))
                    .withIssuer(AuthConfig.jwtIssuer)
                    .withAudience(AuthConfig.jwtAudience)
                    .build()
            val decoded = verifier.verify(token)
            val uuid = decoded.getClaim("uuid").asString()
            val name = decoded.getClaim("name").asString()
            call.respond(MeResponse(playerUuid = uuid, playerName = name))
        } catch (_: Exception) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ErrorResponse("invalid_token", "Invalid or expired token"),
            )
        }
    }
}
