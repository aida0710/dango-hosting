package com.dango.paper.commands

import com.dango.paper.ManagerClient
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class CodeCommand(
    private val plugin: JavaPlugin,
    private val managerClient: ManagerClient,
) : CommandExecutor {
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean {
        if (sender !is Player) {
            sender.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return true
        }

        if (args.isEmpty()) {
            sender.sendMessage(Component.text("使い方: /dangocode <コード>", NamedTextColor.YELLOW))
            return true
        }

        val code = args[0]
        val player = sender

        plugin.server.scheduler.runTaskAsynchronously(
            plugin,
            Runnable {
                val response =
                    runBlocking {
                        managerClient.redeemCode(player.uniqueId.toString(), code)
                    }

                plugin.server.scheduler.runTask(
                    plugin,
                    Runnable {
                        if (response == null) {
                            player.sendMessage(Component.text("コードの引き換えに失敗しました。", NamedTextColor.RED))
                            return@Runnable
                        }

                        if (!response.success) {
                            player.sendMessage(Component.text(response.message, NamedTextColor.RED))
                            return@Runnable
                        }

                        player.sendMessage(Component.text(response.message, NamedTextColor.GREEN))

                        if (response.currency > 0) {
                            player.sendMessage(
                                Component.text("  +${response.currency} コイン", NamedTextColor.GOLD),
                            )
                        }

                        for (bonusItem in response.items) {
                            val material = Material.matchMaterial(bonusItem.materialId) ?: continue
                            val itemStack = ItemStack(material, bonusItem.amount)
                            val displayName = bonusItem.displayName
                            if (displayName != null) {
                                itemStack.editMeta { meta ->
                                    meta.displayName(
                                        LegacyComponentSerializer
                                            .legacySection()
                                            .deserialize(displayName)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                }
                            }
                            val leftover = player.inventory.addItem(itemStack)
                            for (item in leftover.values) {
                                player.world.dropItemNaturally(player.location, item)
                            }
                            val displayText = displayName ?: material.name
                            player.sendMessage(
                                Component.text("  +${bonusItem.amount}x $displayText", NamedTextColor.AQUA),
                            )
                        }
                    },
                )
            },
        )

        return true
    }
}
