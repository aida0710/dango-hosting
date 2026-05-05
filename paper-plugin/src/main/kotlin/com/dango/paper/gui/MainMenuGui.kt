package com.dango.paper.gui

import com.dango.paper.ManagerClient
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

class MainMenuGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("Dango Hosting") {
    private var canManage = false

    @Suppress("LongMethod")
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val playerInfo = runBlocking { managerClient.getPlayer(player.uniqueId.toString()) }
                val balance = playerInfo?.balance ?: 0L
                val isDynamic = serverName.startsWith("mc-")

                // 動的サーバーの場合、プレイヤーの役割を取得してOWNER/ADMINか判定
                canManage =
                    if (isDynamic) {
                        val dynamicName = serverName.removePrefix("mc-")
                        val members = runBlocking { managerClient.getMembers(dynamicName) }
                        val myRole = members?.members?.find { it.playerUuid == player.uniqueId.toString() }?.role
                        myRole?.canManage() == true
                    } else {
                        false
                    }

                val liked =
                    if (isDynamic) {
                        val dynamicName = serverName.removePrefix("mc-")
                        runBlocking { managerClient.isLiked(player.uniqueId.toString(), dynamicName) }
                    } else {
                        false
                    }

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

                        // Row 1: Server operations
                        inventory.setItem(1, createItem(Material.COMPASS, "サーバー一覧", "全サーバーを表示"))
                        inventory.setItem(3, createItem(Material.BOOK, "サーバー情報", "現在のサーバー情報を表示"))
                        inventory.setItem(5, createItem(Material.ENDER_PEARL, "サーバー参加", "サーバーに参加"))
                        inventory.setItem(
                            7,
                            createItem(Material.CRAFTING_TABLE, "サーバー作成", "新しいサーバーを作成"),
                        )

