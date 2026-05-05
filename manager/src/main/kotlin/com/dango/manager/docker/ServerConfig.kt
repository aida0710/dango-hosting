package com.dango.manager.docker

import com.dango.common.models.Difficulty
import com.dango.common.models.GameMode
import com.dango.common.models.ServerTemplate

data class ServerConfig(
    val name: String,
    val port: Int,
    val template: ServerTemplate,
    val gamemode: GameMode,
    val maxPlayers: Int,
    val memoryMb: Int = 8192,
    val difficulty: Difficulty = Difficulty.NORMAL,
)
