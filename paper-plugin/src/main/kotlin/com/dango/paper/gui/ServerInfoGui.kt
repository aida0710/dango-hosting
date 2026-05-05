package com.dango.paper.gui

import com.dango.common.models.ServerStatus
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
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class ServerInfoGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
    private val currentServerName: String,
) : GuiPage("サーバー: $serverName") {
    override fun matches(rawTitle: String): Boolean = rawTitle.startsWith("サーバー: ")

    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val info = runBlocking { managerClient.getServer(serverName) }
                if (info == null) {
                    player.sendMessage(Component.text("サーバー情報の取得に失敗しました。", NamedTextColor.RED))
                    return@Runnable
                }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        val statusColor =
                            when (info.status) {
                                ServerStatus.RUNNING -> NamedTextColor.GREEN
                                ServerStatus.STOPPED -> NamedTextColor.GRAY
                                ServerStatus.CREATING -> NamedTextColor.YELLOW
                                ServerStatus.FAILED -> NamedTextColor.RED
                            }

                        // Server info display (slot 4)
                        val infoItem = ItemStack(Material.BOOK)
                        infoItem.editMeta { meta ->
                            meta.displayName(
                                Component
                                    .text(
                                        serverName,
                                        NamedTextColor.GOLD,
                                    ).decoration(TextDecoration.ITALIC, false),
                            )
                            meta.lore(
                                listOf(
                                    Component
                                        .text("ステータス: ${info.status}", statusColor)
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("テンプレート: ${info.template}", NamedTextColor.GRAY)
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("ゲームモード: ${info.gamemode}", NamedTextColor.GRAY)
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("アクセス: ${info.accessMode}", NamedTextColor.GRAY)
                                        .decoration(TextDecoration.ITALIC, false),
                                    Component
                                        .text("プレイヤー: ${info.playerCount}/${info.maxPlayers}", NamedTextColor.GRAY)
                                        .decoration(TextDecoration.ITALIC, false),
                                ),
                            )
                        }
                        inventory.setItem(4, infoItem)

                        val isOwner = info.ownerUuid == player.uniqueId.toString()

                        // Action buttons
                        if (info.status == ServerStatus.RUNNING) {
                            inventory.setItem(10, createItem(Material.ENDER_PEARL, "参加", "クリックでサーバーに参加"))
                        }
                        if (isOwner && info.status == ServerStatus.STOPPED) {
                            inventory.setItem(12, createItem(Material.LEVER, "起動", "サーバーを起動"))
                        }
                        if (isOwner && info.status == ServerStatus.RUNNING) {
                            inventory.setItem(12, createItem(Material.REDSTONE_TORCH, "停止", "サーバーを停止"))
                        }
                        if (isOwner) {
                            inventory.setItem(14, createItem(Material.TNT, "削除", "サーバーを削除"))
                        }

                        // Back button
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
            10 -> { // Join
                player.closeInventory()
                player.sendMessage(Component.text("'$serverName' に接続中...", NamedTextColor.GREEN))
                val out = ByteArrayOutputStream()
                val data = DataOutputStream(out)
                data.writeUTF("Connect")
                data.writeUTF(serverName)
                player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray())
            }

            12 -> { // Start or Stop
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val info = runBlocking { managerClient.getServer(serverName) }
                        if (info == null) return@Runnable

                        if (info.status == ServerStatus.STOPPED) {
                            player.sendMessage(Component.text("サーバーを起動中...", NamedTextColor.YELLOW))
                            val success =
                                runBlocking { managerClient.startServer(serverName, player.uniqueId.toString()) }
                            if (success) {
                                player.sendMessage(Component.text("サーバーを起動しました。", NamedTextColor.GREEN))
                            } else {
                                player.sendMessage(Component.text("起動に失敗しました。", NamedTextColor.RED))
                            }
                        } else if (info.status == ServerStatus.RUNNING) {
                            player.sendMessage(Component.text("サーバーを停止中...", NamedTextColor.YELLOW))
                            val success =
                                runBlocking { managerClient.stopServer(serverName, player.uniqueId.toString()) }
                            if (success) {
                                player.sendMessage(Component.text("サーバーを停止しました。", NamedTextColor.GREEN))
                            } else {
                                player.sendMessage(Component.text("停止に失敗しました。", NamedTextColor.RED))
                            }
                        }
                    },
                )
            }

            14 -> { // Delete
                player.closeInventory()
                guiManager.openPage(
                    player,
                    ConfirmationGui(
                        guiManager = guiManager,
                        message = "サーバー '$serverName' を削除しますか？",
                        onConfirm = { p ->
                            Bukkit.getScheduler().runTaskAsynchronously(
                                plugin,
                                Runnable {
                                    val success =
                                        runBlocking { managerClient.deleteServer(serverName, p.uniqueId.toString()) }
                                    if (success) {
                                        p.sendMessage(
                                            Component.text(
                                                "サーバー '$serverName' を削除しました。",
                                                NamedTextColor.GREEN,
                                            ),
                                        )
                                    } else {
                                        p.sendMessage(Component.text("削除に失敗しました。", NamedTextColor.RED))
                                    }
                                },
                            )
                        },
                        onCancel = { p ->
                            p.sendMessage(Component.text("キャンセルしました。", NamedTextColor.GRAY))
                        },
                    ),
                )
            }

            22 -> { // Back
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, currentServerName))
            }
        }
    }
}
