package com.dango.paper.gui

import com.dango.common.api.ServerBanResponse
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

class BanGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("BAN管理") {
    private var bans: List<ServerBanResponse> = emptyList()

    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val response = runBlocking { managerClient.listServerBans(serverName) }
                bans = response?.bans ?: emptyList()

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val size = maxOf(((bans.size / 9) + 2) * 9, 27).coerceAtMost(54)
                        val inventory = Bukkit.createInventory(null, size, Component.text(title))

                        if (bans.isEmpty()) {
                            inventory.setItem(4, createItem(Material.PAPER, "BANされたプレイヤーはいません"))
                        } else {
                            for ((index, ban) in bans.withIndex()) {
                                if (index >= size - 9) break
                                val item = ItemStack(Material.BARRIER)
                                item.editMeta { meta ->
                                    meta.displayName(
                                        Component
                                            .text(ban.playerName, NamedTextColor.RED)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                    meta.lore(
                                        listOf(
                                            Component
                                                .text("理由: ${ban.reason}", NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                            Component.empty(),
                                            Component
                                                .text("右クリック: BAN解除", NamedTextColor.YELLOW)
                                                .decoration(TextDecoration.ITALIC, false),
                                        ),
                                    )
                                }
                                inventory.setItem(index, item)
                            }
                        }

                        // Add BAN button
                        inventory.setItem(size - 7, createItem(Material.IRON_AXE, "プレイヤーをBAN"))
                        inventory.setItem(size - 5, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    @Suppress("LongMethod")
    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val slot = event.rawSlot
        val invSize = event.inventory.size

        when {
            slot == invSize - 7 -> { // Add BAN
                player.closeInventory()
                SignInputGui(plugin, "BAN対象のプレイヤー名") { p, targetName ->
                    // After getting name, ask for reason
                    Bukkit.getScheduler().runTask(
                        plugin,
                        Runnable {
                            SignInputGui(plugin, "BAN理由") { p2, reason ->
                                Bukkit.getScheduler().runTaskAsynchronously(
                                    plugin,
                                    Runnable {
                                        val target = runBlocking { managerClient.getPlayerByName(targetName) }
                                        if (target == null) {
                                            p2.sendMessage(
                                                Component.text(
                                                    "プレイヤー '$targetName' が見つかりません。",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@Runnable
                                        }
                                        val success =
                                            runBlocking {
                                                managerClient.banFromServer(
                                                    serverName = serverName,
                                                    uuid = target.uuid,
                                                    bannedBy = p2.uniqueId.toString(),
                                                    reason = reason,
                                                )
                                            }
                                        if (success) {
                                            p2.sendMessage(
                                                Component.text("$targetName をBANしました。", NamedTextColor.GREEN),
                                            )
                                        } else {
                                            p2.sendMessage(Component.text("BANに失敗しました。", NamedTextColor.RED))
                                        }
                                    },
                                )
                            }.open(p)
                        },
                    )
                }.open(player)
            }

            slot == invSize - 5 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, "mc-$serverName"))
            }

            event.isRightClick && slot >= 0 && slot < bans.size -> {
                val ban = bans[slot]
                player.closeInventory()
                guiManager.openPage(
                    player,
                    ConfirmationGui(
                        guiManager = guiManager,
                        message = "${ban.playerName} のBANを解除しますか？",
                        onConfirm = { p ->
                            Bukkit.getScheduler().runTaskAsynchronously(
                                plugin,
                                Runnable {
                                    val success =
                                        runBlocking {
                                            managerClient.unbanFromServer(
                                                serverName,
                                                ban.playerUuid,
                                                p.uniqueId.toString(),
                                            )
                                        }
                                    if (success) {
                                        p.sendMessage(
                                            Component.text(
                                                "${ban.playerName} のBANを解除しました。",
                                                NamedTextColor.GREEN,
                                            ),
                                        )
                                    } else {
                                        p.sendMessage(Component.text("BAN解除に失敗しました。", NamedTextColor.RED))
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
        }
    }
}
