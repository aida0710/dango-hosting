package com.dango.paper.gui

import com.dango.common.api.TransactionHistoryEntry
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

class TransactionHistoryGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
    private var page: Int = 0,
) : GuiPage("取引履歴") {
    private var transactions: List<TransactionHistoryEntry> = emptyList()
    private val pageSize = 36 // スロット9-44

    @Suppress("LongMethod")
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val history =
                    runBlocking {
                        managerClient.getTransactionHistory(player.uniqueId.toString(), limit = 999)
                    }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 54, Component.text(title))

                        if (history != null) {
                            transactions = history.transactions
                            val totalPages = maxOf(1, (transactions.size + pageSize - 1) / pageSize)

                            // スロット4: サマリー
                            val summaryItem = ItemStack(Material.BOOK)
                            summaryItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text(
                                            "取引履歴 (${page + 1}/$totalPages)",
                                            NamedTextColor.GOLD,
                                        ).decoration(TextDecoration.ITALIC, false),
                                )
                            }
                            inventory.setItem(4, summaryItem)

                            // スロット9-44: 取引アイテム
                            val start = page * pageSize
                            val pageTransactions = transactions.drop(start).take(pageSize)
                            pageTransactions.forEachIndexed { index, entry ->
                                val isIncome = entry.amount > 0
                                val material = if (isIncome) Material.LIME_DYE else Material.RED_DYE
                                val color = if (isIncome) NamedTextColor.GREEN else NamedTextColor.RED
                                val sign = if (isIncome) "+" else ""
                                val item = ItemStack(material)
                                item.editMeta { meta ->
                                    meta.displayName(
                                        Component
                                            .text("$sign\$${entry.amount}", color)
                                            .decoration(TextDecoration.ITALIC, false),
                                    )
                                    val loreList =
                                        mutableListOf(
                                            Component
                                                .text(entry.reason, NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                            Component
                                                .text("残高: \$${entry.balanceAfter}", NamedTextColor.GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                        )
                                    if (entry.serverName != null) {
                                        loreList.add(
                                            Component
                                                .text("サーバー: ${entry.serverName}", NamedTextColor.DARK_GRAY)
                                                .decoration(TextDecoration.ITALIC, false),
                                        )
                                    }
                                    meta.lore(loreList)
                                }
                                inventory.setItem(9 + index, item)
                            }

                            // ナビゲーション
                            if (page > 0) {
                                inventory.setItem(45, createItem(Material.ARROW, "前のページ"))
                            }
                            if (start + pageSize < transactions.size) {
                                inventory.setItem(53, createItem(Material.ARROW, "次のページ"))
                            }
                        } else {
                            inventory.setItem(4, createItem(Material.BARRIER, "取引履歴の取得に失敗"))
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
                guiManager.openPage(player, MoneyGui(plugin, guiManager, managerClient, serverName))
            }
            53 -> {
                if ((page + 1) * pageSize < transactions.size) {
                    page++
                    guiManager.openPage(player, this)
                }
            }
        }
    }
}
