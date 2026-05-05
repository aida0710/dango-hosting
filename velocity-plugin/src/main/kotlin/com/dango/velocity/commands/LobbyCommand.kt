package com.dango.velocity.commands

import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger

class LobbyCommand(
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()

        if (source !is Player) {
            source.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return
        }

        val lobbyServer = server.getServer("lobby").orElse(null)
        if (lobbyServer == null) {
            source.sendMessage(Component.text("ロビーサーバーが利用できません。", NamedTextColor.RED))
            return
        }

        val currentServer = source.currentServer.orElse(null)
        if (currentServer != null && currentServer.serverInfo.name == "lobby") {
            source.sendMessage(Component.text("すでにロビーにいます。", NamedTextColor.YELLOW))
            return
        }

        source.sendMessage(Component.text("ロビーに移動中...", NamedTextColor.GREEN))
        source.createConnectionRequest(lobbyServer).fireAndForget()
    }
}
