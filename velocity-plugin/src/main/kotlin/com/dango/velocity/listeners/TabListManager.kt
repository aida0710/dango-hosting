package com.dango.velocity.listeners

import com.velocitypowered.api.proxy.ProxyServer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import java.util.*

class TabListManager(
    private val server: ProxyServer,
) {
    fun updateAllTabLists() {
        val allPlayers = server.allPlayers
        val playerCount = allPlayers.size

        val header =
            Component
                .text()
                .append(Component.text("Dango Hosting for Java Edition", NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.newline())
                .append(Component.text("オンライン: ${playerCount}人", NamedTextColor.GRAY))
                .build()

        val footer = Component.text("hosting.ymg24.org", NamedTextColor.GRAY)

        val serverGroups =
            allPlayers
                .groupBy {
                    it.currentServer.map { s -> s.serverInfo.name }.orElse("???")
                }.toSortedMap()

        var order = 0
        val playerOrders = mutableMapOf<UUID, Int>()
        for ((_, players) in serverGroups) {
            for (p in players.sortedBy { it.username }) {
                playerOrders[p.uniqueId] = order++
            }
        }

        for (player in allPlayers) {
            player.sendPlayerListHeaderAndFooter(header, footer)

            for (entry in player.tabList.entries) {
                val targetPlayer = server.getPlayer(entry.profile.id).orElse(null) ?: continue
                val serverName =
                    targetPlayer.currentServer
                        .map { it.serverInfo.name }
                        .orElse("???")
                val serverColor = getServerColor(serverName)

                entry.setDisplayName(
                    Component
                        .text()
                        .append(Component.text("[$serverName] ", serverColor))
                        .append(Component.text(targetPlayer.username, NamedTextColor.WHITE))
                        .build(),
                )
                entry.setListOrder(playerOrders[entry.profile.id] ?: 999)
            }
        }
    }

    private fun getServerColor(serverName: String): NamedTextColor =
        when (serverName) {
            "lobby" -> NamedTextColor.GREEN
            "master" -> NamedTextColor.GOLD
            else -> NamedTextColor.AQUA
        }
}
