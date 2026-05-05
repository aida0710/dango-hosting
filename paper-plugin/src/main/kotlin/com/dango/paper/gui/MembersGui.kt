package com.dango.paper.gui

import com.dango.common.api.MemberResponse
import com.dango.common.models.ServerRole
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

class MembersGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("メンバー管理") {
    private var members: List<MemberResponse> = emptyList()
    private var callerIsOwner: Boolean = false

    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val response = runBlocking { managerClient.getMembers(serverName) }
                members = response?.members ?: emptyList()
                callerIsOwner =
                    members.any { it.playerUuid == player.uniqueId.toString() && it.role == ServerRole.OWNER }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val size = maxOf(((members.size / 9) + 2) * 9, 27).coerceAtMost(54)
                        val inventory = Bukkit.createInventory(null, size, Component.text(title))

                        if (members.isEmpty()) {
                            inventory.setItem(4, createItem(Material.PAPER, "メンバーはいません"))
                        } else {
                            for ((index, m) in members.withIndex()) {
                                if (index >= size - 9) break
                                val roleColor =
                                    when (m.role) {
                                        ServerRole.OWNER -> NamedTextColor.RED
                                        ServerRole.ADMIN -> NamedTextColor.GOLD
                                        ServerRole.MEMBER -> NamedTextColor.GREEN
                                        ServerRole.GUEST -> NamedTextColor.GRAY
                                    }
                                val item = ItemStack(Material.PLAYER_HEAD)
                                item.editMeta { meta ->
                                    meta.displayName(
                                        Component
                                            .text(m.playerName, NamedTextColor.WHITE)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                    val lore =
                                        mutableListOf(
                                            Component
                                                .text("役割: ${m.role}", roleColor)
                                                .decoration(TextDecoration.ITALIC, false),
                                        )
                                    if (m.role != ServerRole.OWNER) {
                                        if (callerIsOwner) {
                                            val newRole =
                                                if (m.role == ServerRole.ADMIN) ServerRole.MEMBER else ServerRole.ADMIN
                                            lore.add(
                                                Component
                                                    .text("左クリック: ${newRole}に変更", NamedTextColor.AQUA)
                                                    .decoration(TextDecoration.ITALIC, false),
                                            )
                                        }
                                        lore.add(
                                            Component
                                                .text("右クリック: キック", NamedTextColor.RED)
                                                .decoration(TextDecoration.ITALIC, false),
                                        )
                                    }
                                    meta.lore(lore)
                                }
                                inventory.setItem(index, item)
                            }
                        }

                        // Invite button
                        inventory.setItem(size - 7, createItem(Material.EMERALD, "プレイヤーを招待"))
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
            slot == invSize - 7 -> { // Invite
                player.closeInventory()
                SignInputGui(plugin, "プレイヤー名入力") { p, targetName ->
                    Bukkit.getScheduler().runTaskAsynchronously(
                        plugin,
                        Runnable {
                            val target = runBlocking { managerClient.getPlayerByName(targetName) }
                            if (target == null) {
                                p.sendMessage(
                                    Component.text(
                                        "プレイヤー '$targetName' が見つかりません。",
                                        NamedTextColor.RED,
                                    ),
                                )
                                return@Runnable
                            }
                            val success =
                                runBlocking {
                                    managerClient.createInvitation(
                                        serverName,
                                        p.uniqueId.toString(),
                                        target.uuid,
                                        ServerRole.MEMBER,
                                    )
                                }
                            if (success) {
                                p.sendMessage(Component.text("$targetName を招待しました。", NamedTextColor.GREEN))
                            } else {
                                p.sendMessage(Component.text("招待の送信に失敗しました。", NamedTextColor.RED))
                            }
                        },
                    )
                }.open(player)
            }

            slot == invSize - 5 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, "mc-$serverName"))
            }

            event.isLeftClick && callerIsOwner && slot >= 0 && slot < members.size -> {
                val member = members[slot]
                if (member.role == ServerRole.OWNER) return
                val newRole = if (member.role == ServerRole.ADMIN) ServerRole.MEMBER else ServerRole.ADMIN
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val success =
                            runBlocking {
                                managerClient.updateMemberRole(
                                    serverName,
                                    member.playerUuid,
                                    newRole,
                                    player.uniqueId.toString(),
                                )
                            }
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "${member.playerName} の役割を $newRole に変更しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("役割の変更に失敗しました。", NamedTextColor.RED))
                        }
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable { open(player) },
                        )
                    },
                )
            }

            event.isRightClick && slot >= 0 && slot < members.size -> {
                val member = members[slot]
                if (member.role == ServerRole.OWNER) return
                player.closeInventory()
                guiManager.openPage(
                    player,
                    ConfirmationGui(
                        guiManager = guiManager,
                        message = "${member.playerName} をキックしますか？",
                        onConfirm = { p ->
                            Bukkit.getScheduler().runTaskAsynchronously(
                                plugin,
                                Runnable {
                                    val success =
                                        runBlocking {
                                            managerClient.removeMember(
                                                serverName,
                                                member.playerUuid,
                                                p.uniqueId.toString(),
                                            )
                                        }
                                    if (success) {
                                        p.sendMessage(
                                            Component.text(
                                                "${member.playerName} をキックしました。",
                                                NamedTextColor.GREEN,
                                            ),
                                        )
                                    } else {
                                        p.sendMessage(Component.text("キックに失敗しました。", NamedTextColor.RED))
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
