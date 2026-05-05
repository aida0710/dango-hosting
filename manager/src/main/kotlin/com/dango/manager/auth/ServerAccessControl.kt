package com.dango.manager.auth

import com.dango.common.api.ErrorResponse
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

private const val DYNAMIC_SERVER_PREFIX = "dynamic-server:"

/**
 * Checks if the authenticated principal is a dynamic server.
 * Dynamic servers have UserIdPrincipal with name "dynamic-server:mc-xxx".
 * If so, responds with 403 Forbidden and returns true.
 * Returns false if not a dynamic server (allows request to proceed).
 */
suspend fun RoutingCall.rejectDynamicServer(): Boolean {
    val principal = principal<UserIdPrincipal>()
    if (principal != null && principal.name.startsWith(DYNAMIC_SERVER_PREFIX)) {
        respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "Dynamic servers cannot access this endpoint"))
        return true
    }
    return false
}

/**
 * If the authenticated principal is a dynamic server, validates that the server name matches.
 * Returns true if access is allowed (either not a dynamic server, or server name matches).
 * Returns false if access is denied (responds with 403).
 */
suspend fun RoutingCall.requireServerAccess(serverName: String?): Boolean {
    val principal = principal<UserIdPrincipal>()
    if (principal != null && principal.name.startsWith(DYNAMIC_SERVER_PREFIX)) {
        val allowedServer = principal.name.removePrefix(DYNAMIC_SERVER_PREFIX)
        if (serverName == null || allowedServer != serverName) {
            respond(HttpStatusCode.Forbidden, ErrorResponse("forbidden", "Access denied: server name mismatch"))
            return false
        }
    }
    return true
}
