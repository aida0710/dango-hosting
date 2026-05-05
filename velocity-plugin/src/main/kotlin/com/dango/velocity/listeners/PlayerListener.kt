package com.dango.velocity.listeners

import com.dango.common.api.MilestoneType
import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.connection.PostLoginEvent
import com.velocitypowered.api.event.player.ServerConnectedEvent
import com.velocitypowered.api.event.player.ServerPreConnectEvent
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.scheduler.ScheduledTask
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.slf4j.Logger
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class PlayerListener(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
    private val tabListManager: TabListManager,
    private val chatListener: ChatListener,
) {
    private val sessions = ConcurrentHashMap<UUID, Pair<String, Long>>()
    private var flushTask: ScheduledTask? = null

    @Subscribe
    fun onPostLogin(event: PostLoginEvent) {
        val player = event.player
        logger.info("プレイヤー ${player.username} (${player.uniqueId}) がログインしました")

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // ネットワークBANチェック（フェイルクローズ）
                        val banCheck = plugin.managerClient.checkNetworkBan(player.uniqueId.toString())
                        if (banCheck == null) {
                            player.disconnect(Component.text("サーバーに接続できませんでした。しばらくしてからお試しください。"))
                            return@runBlocking
                        }
                        if (banCheck.banned) {
                            val reason = banCheck.reason ?: "You are banned from this network."
                            val expiry = banCheck.expiresAt?.let { "\nExpires: $it" } ?: ""
                            player.disconnect(Component.text("Banned: $reason$expiry"))
                            return@runBlocking
                        }

                        val registered =
                            plugin.managerClient.registerPlayer(
                                uuid = player.uniqueId.toString(),
                                name = player.username,
                            )
                        if (registered) {
                            logger.info("プレイヤー ${player.username} をDBに登録/更新しました")
                        } else {
                            logger.warn("プレイヤー ${player.username} のDB登録に失敗しました")
                        }

                        // 称号をキャッシュ
                        val playerInfo = plugin.managerClient.getPlayer(player.uniqueId.toString())
                        chatListener.cacheTitle(player.uniqueId, playerInfo?.title)

                        // マイルストーン: 初めてログインした
                        val milestoneResult =
                            plugin.managerClient.achieveMilestone(
                                player.uniqueId.toString(),
                                MilestoneType.FIRST_LOGIN,
                            )
                        if (milestoneResult?.achieved == true) {
                            player.sendMessage(
                                Component.text(
                                    "マイルストーン達成: " +
                                        "${milestoneResult.milestone.displayName}！" +
                                        "(+$${milestoneResult.reward})",
                                    NamedTextColor.GOLD,
                                ),
                            )
                        }

                        sendWelcomeMessage(player)
                    }
                },
            ).schedule()

        // ネットワーク参加メッセージをブロードキャスト
        val joinMessage =
            Component
                .text()
                .append(Component.text("${player.username} がサーバーに参加しました", NamedTextColor.GREEN))
                .build()
        server.allPlayers.forEach { it.sendMessage(joinMessage) }

        // TABリスト更新（少し遅延させてサーバー接続完了を待つ）
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    tabListManager.updateAllTabLists()
                },
            ).delay(500, TimeUnit.MILLISECONDS)
            .schedule()
    }

    @Subscribe
    fun onServerPreConnect(event: ServerPreConnectEvent) {
        val player = event.player
        val targetServer = event.originalServer.serverInfo.name

        // 静的サーバー（lobby, master）はチェック不要
        val staticServers = setOf("lobby", "master")
        if (targetServer in staticServers) return

        val access =
            runBlocking {
                plugin.managerClient.checkAccess(targetServer, player.uniqueId.toString())
            }

        if (access == null) {
            // フェイルクローズ: Manager APIが応答しない場合は接続を拒否
            event.setResult(ServerPreConnectEvent.ServerResult.denied())
            player.sendMessage(
                Component.text(
                    "サーバーへの接続を確認できませんでした。しばらくしてからお試しください。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        if (!access.allowed) {
            event.setResult(ServerPreConnectEvent.ServerResult.denied())
            player.sendMessage(
                Component.text(
                    access.reason ?: "このサーバーにアクセスする権限がありません。",
                    NamedTextColor.RED,
                ),
            )
        }
    }

    @Subscribe
    fun onServerConnected(event: ServerConnectedEvent) {
        val player = event.player
        val serverName = event.server.serverInfo.name
        val previousServer =
            event.previousServer
                .map { it.serverInfo.name }
                .orElse("none")
        logger.info(
            "プレイヤー ${player.username} がサーバー $serverName に接続しました (元: $previousServer)",
        )

        // 前のサーバーのプレイ時間を記録
        val prevSession = sessions.remove(player.uniqueId)
        if (prevSession != null) {
            val (prevServerName, joinTime) = prevSession
            val seconds = (System.currentTimeMillis() - joinTime) / 1000
            if (seconds > 0) {
                server.scheduler
                    .buildTask(
                        plugin,
                        Runnable {
                            runBlocking {
                                plugin.managerClient.updatePlaytime(
                                    player.uniqueId.toString(),
                                    prevServerName,
                                    seconds,
                                )
                            }
                        },
                    ).schedule()
            }
        }

        // 新しいセッションを開始
        sessions[player.uniqueId] = serverName to System.currentTimeMillis()

        // マイルストーン: サーバー接続時の検知
        val staticServers = setOf("lobby", "master")
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val playerUuid = player.uniqueId.toString()
                        if (serverName == "master") {
                            val result = plugin.managerClient.achieveMilestone(playerUuid, MilestoneType.VISIT_MASTER)
                            if (result?.achieved == true) {
                                player.sendMessage(
                                    Component.text(
                                        "マイルストーン達成: ${result.milestone.displayName}！(+$${result.reward})",
                                        NamedTextColor.GOLD,
                                    ),
                                )
                            }
                        } else if (serverName !in staticServers) {
                            // 動的サーバー: 他人のサーバーかチェック
                            val serverInfo = plugin.managerClient.getServer(serverName)
                            if (serverInfo != null && serverInfo.ownerUuid != playerUuid) {
                                val result =
                                    plugin.managerClient.achieveMilestone(
                                        playerUuid,
                                        MilestoneType.VISIT_OTHER_SERVER,
                                    )
                                if (result?.achieved == true) {
                                    player.sendMessage(
                                        Component.text(
                                            "マイルストーン達成: ${result.milestone.displayName}！(+$${result.reward})",
                                            NamedTextColor.GOLD,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                },
            ).schedule()

        // サーバー移動メッセージをブロードキャスト（初回接続はPostLoginで処理済み）
        if (event.previousServer.isPresent) {
            val moveMessage =
                Component
                    .text()
                    .append(Component.text("[$serverName] ", NamedTextColor.YELLOW))
                    .append(Component.text("← ${player.username}", NamedTextColor.YELLOW))
                    .build()
            server.allPlayers.forEach { it.sendMessage(moveMessage) }
        }

        // TABリスト更新
        tabListManager.updateAllTabLists()
    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        val player = event.player
        logger.info("プレイヤー ${player.username} (${player.uniqueId}) が切断しました")

        // 称号キャッシュをクリア
        chatListener.removeTitle(player.uniqueId)

        // 最後のサーバーのプレイ時間を記録
        val session = sessions.remove(player.uniqueId)
        if (session != null) {
            val (serverName, joinTime) = session
            val seconds = (System.currentTimeMillis() - joinTime) / 1000
            if (seconds > 0) {
                server.scheduler
                    .buildTask(
                        plugin,
                        Runnable {
                            runBlocking {
                                plugin.managerClient.updatePlaytime(
                                    player.uniqueId.toString(),
                                    serverName,
                                    seconds,
                                )
                            }
                        },
                    ).schedule()
            }
        }

        // ネットワーク退出メッセージをブロードキャスト
        val leaveMessage =
            Component
                .text()
                .append(Component.text("${player.username} がサーバーから退出しました", NamedTextColor.RED))
                .build()
        server.allPlayers.forEach { it.sendMessage(leaveMessage) }

        // TABリスト更新
        tabListManager.updateAllTabLists()
    }

    fun startPeriodicFlush() {
        flushTask =
            server.scheduler
                .buildTask(
                    plugin,
                    Runnable {
                        runBlocking { flushAllSessions() }
                    },
                ).delay(5, TimeUnit.MINUTES)
                .repeat(5, TimeUnit.MINUTES)
                .schedule()
    }

    fun stopPeriodicFlush() {
        flushTask?.cancel()
        // 全アクティブセッションの最終フラッシュ
        runBlocking { flushAllSessions() }
    }

    private fun sendWelcomeMessage(player: com.velocitypowered.api.proxy.Player) {
        player.sendMessage(Component.empty())
        player.sendMessage(Component.text("==============================", NamedTextColor.GOLD))
        player.sendMessage(
            Component
                .text(" Dango Hosting へようこそ！", NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD),
        )
        player.sendMessage(Component.empty())
        player.sendMessage(
            Component
                .text(" 利用規約: ", NamedTextColor.GRAY)
                .append(
                    Component
                        .text("こちら", NamedTextColor.AQUA)
                        .decorate(TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl("https://docs.ymg24.org/docs/tos/terms-of-use")),
                ),
        )
        player.sendMessage(Component.text(" ※同サイト記載のポリシーやMinecraft・Discordの", NamedTextColor.GRAY))
        player.sendMessage(Component.text("  利用規約は適用されません。", NamedTextColor.GRAY))
        player.sendMessage(Component.empty())
        player.sendMessage(Component.text(" データはいつでもWebからダウンロードできます。", NamedTextColor.GRAY))
        player.sendMessage(
            Component
                .text(" /dango web", NamedTextColor.YELLOW)
                .append(Component.text(" から認証し、定期的にダウンロードしてください。", NamedTextColor.GRAY)),
        )
        player.sendMessage(Component.text(" データの破損に関して責任は負いかねます。", NamedTextColor.RED))
        player.sendMessage(Component.empty())
        player.sendMessage(
            Component
                .text(" Discord: ", NamedTextColor.GRAY)
                .append(
                    Component
                        .text("https://www.ymg24.org/discord", NamedTextColor.AQUA)
                        .decorate(TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl("https://www.ymg24.org/discord")),
                ),
        )
        player.sendMessage(Component.text(" フィードバックお待ちしています！", NamedTextColor.GRAY))
        player.sendMessage(Component.text("==============================", NamedTextColor.GOLD))
        player.sendMessage(Component.empty())
    }

    private suspend fun flushAllSessions() {
        val now = System.currentTimeMillis()
        for ((uuid, pair) in sessions) {
            val (serverName, joinTime) = pair
            val seconds = (now - joinTime) / 1000
            if (seconds > 0) {
                plugin.managerClient.updatePlaytime(uuid.toString(), serverName, seconds)
                sessions[uuid] = serverName to now
            }
        }
    }
}
