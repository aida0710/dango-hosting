package com.dango.paper.gui

import com.dango.common.api.InvitationResponse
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

class InvitationsGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("招待一覧") {
    private var invitations: List<InvitationResponse> = emptyList()

    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val response = runBlocking { managerClient.getInvitations(player.uniqueId.toString()) }
                invitations = response?.invitations ?: emptyList()

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val size = maxOf(((invitations.size / 9) + 2) * 9, 27).coerceAtMost(54)
                        val inventory = Bukkit.createInventory(null, size, Component.text(title))

                        if (invitations.isEmpty()) {
                            inventory.setItem(4, createItem(Material.PAPER, "招待はありません"))
                        } else {
                            for ((index, inv) in invitations.withIndex()) {
                                if (index >= size - 9) break
                                val item = ItemStack(Material.WRITABLE_BOOK)
                                item.editMeta { meta ->
                                    meta.displayName(
                                        Component
                                            .text("${inv.serverName} (#${inv.id})", NamedTextColor.WHITE)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                    meta.lore(
                                        listOf(
                                            Component
                                                .text("招待者: ${inv.inviterName}", NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                            Component
                                                .text("役割: ${inv.role}", NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                            Component.empty(),
                                            Component
                                                .text("左クリック: 承諾 / 右クリック: 辞退", NamedTextColor.YELLOW)
                                                .decoration(TextDecoration.ITALIC, false),
                                        ),
                                    )
                                }
                                inventory.setItem(index, item)
                            }
                        }

                        inventory.setItem(size - 5, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val slot = event.rawSlot

        val invSize = event.inventory.size
        if (slot == invSize - 5) {
            player.closeInventory()
            guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            return
        }

        if (slot < 0 || slot >= invitations.size) return
        val inv = invitations[slot]

        if (event.isLeftClick) {
            player.closeInventory()
            Bukkit.getScheduler().runTaskAsynchronously(
                plugin,
                Runnable {
                    val success = runBlocking { managerClient.acceptInvitation(inv.id, player.uniqueId.toString()) }
                    if (success) {
                        player.sendMessage(
                            Component.text(
                                "'${inv.serverName}' への招待を承諾しました！",
                                NamedTextColor.GREEN,
                            ),
                        )
                    } else {
                        player.sendMessage(Component.text("招待の承諾に失敗しました。", NamedTextColor.RED))
                    }
                },
            )
        } else if (event.isRightClick) {
            player.closeInventory()
            Bukkit.getScheduler().runTaskAsynchronously(
                plugin,
                Runnable {
                    val success = runBlocking { managerClient.declineInvitation(inv.id, player.uniqueId.toString()) }
                    if (success) {
                        player.sendMessage(Component.text("招待を辞退しました。", NamedTextColor.YELLOW))
                    } else {
                        player.sendMessage(Component.text("招待の辞退に失敗しました。", NamedTextColor.RED))
                    }
                },
            )
        }
    }
}
