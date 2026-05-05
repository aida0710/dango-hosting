package com.dango.paper.gui

import com.dango.common.api.ServerSettingsRequest
import com.dango.common.models.AccessMode
import com.dango.common.models.Difficulty
import com.dango.common.models.GameMode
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

class SettingsGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("サーバー設定") {
    @Suppress("LongMethod")
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val info = runBlocking { managerClient.getServer(serverName) }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        if (info != null) {
                            // Access mode (slot 10)
                            val accessMaterial =
                                when (info.accessMode) {
                                    AccessMode.PRIVATE -> Material.IRON_DOOR
                                    AccessMode.PUBLIC -> Material.OAK_DOOR
                                    AccessMode.PASSWORD -> Material.TRIPWIRE_HOOK
                                }
                            val accessItem = ItemStack(accessMaterial)
                            accessItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text("アクセスモード: ${info.accessMode}", NamedTextColor.WHITE)
                                        .decoration(TextDecoration.ITALIC, false),
                                )
                                meta.lore(
                                    listOf(
                                        Component
                                            .text("クリックで切替", NamedTextColor.YELLOW)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text("PRIVATE → PUBLIC → PASSWORD", NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false),
                                    ),
                                )
                            }
                            inventory.setItem(10, accessItem)

                            // Guest gamemode (slot 12)
                            val gmMaterial =
                                when (info.guestGamemode) {
                                    GameMode.SURVIVAL -> Material.IRON_SWORD
                                    GameMode.ADVENTURE -> Material.MAP
                                    GameMode.CREATIVE -> Material.DIAMOND_BLOCK
                                }
                            val gmItem = ItemStack(gmMaterial)
                            gmItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text("ゲストモード: ${info.guestGamemode}", NamedTextColor.WHITE)
                                        .decoration(TextDecoration.ITALIC, false),
                                )
                                meta.lore(
                                    listOf(
                                        Component
                                            .text("クリックで切替", NamedTextColor.YELLOW)
                                            .decoration(TextDecoration.ITALIC, false),
                                    ),
                                )
                            }
                            inventory.setItem(12, gmItem)

                            // Password setting (slot 14)
                            inventory.setItem(
                                14,
                                createItem(Material.TRIPWIRE_HOOK, "パスワード設定", "クリックでパスワードを変更"),
                            )

                            // Difficulty (slot 16)
                            val diffMaterial =
                                when (info.difficulty) {
                                    Difficulty.PEACEFUL -> Material.FEATHER
                                    Difficulty.EASY -> Material.LEATHER_CHESTPLATE
                                    Difficulty.NORMAL -> Material.IRON_CHESTPLATE
                                    Difficulty.HARD -> Material.DIAMOND_CHESTPLATE
                                }
                            val diffItem = ItemStack(diffMaterial)
                            diffItem.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text("難易度: ${info.difficulty}", NamedTextColor.WHITE)
                                        .decoration(TextDecoration.ITALIC, false),
                                )
                                meta.lore(
                                    listOf(
                                        Component
                                            .text("クリックで切替", NamedTextColor.YELLOW)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text("PEACEFUL → EASY → NORMAL → HARD", NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false),
                                    ),
                                )
                            }
                            inventory.setItem(16, diffItem)

                            // Game rules (slot 20) - クリエイティブサーバー限定
                            if (info.gamemode == GameMode.CREATIVE) {
                                inventory.setItem(
                                    20,
                                    createItem(Material.COMMAND_BLOCK, "ゲームルール", "クリックでゲームルールを変更"),
                                )
                            }
                        } else {
                            inventory.setItem(4, createItem(Material.BARRIER, "設定の取得に失敗"))
                        }

                        inventory.setItem(22, createItem(Material.BARRIER, "戻る"))

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        when (event.rawSlot) {
            10 -> { // Toggle access mode
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val info = runBlocking { managerClient.getServer(serverName) } ?: return@Runnable
                        val nextMode =
                            when (info.accessMode) {
                                AccessMode.PRIVATE -> AccessMode.PUBLIC
                                AccessMode.PUBLIC -> AccessMode.PASSWORD
                                AccessMode.PASSWORD -> AccessMode.PRIVATE
                            }
                        val success =
                            runBlocking {
                                managerClient.updateSettings(
                                    serverName,
                                    ServerSettingsRequest(accessMode = nextMode),
                                    player.uniqueId.toString(),
                                )
                            }
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "アクセスモードを $nextMode に変更しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("設定の変更に失敗しました。", NamedTextColor.RED))
                        }
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                guiManager.openPage(player, SettingsGui(plugin, guiManager, managerClient, serverName))
                            },
                        )
                    },
                )
            }

            12 -> { // Toggle guest gamemode
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val info = runBlocking { managerClient.getServer(serverName) } ?: return@Runnable
                        val isCreativeServer = info.gamemode == GameMode.CREATIVE
                        val nextGm =
                            if (isCreativeServer) {
                                // クリエイティブサーバーは全モード選択可
                                when (info.guestGamemode) {
                                    GameMode.ADVENTURE -> GameMode.SURVIVAL
                                    GameMode.SURVIVAL -> GameMode.CREATIVE
                                    GameMode.CREATIVE -> GameMode.ADVENTURE
                                }
                            } else {
                                // それ以外はクリエイティブをスキップ
                                when (info.guestGamemode) {
                                    GameMode.ADVENTURE -> GameMode.SURVIVAL
                                    GameMode.SURVIVAL -> GameMode.ADVENTURE
                                    GameMode.CREATIVE -> GameMode.ADVENTURE
                                }
                            }
                        val success =
                            runBlocking {
                                managerClient.updateSettings(
                                    serverName,
                                    ServerSettingsRequest(guestGamemode = nextGm),
                                    player.uniqueId.toString(),
                                )
                            }
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "ゲストモードを $nextGm に変更しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("設定の変更に失敗しました。", NamedTextColor.RED))
                        }
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                guiManager.openPage(player, SettingsGui(plugin, guiManager, managerClient, serverName))
                            },
                        )
                    },
                )
            }

            16 -> { // Toggle difficulty
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val info = runBlocking { managerClient.getServer(serverName) } ?: return@Runnable
                        val nextDiff =
                            when (info.difficulty) {
                                Difficulty.PEACEFUL -> Difficulty.EASY
                                Difficulty.EASY -> Difficulty.NORMAL
                                Difficulty.NORMAL -> Difficulty.HARD
                                Difficulty.HARD -> Difficulty.PEACEFUL
                            }
                        val success =
                            runBlocking {
                                managerClient.updateSettings(
                                    serverName,
                                    ServerSettingsRequest(difficulty = nextDiff),
                                    player.uniqueId.toString(),
                                )
                            }
                        Bukkit.getScheduler().runTask(
                            plugin,
                            Runnable {
                                if (success) {
                                    // 即時適用
                                    val world = player.world
                                    world.difficulty = nextDiff.toBukkitDifficulty()
                                    player.sendMessage(
                                        Component.text(
                                            "難易度を $nextDiff に変更しました。",
                                            NamedTextColor.GREEN,
                                        ),
                                    )
                                } else {
                                    player.sendMessage(Component.text("設定の変更に失敗しました。", NamedTextColor.RED))
                                }
                                guiManager.openPage(player, SettingsGui(plugin, guiManager, managerClient, serverName))
                            },
                        )
                    },
                )
            }

            14 -> { // Password
                player.closeInventory()
                SignInputGui(plugin, "パスワード入力") { p, password ->
                    Bukkit.getScheduler().runTaskAsynchronously(
                        plugin,
                        Runnable {
                            val success =
                                runBlocking {
                                    managerClient.updateSettings(
                                        serverName,
                                        ServerSettingsRequest(password = password),
                                        p.uniqueId.toString(),
                                    )
                                }
                            if (success) {
                                p.sendMessage(Component.text("パスワードを設定しました。", NamedTextColor.GREEN))
                            } else {
                                p.sendMessage(Component.text("パスワードの設定に失敗しました。", NamedTextColor.RED))
                            }
                        },
                    )
                }.open(player)
            }

            20 -> { // Game rules (クリエイティブサーバー限定)
                player.closeInventory()
                guiManager.openPage(player, GameRuleGui(plugin, guiManager, managerClient, serverName))
            }

            22 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, "mc-$serverName"))
            }
        }
    }
}

private fun Difficulty.toBukkitDifficulty(): org.bukkit.Difficulty =
    when (this) {
        Difficulty.PEACEFUL -> org.bukkit.Difficulty.PEACEFUL
        Difficulty.EASY -> org.bukkit.Difficulty.EASY
        Difficulty.NORMAL -> org.bukkit.Difficulty.NORMAL
        Difficulty.HARD -> org.bukkit.Difficulty.HARD
    }
