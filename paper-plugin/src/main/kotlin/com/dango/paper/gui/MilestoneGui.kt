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

class MilestoneGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
    private var page: Int = 0,
) : GuiPage("マイルストーン") {
    private var milestones: List<com.dango.common.api.MilestoneEntry> = emptyList()
    private var achievedCount: Int = 0
    private var totalCount: Int = 0
    private val pageSize = 36 // スロット9-44

    @Suppress("LongMethod")
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val milestonesResponse =
                    runBlocking { managerClient.getPlayerMilestones(player.uniqueId.toString()) }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 54, Component.text(title))

                        if (milestonesResponse != null) {
                            milestones = milestonesResponse.milestones
                            achievedCount = milestonesResponse.achievedCount
                            totalCount = milestonesResponse.totalCount
                            val totalPages = maxOf(1, (milestones.size + pageSize - 1) / pageSize)

                            // スロット4: 進捗サマリー
                            val summaryItem = ItemStack(Material.BOOK)
                            summaryItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text(
                                            "進捗: $achievedCount/$totalCount (${page + 1}/$totalPages)",
                                            NamedTextColor.GOLD,
                                        ).decoration(TextDecoration.ITALIC, false),
                                )
                            }
                            inventory.setItem(4, summaryItem)

                            // スロット9-44: 各マイルストーン（36個/ページ）
                            val start = page * pageSize
                            val pageMilestones = milestones.drop(start).take(pageSize)
                            pageMilestones.forEachIndexed { index, entry ->
                                val item =
                                    if (entry.achieved) {
                                        val i = ItemStack(Material.LIME_DYE)
                                        i.editMeta { meta ->
                                            meta.displayName(
                                                Component
                                                    .text(entry.displayName, NamedTextColor.GREEN)
                                                    .decoration(TextDecoration.ITALIC, false),
                                            )
                                            meta.lore(
                                                listOf(
                                                    Component
                                                        .text("達成済み", NamedTextColor.GREEN)
                                                        .decoration(TextDecoration.ITALIC, false),
                                                    Component
                                                        .text(
                                                            "達成日時: ${entry.achievedAt ?: "不明"}",
                                                            NamedTextColor.GRAY,
                                                        ).decoration(TextDecoration.ITALIC, false),
                                                ),
                                            )
                                        }
                                        i
                                    } else {
                                        val i = ItemStack(Material.GRAY_DYE)
                                        i.editMeta { meta ->
                                            meta.displayName(
                                                Component
                                                    .text(entry.displayName, NamedTextColor.GRAY)
                                                    .decoration(TextDecoration.ITALIC, false),
                                            )
                                            meta.lore(
                                                listOf(
                                                    Component
                                                        .text("未達成", NamedTextColor.RED)
                                                        .decoration(TextDecoration.ITALIC, false),
                                                    Component
                                                        .text(
                                                            "報酬: \$${entry.milestone.reward}",
                                                            NamedTextColor.YELLOW,
                                                        ).decoration(TextDecoration.ITALIC, false),
                                                ),
                                            )
                                        }
                                        i
                                    }
                                inventory.setItem(9 + index, item)
                            }

                            // ナビゲーション行（スロット45-53）
                            if (page > 0) {
                                inventory.setItem(45, createItem(Material.ARROW, "前のページ"))
                            }
                            if (start + pageSize < milestones.size) {
                                inventory.setItem(53, createItem(Material.ARROW, "次のページ"))
                            }
                        } else {
                            inventory.setItem(4, createItem(Material.BARRIER, "マイルストーン情報の取得に失敗"))
                        }

                        inventory.setItem(49, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        when (event.rawSlot) {
            45 -> {
                if (page > 0) {
                    page--
                    guiManager.openPage(player, this)
                }
            }
            49 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            }
            53 -> {
                if ((page + 1) * pageSize < milestones.size) {
                    page++
                    guiManager.openPage(player, this)
                }
            }
        }
    }
}
