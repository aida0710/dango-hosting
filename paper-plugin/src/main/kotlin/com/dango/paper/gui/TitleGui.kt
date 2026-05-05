package com.dango.paper.gui

import com.dango.paper.ManagerClient
import com.dango.paper.gui.MainMenuGui.Companion.createItem
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class TitleGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("称号") {
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val playerInfo = runBlocking { managerClient.getPlayer(player.uniqueId.toString()) }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        val currentTitle = playerInfo?.title
                        val titleItem = ItemStack(Material.NAME_TAG)
                        titleItem.editMeta { meta ->
                            meta.displayName(
                                Component
                                    .text(
                                        if (currentTitle != null) "現在の称号: $currentTitle" else "称号なし",
                                        NamedTextColor.WHITE,
                                    ).decoration(TextDecoration.ITALIC, false),
                            )
                        }
                        inventory.setItem(4, titleItem)

                        inventory.setItem(11, createItem(Material.WRITABLE_BOOK, "称号を設定", "コスト: \$1000"))
                        if (currentTitle != null) {
                            inventory.setItem(15, createItem(Material.LAVA_BUCKET, "称号をクリア"))
                        }

                        inventory.setItem(22, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        when (event.rawSlot) {
            11 -> { // Set title
                player.closeInventory()
                SignInputGui(plugin, "称号を入力") { p, text ->
                    if (text.length > 8) {
                        p.sendMessage(Component.text("称号は8文字以内にしてください。", NamedTextColor.RED))
                        return@SignInputGui
                    }
                    Bukkit.getScheduler().runTaskAsynchronously(
                        plugin,
                        Runnable {
                            val result = runBlocking { managerClient.setTitle(p.uniqueId.toString(), text) }
                            if (result?.success == true) {
                                p.sendMessage(
                                    Component.text("称号を '${result.title}' に設定しました。", NamedTextColor.GREEN),
                                )
                            } else {
                                p.sendMessage(
                                    Component.text(
                                        result?.message ?: "称号の設定に失敗しました。",
                                        NamedTextColor.RED,
                                    ),
                                )
                            }
                        },
                    )
                }.open(player)
            }

            15 -> { // Clear title
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val success = runBlocking { managerClient.removeTitle(player.uniqueId.toString()) }
                        if (success) {
                            player.sendMessage(Component.text("称号をクリアしました。", NamedTextColor.GREEN))
                        } else {
                            player.sendMessage(Component.text("称号のクリアに失敗しました。", NamedTextColor.RED))
                        }
                    },
                )
            }

            22 -> guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
        }
    }
}
