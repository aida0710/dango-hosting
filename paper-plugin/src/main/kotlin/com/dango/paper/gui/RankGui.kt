package com.dango.paper.gui

import com.dango.common.client.RankUpResult
import com.dango.common.models.Rank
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

class RankGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("ランク") {
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val rankInfo = runBlocking { managerClient.getRank(player.uniqueId.toString()) }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        if (rankInfo != null) {
                            val rankMaterial =
                                when (rankInfo.rank) {
                                    Rank.FREE -> Material.IRON_INGOT
                                    Rank.PREMIUM -> Material.GOLD_INGOT
                                    Rank.VIP -> Material.DIAMOND
                                }
                            val rankColor =
                                when (rankInfo.rank) {
                                    Rank.FREE -> NamedTextColor.GRAY
                                    Rank.PREMIUM -> NamedTextColor.GOLD
                                    Rank.VIP -> NamedTextColor.AQUA
                                }

                            val rankItem = ItemStack(rankMaterial)
                            rankItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text("現在のランク: ${rankInfo.rank}", rankColor)
                                        .decoration(TextDecoration.ITALIC, false),
                                )
                                meta.lore(
                                    listOf(
                                        Component
                                            .text(
                                                "サーバー: ${rankInfo.currentServers}/${rankInfo.maxServers}",
                                                NamedTextColor.GRAY,
                                            ).decoration(TextDecoration.ITALIC, false),
                                    ),
                                )
                            }
                            inventory.setItem(4, rankItem)

                            // Rank up button
                            val nextRank = rankInfo.rank.next()
                            if (nextRank != null) {
                                val upgradeItem = ItemStack(Material.EXPERIENCE_BOTTLE)
                                upgradeItem.editMeta { meta ->
                                    meta.displayName(
                                        Component
                                            .text("ランクアップ → ${nextRank.name}", NamedTextColor.GREEN)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                    meta.lore(
                                        listOf(
                                            Component
                                                .text("コスト: \$${nextRank.upgradeCost}", NamedTextColor.YELLOW)
                                                .decoration(TextDecoration.ITALIC, false),
                                            Component
                                                .text("サーバー上限: ${nextRank.maxServers}", NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                        ),
                                    )
                                }
                                inventory.setItem(13, upgradeItem)
                            } else {
                                inventory.setItem(13, createItem(Material.NETHER_STAR, "最高ランクです！"))
                            }
                        } else {
                            inventory.setItem(4, createItem(Material.BARRIER, "ランク情報の取得に失敗"))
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
            13 -> { // Rank up
                player.closeInventory()
                guiManager.openPage(
                    player,
                    ConfirmationGui(
                        guiManager = guiManager,
                        message = "ランクアップしますか？",
                        onConfirm = { p ->
                            Bukkit.getScheduler().runTaskAsynchronously(
                                plugin,
                                Runnable {
                                    when (
                                        val result =
                                            runBlocking { managerClient.purchaseRankUp(p.uniqueId.toString()) }
                                    ) {
                                        is RankUpResult.Success -> {
                                            p.sendMessage(
                                                Component.text(
                                                    "ランクアップしました！ 新ランク: ${result.response.rank}",
                                                    NamedTextColor.GREEN,
                                                ),
                                            )
                                        }

                                        is RankUpResult.MaxRank -> {
                                            p.sendMessage(
                                                Component.text(
                                                    "すでに最高ランクに到達しています！",
                                                    NamedTextColor.AQUA,
                                                ),
                                            )
                                        }

                                        is RankUpResult.InsufficientBalance -> {
                                            p.sendMessage(Component.text("残高が不足しています。", NamedTextColor.RED))
                                        }

                                        is RankUpResult.Error -> {
                                            p.sendMessage(
                                                Component.text(
                                                    "ランクアップに失敗しました。",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                        }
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

            22 -> guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
        }
    }
}
