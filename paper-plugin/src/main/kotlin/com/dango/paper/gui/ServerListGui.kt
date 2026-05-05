package com.dango.paper.gui

import com.dango.common.api.ServerResponse
import com.dango.common.models.ServerStatus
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

private fun formatTimestamp(iso: String?): String {
    if (iso == null) return "不明"
    return try {
        val instant = java.time.Instant.parse(iso)
        val jst = instant.atZone(java.time.ZoneId.of("Asia/Tokyo"))
        java.time.format.DateTimeFormatter
            .ofPattern("yyyy/MM/dd HH:mm")
            .format(jst)
    } catch (_: Exception) {
        iso
    }
}

class ServerListGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
    private val joinMode: Boolean = false,
    private var page: Int = 0,
) : GuiPage(if (joinMode) "サーバー参加" else "サーバー一覧") {
    private var servers: List<ServerResponse> = emptyList()
    private val pageSize = 45 // 5 rows for items, 1 row for navigation

    @Suppress("LongMethod")
    override fun open(player: Player) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                val response = runBlocking { managerClient.listServers() }
                servers = response?.servers ?: emptyList()

                Bukkit.getScheduler().runTask(
                    plugin,
                    Runnable {
                        val inventory = Bukkit.createInventory(null, 54, Component.text(title))

                        val start = page * pageSize
                        val pageServers = servers.drop(start).take(pageSize)

                        for ((index, srv) in pageServers.withIndex()) {
                            val material =
                                when (srv.status) {
                                    ServerStatus.RUNNING -> Material.LIME_CONCRETE
                                    ServerStatus.STOPPED -> Material.GRAY_CONCRETE
                                    ServerStatus.CREATING -> Material.YELLOW_CONCRETE
                                    ServerStatus.FAILED -> Material.RED_CONCRETE
                                }
                            val statusColor =
                                when (srv.status) {
                                    ServerStatus.RUNNING -> NamedTextColor.GREEN
                                    ServerStatus.STOPPED -> NamedTextColor.GRAY
                                    ServerStatus.CREATING -> NamedTextColor.YELLOW
                                    ServerStatus.FAILED -> NamedTextColor.RED
                                }
                            val item = ItemStack(material)
                            item.editMeta { meta ->
                                meta.displayName(
                                    Component
                                        .text(srv.name, NamedTextColor.WHITE)
                                        .decoration(TextDecoration.ITALIC, false),
                                )
                                val loreLines =
                                    mutableListOf(
                                        Component
                                            .text("ステータス: ${srv.status}", statusColor)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text(
                                                "作成者: ${srv.ownerName ?: srv.ownerUuid}",
                                                NamedTextColor.GRAY,
                                            ).decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text("テンプレート: ${srv.template}", NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text("ゲームモード: ${srv.gamemode}", NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text("難易度: ${srv.difficulty}", NamedTextColor.GRAY)
                                            .decoration(TextDecoration.ITALIC, false),
                                        Component
                                            .text(
                                                "プレイヤー: ${srv.playerCount}/${srv.maxPlayers}",
                                                NamedTextColor.GRAY,
                                            ).decoration(TextDecoration.ITALIC, false),
                                    )
                                if (srv.createdAt != null) {
                                    loreLines.add(
                                        Component
                                            .text(
                                                "作成日時: ${formatTimestamp(srv.createdAt)}",
                                                NamedTextColor.DARK_GRAY,
                                            ).decoration(TextDecoration.ITALIC, false),
                                    )
                                }
                                loreLines.add(
                                    Component
                                        .text(
                                            "最終起動: ${if (srv.lastActive != null) {
                                                formatTimestamp(
                                                    srv.lastActive,
                                                )
                                            } else {
                                                "なし"
                                            }}",
                                            NamedTextColor.DARK_GRAY,
                                        ).decoration(TextDecoration.ITALIC, false),
                                )
                                loreLines.add(Component.empty())
                                loreLines.add(
                                    Component
                                        .text(
                                            if (joinMode) "クリックで参加" else "左クリック: 参加 / 右クリック: 情報",
                                            NamedTextColor.YELLOW,
                                        ).decoration(TextDecoration.ITALIC, false),
                                )
                                meta.lore(loreLines)
                            }
                            inventory.setItem(index, item)
                        }

                        // Navigation row (slot 45-53)
                        if (page > 0) {
                            inventory.setItem(45, createItem(Material.ARROW, "前のページ"))
                        }
                        inventory.setItem(49, createItem(Material.BARRIER, "戻る"))
                        if (start + pageSize < servers.size) {
                            inventory.setItem(53, createItem(Material.ARROW, "次のページ"))
                        }

                        player.openInventory(inventory)
                    },
                )
            },
        )
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val slot = event.rawSlot

        when {
            slot == 45 && page > 0 -> {
                page--
                guiManager.openPage(player, this)
            }

            slot == 49 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            }

            slot == 53 && (page + 1) * pageSize < servers.size -> {
                page++
                guiManager.openPage(player, this)
            }

            slot in 0 until minOf(servers.size - page * pageSize, pageSize) -> {
                val srv = servers[page * pageSize + slot]
                if (joinMode || event.isLeftClick) {
                    player.closeInventory()
                    joinServer(player, srv)
                } else if (event.isRightClick) {
                    player.closeInventory()
                    guiManager.openPage(player, ServerInfoGui(plugin, guiManager, managerClient, srv.name, serverName))
                }
            }
        }
    }

    @Suppress("LongMethod")
    private fun joinServer(
        player: Player,
        srv: ServerResponse,
    ) {
        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                runBlocking {
                    // 最新のサーバー情報を取得
                    val serverInfo = managerClient.getServer(srv.name)
                    if (serverInfo == null) {
                        player.sendMessage(
                            Component.text("サーバー '${srv.name}' が見つかりません。", NamedTextColor.RED),
                        )
                        return@runBlocking
                    }

                    // アクセス制御チェック
                    val access = managerClient.checkAccess(srv.name, player.uniqueId.toString())
                    if (access == null) {
                        player.sendMessage(Component.text("アクセスチェックに失敗しました。", NamedTextColor.RED))
                        return@runBlocking
                    }
                    if (!access.allowed) {
                        player.sendMessage(
                            Component.text(
                                access.reason ?: "アクセスが拒否されました。",
                                NamedTextColor.RED,
                            ),
                        )
                        return@runBlocking
                    }

                    // ステータスに応じた処理
                    when (serverInfo.status) {
                        ServerStatus.STOPPED -> {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '${srv.name}' を起動しています...",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                            val started = managerClient.startServer(srv.name, player.uniqueId.toString())
                            if (!started) {
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '${srv.name}' の起動に失敗しました。メンバーのみ起動できます。",
                                        NamedTextColor.RED,
                                    ),
                                )
                                return@runBlocking
                            }
                            player.sendMessage(
                                Component.text(
                                    "サーバー '${srv.name}' を起動しました。準備完了まで待機中...",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                        }

                        ServerStatus.CREATING -> {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '${srv.name}' は現在作成中です。しばらくお待ちください。",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                            return@runBlocking
                        }

                        ServerStatus.FAILED -> {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '${srv.name}' は起動に失敗しています。オーナーが再作成してください。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        ServerStatus.RUNNING -> { // そのまま接続処理へ
                        }
                    }

                    // ヘルスチェックで準備完了を待ち、成功なら接続
                    if (waitForHealthy(player, srv.name)) {
                        connectToServer(player, srv.name)
                    }
                }
            },
        )
    }

    private suspend fun waitForHealthy(
        player: Player,
        name: String,
    ): Boolean {
        val maxHealthChecks = 12
        var healthy = managerClient.isServerHealthy(name)
        if (!healthy) {
            player.sendMessage(
                Component.text("サーバー '$name' の準備完了を待っています...", NamedTextColor.YELLOW),
            )
            for (attempt in 1..maxHealthChecks) {
                if (!player.isOnline) return false
                kotlinx.coroutines.delay(5_000)
                healthy = managerClient.isServerHealthy(name)
                if (healthy) break
                if (attempt % 3 == 0) {
                    player.sendMessage(
                        Component.text("まだ起動中です... ($attempt/$maxHealthChecks)", NamedTextColor.YELLOW),
                    )
                }
            }
        }
        if (!healthy) {
            player.sendMessage(
                Component.text(
                    "サーバー '$name' の起動に時間がかかっています。しばらくしてからお試しください。",
                    NamedTextColor.RED,
                ),
            )
        }
        return healthy
    }

    private fun connectToServer(
        player: Player,
        name: String,
    ) {
        if (!player.isOnline) return
        player.sendMessage(Component.text("'$name' に接続中...", NamedTextColor.GREEN))
        Bukkit.getScheduler().runTask(
            plugin,
            Runnable {
                val out = java.io.ByteArrayOutputStream()
                val data = java.io.DataOutputStream(out)
                data.writeUTF("Connect")
                data.writeUTF(name)
                player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray())
            },
        )
    }
}
