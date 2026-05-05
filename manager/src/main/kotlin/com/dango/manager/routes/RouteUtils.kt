package com.dango.manager.routes

import io.ktor.server.application.*

fun ApplicationCall.playerUuid(): String? = request.headers["X-Player-UUID"]
