package com.dango.paper.commands

import com.dango.common.api.MilestoneType
import com.dango.common.api.ShopItemResponse
import com.dango.common.api.ShopTransactionRequest
import com.dango.paper.ManagerClient
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class ShopCommand(
    private val plugin: JavaPlugin,
    private val managerClient: ManagerClient,
) : CommandExecutor,
    Listener {
    companion object {
        private const val SHOP_TITLE = "Shop"
    }

    private val playerShopItems = ConcurrentHashMap<UUID, List<ShopItemResponse>>()

    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean {
        if (sender !is Player) {
            sender.sendMessage(Component.text("プレイヤーのみ使用できます。", NamedTextColor.RED))
            return true
        }

        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val items = runBlocking { managerClient.getShopItems() }
                if (items == null) {
                    sender.sendMessage(Component.text("ショップの読み込みに失敗しました。", NamedTextColor.RED))
                    return@Runnable
                }

                playerShopItems[sender.uniqueId] = items.items

                // マイルストーン: ショップを使った
                val milestoneResult =
                    runBlocking { managerClient.achieveMilestone(sender.uniqueId.toString(), MilestoneType.USE_SHOP) }
                if (milestoneResult?.achieved == true) {
                    sender.sendMessage(
                        Component.text(
                            "マイルストーン達成: ${milestoneResult.milestone.displayName}！(+$${milestoneResult.reward})",
                            NamedTextColor.GOLD,
                        ),
                    )
                }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        openShopGui(sender)
                    },
                )
            },
        )
        return true
    }

    private fun openShopGui(player: Player) {
        val items = playerShopItems[player.uniqueId] ?: return
        val size = ((items.size / 9) + 1).coerceAtMost(6) * 9
        val inventory = Bukkit.createInventory(null, size, Component.text(SHOP_TITLE))

        for ((index, item) in items.withIndex()) {
            if (index >= size) break
            val material = Material.matchMaterial(item.itemId) ?: Material.BARRIER
            val stack = ItemStack(material)
            val meta = stack.itemMeta
            val lore = mutableListOf<Component>()
            if (item.buyPrice != null) {
                lore.add(Component.text("購入: \$${item.buyPrice}", NamedTextColor.GREEN))
            }
            if (item.sellPrice != null) {
                lore.add(Component.text("売却: \$${item.sellPrice}", NamedTextColor.YELLOW))
            }
            lore.add(Component.text("左クリック: 購入 / 右クリック: 売却", NamedTextColor.GRAY))
            meta.lore(lore)
            stack.itemMeta = meta
            inventory.setItem(index, stack)
        }

        player.openInventory(inventory)
    }

    @Suppress("LongMethod", "ReturnCount")
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val title = event.view.title()
        if (title != Component.text(SHOP_TITLE)) return

        event.isCancelled = true
        val player = event.whoClicked as? Player ?: return
        val slot = event.rawSlot
        val items = playerShopItems[player.uniqueId] ?: return
        if (slot < 0 || slot >= items.size) return

        val item = items[slot]
        val serverName = player.world.name

        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                if (event.isLeftClick) {
                    val buyPrice = item.buyPrice
                    if (buyPrice == null) {
                        player.sendMessage(Component.text("このアイテムは購入できません。", NamedTextColor.RED))
                        return@Runnable
                    }
                    val request =
                        ShopTransactionRequest(
                            playerUuid = player.uniqueId.toString(),
                            itemId = item.itemId,
                            quantity = 1,
                            serverName = serverName,
                        )
                    val response = runBlocking { managerClient.buyItem(request) }
                    if (response?.success == true) {
                        val material = Material.matchMaterial(item.itemId) ?: return@Runnable
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                player.inventory.addItem(ItemStack(material))
                            },
                        )
                        player.sendMessage(
                            Component
                                .text("購入しました: ", NamedTextColor.GREEN)
                                .append(Component.text(item.itemId, NamedTextColor.WHITE))
                                .append(Component.text(" (残高: \$${response.newBalance})", NamedTextColor.GRAY)),
                        )
                    } else {
                        player.sendMessage(
                            Component.text(
                                response?.message ?: "購入に失敗しました。",
                                NamedTextColor.RED,
                            ),
                        )
                    }
                } else if (event.isRightClick) {
                    val sellPrice = item.sellPrice
                    if (sellPrice == null) {
                        player.sendMessage(Component.text("このアイテムは売却できません。", NamedTextColor.RED))
                        return@Runnable
                    }
                    val material = Material.matchMaterial(item.itemId)
                    if (material == null) {
                        player.sendMessage(Component.text("無効なアイテムです。", NamedTextColor.RED))
                        return@Runnable
                    }

                    val hasItem = player.inventory.contains(material)
                    if (!hasItem) {
                        player.sendMessage(Component.text("このアイテムを持っていません。", NamedTextColor.RED))
                        return@Runnable
                    }

                    val request =
                        ShopTransactionRequest(
                            playerUuid = player.uniqueId.toString(),
                            itemId = item.itemId,
                            quantity = 1,
                            serverName = serverName,
                        )
                    val response = runBlocking { managerClient.sellItem(request) }
                    if (response?.success == true) {
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                player.inventory.removeItem(ItemStack(material))
                            },
                        )
                        player.sendMessage(
                            Component
                                .text("売却しました: ", NamedTextColor.YELLOW)
                                .append(Component.text(item.itemId, NamedTextColor.WHITE))
                                .append(Component.text(" (残高: \$${response.newBalance})", NamedTextColor.GRAY)),
                        )
                    } else {
                        player.sendMessage(
                            Component.text(
                                response?.message ?: "売却に失敗しました。",
                                NamedTextColor.RED,
                            ),
                        )
                    }
                }
            },
        )
    }

    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val title = event.view.title()
        if (title != Component.text(SHOP_TITLE)) return
        val player = event.player as? Player ?: return
        playerShopItems.remove(player.uniqueId)
    }
}
