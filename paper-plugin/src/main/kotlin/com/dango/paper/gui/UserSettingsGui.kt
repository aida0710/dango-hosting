package com.dango.paper.gui

import com.dango.common.api.PlayerSettingsUpdateRequest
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

class UserSettingsGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("ユーザー設定") {
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val settings =
                    runBlocking {
                        managerClient.getPlayerSettings(player.uniqueId.toString())
                    }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        val showMenuItem = settings?.showMenuItem ?: true
                        val material = if (showMenuItem) Material.LIME_DYE else Material.RED_DYE
                        val statusText = if (showMenuItem) "ON" else "OFF"
                        val statusColor = if (showMenuItem) NamedTextColor.GREEN else NamedTextColor.RED

                        val item = ItemStack(material)
                        item.editMeta { meta ->
                            meta.displayName(
                                Component
                                    .text("メニューアイテム", NamedTextColor.WHITE)
                                    .decoration(TextDecoration.ITALIC, false),
                            )
                            meta.lore(
                                listOf(
                                    Component
                                        .text("状態: ", NamedTextColor.GRAY)
                                        .append(Component.text(statusText, statusColor))
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("クリックで切替", NamedTextColor.YELLOW)
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("ネザースターの配布を切り替えます", NamedTextColor.GRAY)
                                        .decoration(TextDecoration.ITALIC, false),
                                ),
                            )
                        }
                        inventory.setItem(13, item)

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
            13 -> {
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val current =
                            runBlocking {
                                managerClient.getPlayerSettings(player.uniqueId.toString())
                            }
                        val newValue = !(current?.showMenuItem ?: true)
                        val result =
                            runBlocking {
                                managerClient.updatePlayerSettings(
                                    player.uniqueId.toString(),
                                    PlayerSettingsUpdateRequest(showMenuItem = newValue),
                                )
                            }
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                if (result != null) {
                                    com.dango.paper.listeners.MenuItemListener.setMenuItemDisabled(
                                        player.uniqueId,
                                        !newValue,
                                    )
                                    if (newValue) {
                                        com.dango.paper.listeners.MenuItemListener
                                            .giveMenuItem(player)
                                        player.sendMessage(
                                            Component.text("メニューアイテムを有効にしました。", NamedTextColor.GREEN),
                                        )
                                    } else {
                                        com.dango.paper.listeners.MenuItemListener
                                            .removeMenuItem(player)
                                        player.sendMessage(
                                            Component.text("メニューアイテムを無効にしました。", NamedTextColor.YELLOW),
                                        )
                                    }
                                } else {
                                    player.sendMessage(
                                        Component.text("設定の変更に失敗しました。", NamedTextColor.RED),
                                    )
                                }
                                guiManager.openPage(
                                    player,
                                    UserSettingsGui(plugin, guiManager, managerClient, serverName),
                                )
                            },
                        )
                    },
                )
            }

            22 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            }
        }
    }
}