                        // Row 2: Server management (OWNER/ADMINのみ有効)
                        if (isDynamic && canManage) {
                            inventory.setItem(10, createItem(Material.REDSTONE, "設定", "サーバー設定を変更"))
                            inventory.setItem(12, createItem(Material.PLAYER_HEAD, "メンバー", "メンバーを管理"))
                            inventory.setItem(14, createItem(Material.BARRIER, "BAN管理", "BANリストを管理"))
                        } else if (isDynamic) {
                            inventory.setItem(
                                10,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "設定", "OWNER/ADMINのみ利用可能"),
                            )
                            inventory.setItem(
                                12,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "メンバー", "OWNER/ADMINのみ利用可能"),
                            )
                            inventory.setItem(
                                14,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "BAN管理", "OWNER/ADMINのみ利用可能"),
                            )
                        } else {
                            inventory.setItem(
                                10,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "設定", "動的サーバーでのみ利用可能"),
                            )
                            inventory.setItem(
                                12,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "メンバー", "動的サーバーでのみ利用可能"),
                            )
                            inventory.setItem(
                                14,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "BAN管理", "動的サーバーでのみ利用可能"),
                            )
                        }

                        // いいねボタン (Row 2, slot 16)
                        if (isDynamic) {
                            if (liked) {
                                inventory.setItem(
                                    16,
                                    createItem(Material.LIME_DYE, "いいね済み", "すでにいいねしています！ クリックで取り消し"),
                                )
                            } else {
                                inventory.setItem(
                                    16,
                                    createItem(Material.GRAY_DYE, "いいね", "クリックでこのサーバーにいいね"),
                                )
                            }
                        } else {
                            inventory.setItem(
                                16,
                                createItem(Material.GRAY_STAINED_GLASS_PANE, "いいね", "動的サーバーでのみ利用可能"),
                            )
                        }

                        // Row 3: Personal
                        inventory.setItem(19, createItem(Material.WRITABLE_BOOK, "招待", "届いている招待を確認"))
                        inventory.setItem(20, createItem(Material.GOLD_INGOT, "残高: \$$balance", "現在の所持金"))
                        inventory.setItem(21, createItem(Material.DIAMOND, "マイルストーン", "実績の確認"))
                        inventory.setItem(22, createItem(Material.NETHER_STAR, "ランク", "ランク情報とアップグレード"))
                        inventory.setItem(23, createItem(Material.REPEATER, "ユーザー設定", "個人設定を変更"))
                        inventory.setItem(24, createItem(Material.NAME_TAG, "称号", "称号の設定・変更"))
                        inventory.setItem(
                            25,
                            createItem(Material.GLOBE_BANNER_PATTERN, "Web", "Webダッシュボードのログインコード"),
                        )

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val isDynamic = serverName.startsWith("mc-")

        when (event.rawSlot) {
            1 -> { // Server list
                player.closeInventory()
                guiManager.openPage(player, ServerListGui(plugin, guiManager, managerClient, serverName))
            }

            3 -> { // Server info
                player.closeInventory()
                if (isDynamic) {
                    val name = serverName.removePrefix("mc-")
                    guiManager.openPage(player, ServerInfoGui(plugin, guiManager, managerClient, name, serverName))
                } else {
                    player.sendMessage(Component.text("静的サーバーの情報はありません。", NamedTextColor.GRAY))
                }
            }

            5 -> { // Join server
                player.closeInventory()
                guiManager.openPage(
                    player,
                    ServerListGui(plugin, guiManager, managerClient, serverName, joinMode = true),
                )
            }

            7 -> { // Create server
                player.closeInventory()
                guiManager.openPage(player, CreateServerGui(plugin, guiManager, managerClient, serverName))
            }

            10 -> { // Settings (OWNER/ADMINのみ)
                if (isDynamic && canManage) {
                    player.closeInventory()
                    val name = serverName.removePrefix("mc-")
                    guiManager.openPage(player, SettingsGui(plugin, guiManager, managerClient, name))
                }
            }

            12 -> { // Members (OWNER/ADMINのみ)
                if (isDynamic && canManage) {
                    player.closeInventory()
                    val name = serverName.removePrefix("mc-")
                    guiManager.openPage(player, MembersGui(plugin, guiManager, managerClient, name))
                }
            }

            14 -> { // BAN management (OWNER/ADMINのみ)
                if (isDynamic && canManage) {
                    player.closeInventory()
                    val name = serverName.removePrefix("mc-")
                    guiManager.openPage(player, BanGui(plugin, guiManager, managerClient, name))
                }
            }

            16 -> { // いいね
                if (isDynamic) {
                    player.closeInventory()
                    val name = serverName.removePrefix("mc-")
                    Bukkit.getScheduler().runTaskAsynchronously(
                        plugin,
                        Runnable {
                            val result =
                                runBlocking {
                                    managerClient.toggleLike(player.uniqueId.toString(), name)
                                }
                            if (result != null) {
                                if (result.liked) {
                                    player.sendMessage(
                                        Component
                                            .text("$name にいいねしました！ ", NamedTextColor.GREEN)
                                            .append(Component.text("(${result.likeCount})", NamedTextColor.GRAY)),
                                    )
                                } else {
                                    player.sendMessage(
                                        Component
                                            .text("$name のいいねを取り消しました。", NamedTextColor.YELLOW)
                                            .append(Component.text(" (${result.likeCount})", NamedTextColor.GRAY)),
                                    )
                                }
                            } else {
                                player.sendMessage(Component.text("いいねの処理に失敗しました。", NamedTextColor.RED))
                            }
                        },
                    )
                }
            }

            19 -> { // Invitations
                player.closeInventory()
                guiManager.openPage(player, InvitationsGui(plugin, guiManager, managerClient, serverName))
            }

            20 -> { // Money
                player.closeInventory()
                guiManager.openPage(player, MoneyGui(plugin, guiManager, managerClient, serverName))
            }

            21 -> { // Milestones
                player.closeInventory()
                guiManager.openPage(player, MilestoneGui(plugin, guiManager, managerClient, serverName))
            }

            22 -> { // Rank
                player.closeInventory()
                guiManager.openPage(player, RankGui(plugin, guiManager, managerClient, serverName))
            }

            23 -> { // User settings
                player.closeInventory()
                guiManager.openPage(player, UserSettingsGui(plugin, guiManager, managerClient, serverName))
            }

            24 -> { // Title
                player.closeInventory()
                guiManager.openPage(player, TitleGui(plugin, guiManager, managerClient, serverName))
            }

            25 -> { // Web
                player.closeInventory()
                Bukkit.getScheduler().runTaskAsynchronously(
                    plugin,
                    Runnable {
                        val result =
                            runBlocking {
                                managerClient.generateWebCode(player.uniqueId.toString(), player.name)
                            }
                        if (result != null) {
                            player.sendMessage(Component.empty())
                            player.sendMessage(Component.text("=== Webダッシュボード ===", NamedTextColor.GOLD))
                            player.sendMessage(
                                Component
                                    .text("コード: ", NamedTextColor.YELLOW)
                                    .append(Component.text(result.code, NamedTextColor.GREEN)),
                            )
                            player.sendMessage(
                                Component
                                    .text("URL: ", NamedTextColor.YELLOW)
                                    .append(
                                        Component
                                            .text("https://hosting.ymg24.org", NamedTextColor.AQUA)
                                            .clickEvent(
                                                net.kyori.adventure.text.event.ClickEvent
                                                    .openUrl("https://hosting.ymg24.org"),
                                            ).hoverEvent(
                                                net.kyori.adventure.text.event.HoverEvent.showText(
                                                    Component.text("クリックで開く"),
                                                ),
                                            ),
                                    ),
                            )
                            player.sendMessage(
                                Component.text(
                                    "上記URLでこのコードを入力してください。",
                                    NamedTextColor.GRAY,
                                ),
                            )
                            player.sendMessage(Component.text("コードは5分で期限切れになります。", NamedTextColor.GRAY))
                            player.sendMessage(Component.empty())
                        } else {
                            player.sendMessage(Component.text("Webコードの生成に失敗しました。", NamedTextColor.RED))
                        }
                    },
                )
            }
        }
    }

    companion object {
        fun createItem(
            material: Material,
            name: String,
            vararg lore: String,
        ): ItemStack {
            val item = ItemStack(material)
            item.editMeta { meta ->
                meta.displayName(Component.text(name, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false))
                if (lore.isNotEmpty()) {
                    meta.lore(
                        lore.map {
                            Component.text(it, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
                        },
                    )
                }
            }
            return item
        }
    }
}
