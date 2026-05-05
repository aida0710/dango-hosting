package com.dango.paper.listeners

import com.dango.common.api.MilestoneType
import com.dango.paper.ManagerClient
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerChangedWorldEvent
import org.bukkit.plugin.java.JavaPlugin

class DimensionListener(
    private val plugin: JavaPlugin,
    private val managerClient: ManagerClient,
) : Listener {
    @EventHandler
    fun onWorldChange(event: PlayerChangedWorldEvent) {
        val player = event.player
        val worldName = player.world.name.lowercase()

        val milestone =
            when {
                worldName.contains("nether") -> MilestoneType.VISIT_NETHER
                worldName.contains("the_end") -> MilestoneType.VISIT_END
                else -> return
            }

        plugin.server.scheduler.runTaskAsynchronously(
            plugin,
            Runnable {
                runBlocking {
                    val result = managerClient.achieveMilestone(player.uniqueId.toString(), milestone)
                    if (result?.achieved == true) {
                        player.sendMessage(
                            Component.text(
                                "マイルストーン達成: ${result.milestone.displayName}！(+\$${result.reward})",
                                NamedTextColor.GOLD,
                            ),
                        )
                    }
                }
            },
        )
    }
}
