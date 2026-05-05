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

class MoneyGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("残高") {
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val playerInfo = runBlocking { managerClient.getPlayer(player.uniqueId.toString()) }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 54, Component.text(title))

                        // スロット4: 残高表示
                        val balance = playerInfo?.balance ?: 0L
                        val balanceItem = ItemStack(Material.GOLD_INGOT)
                        balanceItem.editMeta { meta ->
                            meta.displayName(
                                Component
                                    .text("残高: \$$balance", NamedTextColor.GOLD)
                                    .decoration(TextDecoration.ITALIC, false),
                            )
                        }
                        inventory.setItem(4, balanceItem)

                        // スロット20: 送金ボタン
                        inventory.setItem(20, createItem(Material.PAPER, "送金", "他のプレイヤーに送金"))

                        // スロット22: 取引履歴ボタン
                        inventory.setItem(22, createItem(Material.BOOK, "取引履歴", "取引履歴を表示"))

                        inventory.setItem(49, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    @Suppress("LongMethod")
    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        when (event.rawSlot) {
            22 -> { // 取引履歴
                player.closeInventory()
                guiManager.openPage(
                    player,
                    TransactionHistoryGui(plugin, guiManager, managerClient, serverName),
                )
            }

            20 -> { // 送金
                player.closeInventory()
                SignInputGui(plugin, "送金先の名前") { p, targetName ->
                    SignInputGui(plugin, "金額を入力") { p2, amountText ->
                        val amount = amountText.toLongOrNull()
                        if (amount == null || amount <= 0) {
                            p2.sendMessage(Component.text("正しい金額を入力してください。", NamedTextColor.RED))
                            return@SignInputGui
                        }
                        // 確認GUI
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                guiManager.openPage(
                                    p2,
                                    ConfirmationGui(
                                        guiManager = guiManager,
                                        message = "${targetName}に\$${amount}を送金しますか？",
                                        onConfirm = { confirmedPlayer ->
                                            Bukkit.getScheduler().runTaskAsynchronously(
                                                plugin,
                                                Runnable {
                                                    val target =
                                                        runBlocking {
                                                            managerClient.getPlayerByName(targetName)
                                                        }
                                                    if (target == null) {
                                                        confirmedPlayer.sendMessage(
                                                            Component.text(
                                                                "プレイヤーが見つかりません。",
                                                                NamedTextColor.RED,
                                                            ),
                                                        )
                                                        return@Runnable
                                                    }
                                                    val result =
                                                        runBlocking {
                                                            managerClient.transfer(
                                                                fromUuid = confirmedPlayer.uniqueId.toString(),
                                                                toUuid = target.uuid,
                                                                amount = amount,
                                                                reason = "送金",
                                                                serverName = serverName,
                                                            )
                                                        }
                                                    if (result?.success == true) {
                                                        confirmedPlayer.sendMessage(
                                                            Component.text(
                                                                "${targetName}に\$${amount}を送金しました。",
                                                                NamedTextColor.GREEN,
                                                            ),
                                                        )
                                                    } else {
                                                        confirmedPlayer.sendMessage(
                                                            Component.text(
                                                                result?.message ?: "送金に失敗しました。",
                                                                NamedTextColor.RED,
                                                            ),
                                                        )
                                                    }
                                                },
                                            )
                                        },
                                        onCancel = { cancelledPlayer ->
                                            cancelledPlayer.sendMessage(
                                                Component.text("送金をキャンセルしました。", NamedTextColor.GRAY),
                                            )
                                        },
                                    ),
                                )
                            },
                        )
                    }.open(p)
                }.open(player)
            }

            49 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            }
        }
    }
}
