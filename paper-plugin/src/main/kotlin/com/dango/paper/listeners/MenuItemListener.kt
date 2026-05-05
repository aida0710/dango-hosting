package com.dango.paper.listeners

import com.dango.common.models.GameMode
import com.dango.paper.ManagerClient
import com.dango.paper.gui.GuiManager
import com.dango.paper.gui.MainMenuGui
import com.dango.paper.npc.TutorialWalkthrough
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCreativeEvent
import org.bukkit.event.player.*
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MenuItemListener(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
    private val walkthrough: TutorialWalkthrough? = null,
) : Listener {
    companion object {
        const val MENU_SLOT = 8 // ホットバー9番目（0始まり）
        private val MENU_KEY = NamespacedKey("dango", "menu_item")

        // メニューアイテム非表示プレイヤーのキャッシュ
        private val menuItemDisabled = ConcurrentHashMap<UUID, Boolean>()

        fun createMenuItem(): ItemStack {
            val item = ItemStack(Material.NETHER_STAR)
            item.editMeta { meta ->
                meta.displayName(
                    Component
                        .text("メニュー", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false),
                )
                meta.lore(
                    listOf(
                        Component
                            .text("クリックでメニューを開く", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    ),
                )
                meta.persistentDataContainer.set(MENU_KEY, PersistentDataType.BYTE, 1.toByte())
            }
            return item
        }

        fun isMenuItem(item: ItemStack?): Boolean {
            if (item == null || item.type != Material.NETHER_STAR) return false
            val meta = item.itemMeta ?: return false
            return meta.persistentDataContainer.has(MENU_KEY, PersistentDataType.BYTE)
        }

        fun giveMenuItem(player: Player) {
            player.inventory.setItem(MENU_SLOT, createMenuItem())
        }

        fun removeMenuItem(player: Player) {
            val item = player.inventory.getItem(MENU_SLOT)
            if (isMenuItem(item)) {
                player.inventory.setItem(MENU_SLOT, null)
            }
        }

        fun setMenuItemDisabled(
            playerUuid: UUID,
            disabled: Boolean,
        ) {
            menuItemDisabled[playerUuid] = disabled
        }

        fun isMenuItemDisabled(playerUuid: UUID): Boolean = menuItemDisabled[playerUuid] == true

        fun clearCache(playerUuid: UUID) {
            menuItemDisabled.remove(playerUuid)
        }
    }

    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        val isLobby = serverName == "lobby"

        // 非同期でアクセスチェックAPIを呼び、ゲームモードを適用
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val playerUuid = player.uniqueId.toString()
                val access =
                    runBlocking {
                        managerClient.checkAccess(serverName, playerUuid)
                    }
                val settings =
                    runBlocking {
                        managerClient.getPlayerSettings(playerUuid)
                    }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        // ゲームモード適用
                        access?.gamemode?.let { gm ->
                            player.gameMode = gm.toBukkitGameMode()
                        }

                        // メニューアイテム配置（設定で無効の場合はスキップ）
                        val showMenu = settings?.showMenuItem != false
                        setMenuItemDisabled(player.uniqueId, !showMenu)
                        if (showMenu) {
                            giveMenuItem(player)
                        }

                        if (isLobby) {
                            // スポーン地点にTP
                            val world = plugin.server.worlds.firstOrNull()
                            if (world != null) {
                                player.teleport(world.spawnLocation)
                            }
                        }
                    },
                )

                if (isLobby) {
                    // 初回参加チェック
                    val playerInfo =
                        runBlocking {
                            managerClient.getPlayer(player.uniqueId.toString())
                        }
                    if (playerInfo?.createdAt != null) {
                        val created = Instant.parse(playerInfo.createdAt)
                        val isNew = Duration.between(created, Instant.now()).seconds < 30
                        if (isNew) {
                            Bukkit.getScheduler().runTask(
                                plugin,
                                Runnable {
                                    // 全体歓迎メッセージ
                                    plugin.server.broadcast(
                                        net.kyori.adventure.text.Component
                                            .text(
                                                "✨ ",
                                                net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                            ).append(
                                                net.kyori.adventure.text.Component.text(
                                                    player.name,
                                                    net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                                                ),
                                            ).append(
                                                net.kyori.adventure.text.Component.text(
                                                    " さんが初めてサーバーに参加しました！",
                                                    net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                                ),
                                            ),
                                    )
                                    // ウォークスルー開始（少し遅延）
                                    Bukkit.getScheduler().runTaskLater(
                                        plugin,
                                        Runnable {
                                            walkthrough?.startWalkthrough(player)
                                                ?: player.performCommand("tutorial")
                                        },
                                        40L,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        )
    }

    @EventHandler
    fun onPlayerRespawn(event: PlayerRespawnEvent) {
        if (isMenuItemDisabled(event.player.uniqueId)) return
        plugin.server.scheduler.runTaskLater(
            plugin,
            Runnable { giveMenuItem(event.player) },
            1L,
        )
    }

    @EventHandler
    fun onPlayerGameModeChange(event: PlayerGameModeChangeEvent) {
        if (isMenuItemDisabled(event.player.uniqueId)) return
        plugin.server.scheduler.runTaskLater(
            plugin,
            Runnable { giveMenuItem(event.player) },
            1L,
        )
    }

    @EventHandler
    fun onPlayerChangedWorld(event: PlayerChangedWorldEvent) {
        if (isMenuItemDisabled(event.player.uniqueId)) return
        plugin.server.scheduler.runTaskLater(
            plugin,
            Runnable { giveMenuItem(event.player) },
            1L,
        )
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        clearCache(event.player.uniqueId)
    }

    @EventHandler
    fun onPlayerDeath(event: PlayerDeathEvent) {
        // 死亡時にメニューアイテムをドロップしない
        event.drops.removeIf { isMenuItem(it) }
    }

    @EventHandler
    fun onPlayerInteract(event: PlayerInteractEvent) {
        val item = event.item ?: return
        if (!isMenuItem(item)) return

        event.isCancelled = true

        guiManager.openPage(event.player, MainMenuGui(plugin, guiManager, managerClient, serverName))
        walkthrough?.onMenuOpen(event.player)
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        // クリックしたアイテムがメニューアイテムの場合 → キャンセル
        if (isMenuItem(event.currentItem) || isMenuItem(event.cursor)) {
            event.isCancelled = true
            return
        }

        // ホットバー9番へのシフトクリック等を防止
        if (event.hotbarButton == MENU_SLOT) {
            val hotbarItem = player.inventory.getItem(MENU_SLOT)
            if (isMenuItem(hotbarItem)) {
                event.isCancelled = true
            }
        }
    }

    @EventHandler
    fun onCreativeInventory(event: InventoryCreativeEvent) {
        // クリエイティブモードでのメニューアイテム操作を防止（ミドルクリック含む）
        if (isMenuItem(event.currentItem) || isMenuItem(event.cursor)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPlayerDropItem(event: PlayerDropItemEvent) {
        if (isMenuItem(event.itemDrop.itemStack)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPlayerSwapHandItems(event: PlayerSwapHandItemsEvent) {
        if (isMenuItem(event.offHandItem) || isMenuItem(event.mainHandItem)) {
            event.isCancelled = true
        }
    }
}

private fun GameMode.toBukkitGameMode(): org.bukkit.GameMode =
    when (this) {
        GameMode.SURVIVAL -> org.bukkit.GameMode.SURVIVAL
        GameMode.ADVENTURE -> org.bukkit.GameMode.ADVENTURE
        GameMode.CREATIVE -> org.bukkit.GameMode.CREATIVE
    }
