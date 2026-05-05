package com.dango.velocity.commands

import com.dango.common.api.MilestoneType
import com.dango.common.api.PlayerSettingsUpdateRequest
import com.dango.common.api.ServerSettingsRequest
import com.dango.common.models.*
import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger
import java.net.InetSocketAddress

@Suppress("LargeClass", "LongMethod", "CyclomaticComplexMethod")
class ServerCommand(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        val args = invocation.arguments()

        if (source !is Player) {
            source.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return
        }

        if (args.isEmpty()) {
            sendUsage(source)
            return
        }

        if (args[0].lowercase() == "menu") {
            // Paper側のGUIメニューを開くためコマンドを転送
            source.spoofChatInput("/dango-gui")
            return
        }

        when (args[0].lowercase()) {
            "list" -> handleList(source)
            "create" -> handleCreate(source, args)
            "join" -> handleJoin(source, args)
            "stop" -> handleStop(source, args)
            "delete" -> handleDelete(source, args)
            "info" -> handleInfo(source, args)
            "invite" -> handleInvite(source, args)
            "kick" -> handleKick(source, args)
            "role" -> handleRole(source, args)
            "invitations" -> handleInvitations(source)
            "accept" -> handleAcceptInvitation(source, args)
            "decline" -> handleDeclineInvitation(source, args)
            "settings" -> handleSettings(source, args)
            "members" -> handleMembers(source)
            "web" -> handleWeb(source)
            "ban" -> handleServerBan(source, args)
            "unban" -> handleServerUnban(source, args)
            "bans" -> handleServerBans(source)
            "players" -> handlePlayers(source)
            "like" -> handleLike(source)
            "user-setting" -> handleUserSetting(source, args)
            else -> sendUsage(source)
        }
    }

    private fun sendUsage(player: Player) {
        player.sendMessage(Component.text("--- Dango Hosting コマンド ---", NamedTextColor.GOLD))
        player.sendMessage(
            Component
                .text("/dango list", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバー一覧を表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango create <名前> <テンプレート> <ゲームモード>", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバーを作成", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango join <名前>", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバーに参加", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango stop", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバーを停止", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango delete <名前>", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバーを削除", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango info <名前>", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバー情報を表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango invite <プレイヤー> [役割]", NamedTextColor.YELLOW)
                .append(Component.text(" - プレイヤーを招待", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango kick <プレイヤー>", NamedTextColor.YELLOW)
                .append(Component.text(" - メンバーを削除", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango role <プレイヤー> <ADMIN|MEMBER>", NamedTextColor.YELLOW)
                .append(Component.text(" - メンバーの役割を変更", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango invitations", NamedTextColor.YELLOW)
                .append(Component.text(" - 未承諾の招待を表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango accept/decline <id>", NamedTextColor.YELLOW)
                .append(Component.text(" - 招待を承諾/辞退", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango settings <キー> <値>", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバー設定を変更", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango members", NamedTextColor.YELLOW)
                .append(Component.text(" - サーバーメンバーを表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango web", NamedTextColor.YELLOW)
                .append(Component.text(" - Webダッシュボード用ログインコードを取得", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango ban <プレイヤー> <理由>", NamedTextColor.YELLOW)
                .append(Component.text(" - プレイヤーをサーバーからBAN", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango unban <プレイヤー>", NamedTextColor.YELLOW)
                .append(Component.text(" - プレイヤーのBANを解除", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango bans", NamedTextColor.YELLOW)
                .append(Component.text(" - BANされたプレイヤー一覧を表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango players", NamedTextColor.YELLOW)
                .append(Component.text(" - 全サーバーのプレイヤー一覧を表示", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango like", NamedTextColor.YELLOW)
                .append(Component.text(" - 現在のサーバーにいいね/取り消し", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango menu", NamedTextColor.YELLOW)
                .append(Component.text(" - GUIメニューを開く", NamedTextColor.GRAY)),
        )
        player.sendMessage(
            Component
                .text("/dango user-setting <キー> <値>", NamedTextColor.YELLOW)
                .append(Component.text(" - ユーザー設定を変更", NamedTextColor.GRAY)),
        )
    }

    // velocity.tomlで定義された静的サーバー名（managerで管理されない）
    private val staticServers = setOf("lobby", "master")

    private fun handleList(player: Player) {
        player.sendMessage(Component.text("--- サーバー一覧 ---", NamedTextColor.GOLD))

        // Velocity設定の静的サーバーを表示
        for (name in staticServers) {
            val registered = server.getServer(name).orElse(null)
            if (registered != null) {
                val playerCount = registered.playersConnected.size
                player.sendMessage(
                    Component
                        .text("  $name", NamedTextColor.WHITE)
                        .append(Component.text(" [静的]", NamedTextColor.AQUA))
                        .append(Component.text(" (${playerCount}人)", NamedTextColor.DARK_GRAY)),
                )
            }
        }

        // managerから動的サーバーを表示
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val response = plugin.managerClient.listServers()
                        if (response == null) {
                            player.sendMessage(
                                Component.text(
                                    "  (動的サーバーの取得に失敗しました)",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        for (srv in response.servers) {
                            val statusColor =
                                when (srv.status) {
                                    ServerStatus.RUNNING -> NamedTextColor.GREEN
                                    ServerStatus.STOPPED -> NamedTextColor.GRAY
                                    ServerStatus.CREATING -> NamedTextColor.YELLOW
                                    ServerStatus.FAILED -> NamedTextColor.RED
                                }
                            player.sendMessage(
                                Component
                                    .text("  ${srv.name}", NamedTextColor.WHITE)
                                    .append(Component.text(" [${srv.status}]", statusColor))
                                    .append(Component.text(" - ${srv.template} / ${srv.gamemode}", NamedTextColor.GRAY))
                                    .append(
                                        Component.text(
                                            " (${srv.playerCount}/${srv.maxPlayers})",
                                            NamedTextColor.DARK_GRAY,
                                        ),
                                    ),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleCreate(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 4) {
            player.sendMessage(
                Component.text(
                    "使用法: /dango create <名前> <テンプレート> <ゲームモード>",
                    NamedTextColor.RED,
                ),
            )
            player.sendMessage(
                Component.text(
                    "テンプレート: ${ServerTemplate.entries.joinToString(", ") { it.name.lowercase() }}",
                    NamedTextColor.GRAY,
                ),
            )
            player.sendMessage(
                Component.text(
                    "ゲームモード: ${GameMode.entries.joinToString(", ") { it.name.lowercase() }}",
                    NamedTextColor.GRAY,
                ),
            )
            return
        }

        val name = args[1]
        val nameRegex = Regex("^[a-zA-Z0-9_-]{1,32}$")
        if (!nameRegex.matches(name)) {
            player.sendMessage(
                Component.text(
                    "サーバー名は英数字、ハイフン(-)、アンダースコア(_)のみ使用できます（最大32文字）。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        val templateStr = args[2].uppercase()
        val gamemodeStr = args[3].uppercase()

        val template =
            try {
                ServerTemplate.valueOf(templateStr)
            } catch (_: IllegalArgumentException) {
                player.sendMessage(
                    Component.text(
                        "無効なテンプレート '$templateStr'。有効値: ${
                            ServerTemplate.entries.joinToString(
                                ", ",
                            ) { it.name.lowercase() }
                        }",
                        NamedTextColor.RED,
                    ),
                )
                return
            }

        val gamemode =
            try {
                GameMode.valueOf(gamemodeStr)
            } catch (_: IllegalArgumentException) {
                player.sendMessage(
                    Component.text(
                        "無効なゲームモード '$gamemodeStr'。有効値: ${GameMode.entries.joinToString(", ") { it.name.lowercase() }}",
                        NamedTextColor.RED,
                    ),
                )
                return
            }

        player.sendMessage(Component.text("サーバー '$name' を作成中...", NamedTextColor.YELLOW))

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // ランク上限チェック
                        val rankInfo = plugin.managerClient.getRank(player.uniqueId.toString())
                        if (rankInfo != null && rankInfo.currentServers >= rankInfo.maxServers) {
                            player.sendMessage(
                                Component.text(
                                    "サーバー上限に達しています " +
                                        "(${rankInfo.currentServers}/${rankInfo.maxServers}、${rankInfo.rank.name}ランク)。",
                                    NamedTextColor.RED,
                                ),
                            )
                            player.sendMessage(Component.text("/rankup で上限を増やせます。", NamedTextColor.YELLOW))
                            return@runBlocking
                        }

                        val result =
                            plugin.managerClient.createServer(
                                name = name,
                                ownerUuid = player.uniqueId.toString(),
                                template = template,
                                gamemode = gamemode,
                            )
                        if (result.server != null) {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' を作成しました！起動を待っています...",
                                    NamedTextColor.GREEN,
                                ),
                            )

                            // マイルストーン: サーバーを作成した
                            val milestoneResult =
                                plugin.managerClient.achieveMilestone(
                                    player.uniqueId.toString(),
                                    MilestoneType.CREATE_SERVER,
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

                            // マイルストーン: テンプレート別
                            val templateMilestone =
                                when (template) {
                                    ServerTemplate.FLAT -> MilestoneType.CREATE_FLAT
                                    else -> null
                                }
                            if (templateMilestone != null) {
                                val tmResult =
                                    plugin.managerClient.achieveMilestone(
                                        player.uniqueId.toString(),
                                        templateMilestone,
                                    )
                                if (tmResult?.achieved == true) {
                                    player.sendMessage(
                                        Component.text(
                                            "マイルストーン達成: " +
                                                "${tmResult.milestone.displayName}！" +
                                                "(+$${tmResult.reward})",
                                            NamedTextColor.GOLD,
                                        ),
                                    )
                                }
                            }

                            // ヘルスチェックで準備完了を待って自動接続
                            val maxHealthChecks = 12
                            var healthy = false
                            for (attempt in 1..maxHealthChecks) {
                                if (!player.isActive) return@runBlocking
                                delay(5_000)
                                healthy = plugin.managerClient.isServerHealthy(name)
                                if (healthy) break
                                if (attempt % 3 == 0) {
                                    player.sendMessage(
                                        Component.text(
                                            "まだ起動中です... ($attempt/$maxHealthChecks)",
                                            NamedTextColor.YELLOW,
                                        ),
                                    )
                                }
                            }

                            if (healthy) {
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' の準備ができました！接続中...",
                                        NamedTextColor.GREEN,
                                    ),
                                )
                                handleJoin(player, arrayOf("join", name))
                            } else {
                                player.sendMessage(
                                    Component
                                        .text("サーバーの起動に時間がかかっています。", NamedTextColor.YELLOW)
                                        .append(Component.text(" /dango join $name", NamedTextColor.GREEN))
                                        .append(Component.text(" で接続を再試行してください。", NamedTextColor.YELLOW)),
                                )
                            }
                        } else {
                            player.sendMessage(
                                Component.text(
                                    result.errorMessage ?: "サーバー '$name' の作成に失敗しました。",
                                    NamedTextColor.RED,
                                ),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleJoin(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango join <名前> [パスワード]", NamedTextColor.RED))
            return
        }

        val name = args[1]

        // 静的サーバー（lobby, master等）のみ早期リターンで即接続
        // 動的サーバーはAutoStopで停止されている可能性があるため、常にManager APIでステータス確認する
        val staticServers = setOf("lobby", "master")
        val existingServer = server.getServer(name).orElse(null)
        if (existingServer != null && name in staticServers) {
            player.sendMessage(Component.text("'$name' に接続中...", NamedTextColor.GREEN))
            player.createConnectionRequest(existingServer).fireAndForget()
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val serverInfo = plugin.managerClient.getServer(name)
                        if (serverInfo == null) {
                            player.sendMessage(Component.text("サーバー '$name' が見つかりません。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        // アクセス制御チェック（サーバー起動前に行う）
                        val password = if (args.size >= 3) args[2] else null
                        val access = plugin.managerClient.checkAccess(name, player.uniqueId.toString(), password)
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

                        when (serverInfo.status) {
                            ServerStatus.STOPPED -> {
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' を起動しています...",
                                        NamedTextColor.YELLOW,
                                    ),
                                )
                                val started = plugin.managerClient.startServer(name, player.uniqueId.toString())
                                if (!started) {
                                    player.sendMessage(
                                        Component.text(
                                            "サーバー '$name' の起動に失敗しました。メンバーのみ起動できます。",
                                            NamedTextColor.RED,
                                        ),
                                    )
                                    return@runBlocking
                                }
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' を起動しました。準備完了まで待機中...",
                                        NamedTextColor.YELLOW,
                                    ),
                                )
                            }

                            ServerStatus.CREATING -> {
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' は現在作成中です。しばらくお待ちください。",
                                        NamedTextColor.YELLOW,
                                    ),
                                )
                                return@runBlocking
                            }

                            ServerStatus.FAILED -> {
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' の再起動を試行しています...",
                                        NamedTextColor.YELLOW,
                                    ),
                                )
                                val started = plugin.managerClient.startServer(name, player.uniqueId.toString())
                                if (!started) {
                                    player.sendMessage(
                                        Component.text(
                                            "サーバー '$name' の再起動に失敗しました。メンバーのみ再起動できます。",
                                            NamedTextColor.RED,
                                        ),
                                    )
                                    return@runBlocking
                                }
                                player.sendMessage(
                                    Component.text(
                                        "サーバー '$name' を再起動しました。準備完了まで待機中...",
                                        NamedTextColor.YELLOW,
                                    ),
                                )
                            }

                            ServerStatus.RUNNING -> { // そのまま接続処理へ
                            }
                        }

                        // 未登録の場合、Velocityにサーバーを動的登録
                        // Docker環境では、コンテナはホスト名 "mc-{name}" のポート25565でアクセス可能
                        val dockerMode = System.getenv("DOCKER_MODE") != null
                        val host = if (dockerMode) "mc-$name" else (System.getenv("SERVER_HOST") ?: "localhost")
                        val port = if (dockerMode) 25565 else serverInfo.port
                        val velocityServerInfo =
                            com.velocitypowered.api.proxy.server.ServerInfo(
                                name,
                                InetSocketAddress(host, port),
                            )
                        if (server.getServer(name).isEmpty) {
                            server.registerServer(velocityServerInfo)
                            logger.info("サーバー '$name' を動的登録しました ($host:$port)")
                        }

                        val registeredServer = server.getServer(name).orElse(null)
                        if (registeredServer == null) {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' の登録に失敗しました。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        // ヘルスチェックで準備完了を待つ
                        val maxHealthChecks = 12
                        var healthy = plugin.managerClient.isServerHealthy(name)
                        if (!healthy) {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' の準備完了を待っています...",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                            for (attempt in 1..maxHealthChecks) {
                                if (!player.isActive) return@runBlocking
                                delay(5_000)
                                healthy = plugin.managerClient.isServerHealthy(name)
                                if (healthy) break
                                if (attempt % 3 == 0) {
                                    player.sendMessage(
                                        Component.text(
                                            "まだ起動中です... ($attempt/$maxHealthChecks)",
                                            NamedTextColor.YELLOW,
                                        ),
                                    )
                                }
                            }
                        }

                        if (!healthy) {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' の起動に時間がかかっています。しばらくしてから /dango join $name を再度お試しください。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        if (!player.isActive) return@runBlocking
                        player.sendMessage(Component.text("'$name' に接続中...", NamedTextColor.GREEN))
                        player.createConnectionRequest(registeredServer).fireAndForget()
                    }
                },
            ).schedule()
    }

    private fun handleStop(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango stop <名前>", NamedTextColor.RED))
            return
        }

        val name = args[1]

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val serverInfo = plugin.managerClient.getServer(name)
                        if (serverInfo == null) {
                            player.sendMessage(Component.text("サーバー '$name' が見つかりません。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        if (serverInfo.ownerUuid != player.uniqueId.toString()) {
                            player.sendMessage(Component.text("自分のサーバーのみ停止できます。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        player.sendMessage(Component.text("サーバー '$name' を停止中...", NamedTextColor.YELLOW))

                        val success = plugin.managerClient.stopServer(name, player.uniqueId.toString())
                        if (success) {
                            // Velocityの動的登録を解除
                            server.getServer(name).ifPresent { server.unregisterServer(it.serverInfo) }
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' を停止しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' の停止に失敗しました。",
                                    NamedTextColor.RED,
                                ),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleDelete(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango delete <名前>", NamedTextColor.RED))
            return
        }

        val name = args[1]

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val serverInfo = plugin.managerClient.getServer(name)
                        if (serverInfo == null) {
                            player.sendMessage(Component.text("サーバー '$name' が見つかりません。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        if (serverInfo.ownerUuid != player.uniqueId.toString()) {
                            player.sendMessage(Component.text("自分のサーバーのみ削除できます。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        player.sendMessage(Component.text("サーバー '$name' を削除中...", NamedTextColor.YELLOW))

                        val success = plugin.managerClient.deleteServer(name, player.uniqueId.toString())
                        if (success) {
                            // 登録済みの場合はVelocityから登録解除
                            server.getServer(name).ifPresent { registered ->
                                server.unregisterServer(registered.serverInfo)
                            }
                            player.sendMessage(Component.text("サーバー '$name' を削除しました。", NamedTextColor.GREEN))
                        } else {
                            player.sendMessage(
                                Component.text(
                                    "サーバー '$name' の削除に失敗しました。",
                                    NamedTextColor.RED,
                                ),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleInfo(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango info <名前>", NamedTextColor.RED))
            return
        }

        val name = args[1]

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val serverInfo = plugin.managerClient.getServer(name)
                        if (serverInfo == null) {
                            player.sendMessage(Component.text("サーバー '$name' が見つかりません。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        val statusColor =
                            when (serverInfo.status) {
                                ServerStatus.RUNNING -> NamedTextColor.GREEN
                                ServerStatus.STOPPED -> NamedTextColor.GRAY
                                ServerStatus.CREATING -> NamedTextColor.YELLOW
                                ServerStatus.FAILED -> NamedTextColor.RED
                            }

                        player.sendMessage(Component.text("--- サーバー: ${serverInfo.name} ---", NamedTextColor.GOLD))
                        player.sendMessage(
                            Component
                                .text("  ステータス: ", NamedTextColor.WHITE)
                                .append(Component.text(serverInfo.status.name, statusColor)),
                        )
                        player.sendMessage(
                            Component.text(
                                "  作成者: ${serverInfo.ownerName ?: serverInfo.ownerUuid}",
                                NamedTextColor.WHITE,
                            ),
                        )
                        player.sendMessage(
                            Component.text(
                                "  テンプレート: ${serverInfo.template}",
                                NamedTextColor.WHITE,
                            ),
                        )
                        player.sendMessage(
                            Component.text(
                                "  ゲームモード: ${serverInfo.gamemode}",
                                NamedTextColor.WHITE,
                            ),
                        )
                        player.sendMessage(
                            Component.text(
                                "  難易度: ${serverInfo.difficulty}",
                                NamedTextColor.WHITE,
                            ),
                        )
                        player.sendMessage(Component.text("  ポート: ${serverInfo.port}", NamedTextColor.WHITE))
                        player.sendMessage(
                            Component.text(
                                "  プレイヤー: ${serverInfo.playerCount}/${serverInfo.maxPlayers}",
                                NamedTextColor.WHITE,
                            ),
                        )
                        if (serverInfo.createdAt != null) {
                            player.sendMessage(
                                Component.text("  作成日時: ${serverInfo.createdAt}", NamedTextColor.WHITE),
                            )
                        }
                        player.sendMessage(
                            Component.text(
                                "  最終起動: ${serverInfo.lastActive ?: "なし"}",
                                NamedTextColor.WHITE,
                            ),
                        )
                    }
                },
            ).schedule()
    }

    private fun handleInvite(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango invite <プレイヤー> [役割]", NamedTextColor.RED))
            return
        }
        val targetName = args[1]
        val role =
            if (args.size >= 3) {
                try {
                    ServerRole.valueOf(args[2].uppercase())
                } catch (_: Exception) {
                    player.sendMessage(Component.text("無効な役割です。有効値: ADMIN, MEMBER", NamedTextColor.RED))
                    return
                }
            } else {
                ServerRole.MEMBER
            }

        if (role == ServerRole.OWNER || role == ServerRole.GUEST) {
            player.sendMessage(Component.text("$role として招待することはできません。", NamedTextColor.RED))
            return
        }

        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        val target = server.getPlayer(targetName).orElse(null)
        if (target == null) {
            player.sendMessage(
                Component.text(
                    "プレイヤー '$targetName' はオンラインではありません。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val success =
                            plugin.managerClient.createInvitation(
                                serverName,
                                player.uniqueId.toString(),
                                target.uniqueId.toString(),
                                role,
                            )
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "${target.username} を $role として招待しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                            target.sendMessage(
                                Component.text(
                                    "${player.username} から '$serverName' への招待が届いています！ /dango invitations で確認できます。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("招待の送信に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleKick(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango kick <プレイヤー>", NamedTextColor.RED))
            return
        }
        val targetName = args[1]
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        val target = server.getPlayer(targetName).orElse(null)
        val targetUuid = target?.uniqueId?.toString()
        if (targetUuid == null) {
            player.sendMessage(
                Component.text(
                    "プレイヤー '$targetName' はオンラインではありません。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val success =
                            plugin.managerClient.removeMember(
                                serverName,
                                targetUuid,
                                player.uniqueId.toString(),
                            )
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "$targetName を '$serverName' から削除しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("プレイヤーの削除に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleRole(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            player.sendMessage(Component.text("使用法: /dango role <プレイヤー> <ADMIN|MEMBER>", NamedTextColor.RED))
            return
        }
        val targetName = args[1]
        val roleName = args[2].uppercase()
        val role =
            when (roleName) {
                "ADMIN" -> ServerRole.ADMIN
                "MEMBER" -> ServerRole.MEMBER
                else -> {
                    player.sendMessage(Component.text("役割は ADMIN または MEMBER を指定してください。", NamedTextColor.RED))
                    return
                }
            }
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val target = plugin.managerClient.getPlayerByName(targetName)
                        if (target == null) {
                            player.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }
                        val success =
                            plugin.managerClient.updateMemberRole(
                                serverName,
                                target.uuid,
                                role,
                                player.uniqueId.toString(),
                            )
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "$targetName の役割を $role に変更しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("役割の変更に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleInvitations(player: Player) {
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val response = plugin.managerClient.getInvitations(player.uniqueId.toString())
                        if (response == null) {
                            player.sendMessage(Component.text("招待の取得に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }
                        val invitations = response.invitations
                        if (invitations.isEmpty()) {
                            player.sendMessage(Component.text("未承諾の招待はありません。", NamedTextColor.GRAY))
                            return@runBlocking
                        }
                        player.sendMessage(Component.text("--- 未承諾の招待 ---", NamedTextColor.GOLD))
                        for (inv in invitations) {
                            player.sendMessage(
                                Component
                                    .text("  #${inv.id}", NamedTextColor.WHITE)
                                    .append(Component.text(" ${inv.serverName}", NamedTextColor.YELLOW))
                                    .append(Component.text(" (${inv.role})", NamedTextColor.GRAY))
                                    .append(Component.text(" ${inv.inviterName} から", NamedTextColor.AQUA)),
                            )
                        }
                        player.sendMessage(
                            Component.text(
                                "/dango accept <id> または /dango decline <id> で応答",
                                NamedTextColor.GRAY,
                            ),
                        )
                    }
                },
            ).schedule()
    }

    private fun handleAcceptInvitation(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango accept <id>", NamedTextColor.RED))
            return
        }
        val id = args[1].toIntOrNull()
        if (id == null) {
            player.sendMessage(Component.text("無効な招待IDです。", NamedTextColor.RED))
            return
        }
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val success = plugin.managerClient.acceptInvitation(id, player.uniqueId.toString())
                        if (success) {
                            player.sendMessage(Component.text("招待を承諾しました！", NamedTextColor.GREEN))
                        } else {
                            player.sendMessage(Component.text("招待の承諾に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleDeclineInvitation(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango decline <id>", NamedTextColor.RED))
            return
        }
        val id = args[1].toIntOrNull()
        if (id == null) {
            player.sendMessage(Component.text("無効な招待IDです。", NamedTextColor.RED))
            return
        }
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val success = plugin.managerClient.declineInvitation(id, player.uniqueId.toString())
                        if (success) {
                            player.sendMessage(Component.text("招待を辞退しました。", NamedTextColor.YELLOW))
                        } else {
                            player.sendMessage(Component.text("招待の辞退に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleSettings(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            player.sendMessage(Component.text("使用法: /dango settings <キー> <値>", NamedTextColor.RED))
            player.sendMessage(
                Component.text(
                    "  キー: access_mode (PRIVATE/PUBLIC/PASSWORD), " +
                        "guest_gamemode (ADVENTURE/SURVIVAL/CREATIVE), " +
                        "password, allow_guest_start (true/false), " +
                        "difficulty (PEACEFUL/EASY/NORMAL/HARD)",
                    NamedTextColor.GRAY,
                ),
            )
            return
        }
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name
        val key = args[1].lowercase()
        val value = args[2]

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val settings =
                            when (key) {
                                "access_mode" -> {
                                    val mode =
                                        try {
                                            AccessMode.valueOf(value.uppercase())
                                        } catch (_: Exception) {
                                            player.sendMessage(
                                                Component.text(
                                                    "無効なモードです。有効値: PRIVATE, PUBLIC, PASSWORD",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@runBlocking
                                        }
                                    ServerSettingsRequest(accessMode = mode)
                                }

                                "guest_gamemode" -> {
                                    val gm =
                                        try {
                                            GameMode.valueOf(value.uppercase())
                                        } catch (_: Exception) {
                                            player.sendMessage(
                                                Component.text(
                                                    "無効なゲームモードです。",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@runBlocking
                                        }
                                    // クリエイティブサーバー以外ではクリエイティブを拒否
                                    if (gm == GameMode.CREATIVE) {
                                        val srvInfo =
                                            plugin.managerClient.getServer(
                                                serverName.removePrefix("mc-"),
                                            )
                                        if (srvInfo != null && srvInfo.gamemode != GameMode.CREATIVE) {
                                            player.sendMessage(
                                                Component.text(
                                                    "クリエイティブサーバー以外ではクリエイティブモードに設定できません。",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@runBlocking
                                        }
                                    }
                                    ServerSettingsRequest(guestGamemode = gm)
                                }

                                "password" -> ServerSettingsRequest(password = value)
                                "allow_guest_start" -> {
                                    val v =
                                        when (value.lowercase()) {
                                            "true", "on", "yes" -> true
                                            "false", "off", "no" -> false
                                            else -> {
                                                player.sendMessage(
                                                    Component.text(
                                                        "無効な値です。有効値: true, false",
                                                        NamedTextColor.RED,
                                                    ),
                                                )
                                                return@runBlocking
                                            }
                                        }
                                    ServerSettingsRequest(allowGuestStart = v)
                                }

                                "difficulty" -> {
                                    val d =
                                        try {
                                            Difficulty.valueOf(value.uppercase())
                                        } catch (_: Exception) {
                                            player.sendMessage(
                                                Component.text(
                                                    "無効な難易度です。有効値: PEACEFUL, EASY, NORMAL, HARD",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@runBlocking
                                        }
                                    ServerSettingsRequest(difficulty = d)
                                }

                                else -> {
                                    player.sendMessage(Component.text("不明な設定: $key", NamedTextColor.RED))
                                    return@runBlocking
                                }
                            }
                        val success =
                            plugin.managerClient.updateSettings(
                                serverName,
                                settings,
                                player.uniqueId.toString(),
                            )
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "設定 '$key' を '$value' に更新しました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                        } else {
                            player.sendMessage(Component.text("設定の更新に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleMembers(player: Player) {
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val response = plugin.managerClient.getMembers(serverName)
                        if (response == null) {
                            player.sendMessage(Component.text("メンバーの取得に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }
                        val members = response.members
                        if (members.isEmpty()) {
                            player.sendMessage(Component.text("メンバーはいません。", NamedTextColor.GRAY))
                            return@runBlocking
                        }
                        player.sendMessage(Component.text("--- $serverName のメンバー ---", NamedTextColor.GOLD))
                        for (m in members) {
                            val roleColor =
                                when (m.role) {
                                    ServerRole.OWNER -> NamedTextColor.RED
                                    ServerRole.ADMIN -> NamedTextColor.GOLD
                                    ServerRole.MEMBER -> NamedTextColor.GREEN
                                    ServerRole.GUEST -> NamedTextColor.GRAY
                                }
                            player.sendMessage(
                                Component
                                    .text("  ${m.playerName}", NamedTextColor.WHITE)
                                    .append(Component.text(" [${m.role}]", roleColor)),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleWeb(player: Player) {
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val managerClient = plugin.managerClient
                        val result =
                            managerClient.generateWebCode(
                                playerUuid = player.uniqueId.toString(),
                                playerName = player.username,
                            )
                        if (result == null) {
                            player.sendMessage(
                                Component.text(
                                    "Webコードの生成に失敗しました。再試行してください。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }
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
                                        .text("https://hosting.ymg24.org/login", NamedTextColor.AQUA)
                                        .clickEvent(
                                            net.kyori.adventure.text.event.ClickEvent
                                                .openUrl("https://hosting.ymg24.org/login"),
                                        ).hoverEvent(
                                            net.kyori.adventure.text.event.HoverEvent
                                                .showText(Component.text("クリックで開く")),
                                        ),
                                ),
                        )
                        player.sendMessage(
                            Component.text(
                                "上記URLでこのコードを入力してログインしてください。",
                                NamedTextColor.GRAY,
                            ),
                        )
                        player.sendMessage(Component.text("コードは5分で期限切れになります。", NamedTextColor.GRAY))
                        player.sendMessage(Component.empty())

                        // マイルストーン: Webダッシュボードを使った
                        val milestoneResult =
                            plugin.managerClient.achieveMilestone(player.uniqueId.toString(), MilestoneType.USE_YM_WEB)
                        if (milestoneResult?.achieved == true) {
                            player.sendMessage(
                                Component.text(
                                    "マイルストーン達成: ${milestoneResult.milestone.displayName}！(+$${milestoneResult.reward})",
                                    NamedTextColor.GOLD,
                                ),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handlePlayers(player: Player) {
        val allPlayers = server.allPlayers
        if (allPlayers.isEmpty()) {
            player.sendMessage(Component.text("オンラインのプレイヤーはいません。", NamedTextColor.GRAY))
            return
        }

        val byServer =
            allPlayers
                .groupBy { p ->
                    p.currentServer.map { it.serverInfo.name }.orElse("不明")
                }.toSortedMap()

        player.sendMessage(Component.text("--- オンラインプレイヤー (${allPlayers.size}人) ---", NamedTextColor.GOLD))
        for ((serverName, players) in byServer) {
            player.sendMessage(
                Component
                    .text("  $serverName", NamedTextColor.YELLOW)
                    .append(Component.text(" (${players.size}人)", NamedTextColor.DARK_GRAY)),
            )
            for (p in players) {
                player.sendMessage(Component.text("    - ${p.username}", NamedTextColor.WHITE))
            }
        }
    }

    private fun handleServerBan(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            player.sendMessage(Component.text("使用法: /dango ban <player> <reason>", NamedTextColor.RED))
            return
        }
        val targetName = args[1]
        val reason = args[2]
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // OWNER/ADMINのみBAN可能
                        val members = plugin.managerClient.getMembers(serverName)
                        val myRole = members?.members?.find { it.playerUuid == player.uniqueId.toString() }?.role
                        if (myRole == null || (myRole != ServerRole.OWNER && myRole != ServerRole.ADMIN)) {
                            player.sendMessage(
                                Component.text(
                                    "このサーバーでBANを実行する権限がありません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        // オンラインプレイヤーを先に確認、いなければDBで名前検索
                        val onlineTarget = server.getPlayer(targetName).orElse(null)
                        val targetUuid =
                            onlineTarget?.uniqueId?.toString()
                                ?: plugin.managerClient.getPlayerByName(targetName)?.uuid

                        if (targetUuid == null) {
                            player.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success =
                            plugin.managerClient.banFromServer(
                                serverName = serverName,
                                uuid = targetUuid,
                                bannedBy = player.uniqueId.toString(),
                                reason = reason,
                            )
                        if (success) {
                            player.sendMessage(
                                Component.text(
                                    "$targetName をこのサーバーからBANしました。",
                                    NamedTextColor.GREEN,
                                ),
                            )
                            // BAN後: そのサーバーにいるターゲットプレイヤーをlobbyへ転送
                            onlineTarget?.let { target ->
                                target.currentServer.ifPresent { cs ->
                                    if (cs.serverInfo.name == serverName) {
                                        server.getServer("lobby").ifPresent { lobby ->
                                            target.createConnectionRequest(lobby).fireAndForget()
                                        }
                                    }
                                }
                            }
                        } else {
                            player.sendMessage(Component.text("BANに失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleServerUnban(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            player.sendMessage(Component.text("使用法: /dango unban <player>", NamedTextColor.RED))
            return
        }
        val targetName = args[1]
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // OWNER/ADMINのみBAN解除可能
                        val members = plugin.managerClient.getMembers(serverName)
                        val myRole = members?.members?.find { it.playerUuid == player.uniqueId.toString() }?.role
                        if (myRole == null || (myRole != ServerRole.OWNER && myRole != ServerRole.ADMIN)) {
                            player.sendMessage(
                                Component.text(
                                    "このサーバーでBAN解除を実行する権限がありません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        // オンラインプレイヤーを先に確認、いなければDBで名前検索
                        val targetUuid =
                            server.getPlayer(targetName).map { it.uniqueId.toString() }.orElse(null)
                                ?: plugin.managerClient.getPlayerByName(targetName)?.uuid

                        if (targetUuid == null) {
                            player.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success =
                            plugin.managerClient.unbanFromServer(
                                serverName,
                                targetUuid,
                                player.uniqueId.toString(),
                            )
                        if (success) {
                            player.sendMessage(Component.text("$targetName のBAN解除をしました。", NamedTextColor.GREEN))
                        } else {
                            player.sendMessage(Component.text("BAN解除に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleServerBans(player: Player) {
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // OWNER/ADMINのみBANリスト閲覧可能
                        val members = plugin.managerClient.getMembers(serverName)
                        val myRole = members?.members?.find { it.playerUuid == player.uniqueId.toString() }?.role
                        if (myRole == null || (myRole != ServerRole.OWNER && myRole != ServerRole.ADMIN)) {
                            player.sendMessage(
                                Component.text(
                                    "このサーバーのBANリストを閲覧する権限がありません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val response = plugin.managerClient.listServerBans(serverName)
                        if (response == null) {
                            player.sendMessage(Component.text("BANリストの取得に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }
                        val bans = response.bans
                        if (bans.isEmpty()) {
                            player.sendMessage(
                                Component.text(
                                    "BANされているプレイヤーはいません。",
                                    NamedTextColor.GRAY,
                                ),
                            )
                            return@runBlocking
                        }
                        player.sendMessage(Component.text("--- $serverName のBANリスト ---", NamedTextColor.GOLD))
                        for (ban in bans) {
                            player.sendMessage(
                                Component
                                    .text("  ${ban.playerName}", NamedTextColor.WHITE)
                                    .append(Component.text(" 理由: ${ban.reason}", NamedTextColor.GRAY)),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleLike(player: Player) {
        val currentServer = player.currentServer.orElse(null)
        if (currentServer == null) {
            player.sendMessage(Component.text("サーバーに接続していません。", NamedTextColor.RED))
            return
        }
        val serverName = currentServer.serverInfo.name
        if (serverName in staticServers) {
            player.sendMessage(Component.text("静的サーバーにはいいねできません。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val result =
                            plugin.managerClient.toggleLike(player.uniqueId.toString(), serverName)
                        if (result == null) {
                            player.sendMessage(Component.text("いいねの処理に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }
                        if (result.liked) {
                            player.sendMessage(
                                Component
                                    .text("$serverName にいいねしました！ ", NamedTextColor.GREEN)
                                    .append(Component.text("(${result.likeCount})", NamedTextColor.GRAY)),
                            )
                        } else {
                            player.sendMessage(
                                Component
                                    .text("$serverName のいいねを取り消しました。", NamedTextColor.YELLOW)
                                    .append(Component.text(" (${result.likeCount})", NamedTextColor.GRAY)),
                            )
                        }
                    }
                },
            ).schedule()
    }

    private fun handleUserSetting(
        player: Player,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            player.sendMessage(Component.text("使用法: /dango user-setting <キー> <値>", NamedTextColor.RED))
            player.sendMessage(
                Component.text(
                    "  キー: show_menu_item (true/false)",
                    NamedTextColor.GRAY,
                ),
            )
            return
        }

        val key = args[1].lowercase()
        val value = args[2].lowercase()

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        when (key) {
                            "show_menu_item" -> {
                                val boolValue =
                                    when (value) {
                                        "true", "on", "yes" -> true
                                        "false", "off", "no" -> false
                                        else -> {
                                            player.sendMessage(
                                                Component.text(
                                                    "無効な値です。有効値: true, false",
                                                    NamedTextColor.RED,
                                                ),
                                            )
                                            return@runBlocking
                                        }
                                    }
                                val result =
                                    plugin.managerClient.updatePlayerSettings(
                                        player.uniqueId.toString(),
                                        PlayerSettingsUpdateRequest(showMenuItem = boolValue),
                                    )
                                if (result != null) {
                                    val statusText = if (boolValue) "有効" else "無効"
                                    player.sendMessage(
                                        Component.text(
                                            "メニューアイテムを${statusText}にしました。",
                                            NamedTextColor.GREEN,
                                        ),
                                    )
                                } else {
                                    player.sendMessage(
                                        Component.text("設定の変更に失敗しました。", NamedTextColor.RED),
                                    )
                                }
                            }

                            else -> {
                                player.sendMessage(
                                    Component.text("不明なキーです。有効なキー: show_menu_item", NamedTextColor.RED),
                                )
                            }
                        }
                    }
                },
            ).schedule()
    }

    override fun suggest(invocation: SimpleCommand.Invocation): List<String> {
        val args = invocation.arguments()

        return when {
            args.isEmpty() || (args.size == 1 && args[0].isNotEmpty()) -> {
                val subcommands =
                    listOf(
                        "list",
                        "create",
                        "join",
                        "stop",
                        "delete",
                        "info",
                        "invite",
                        "kick",
                        "role",
                        "invitations",
                        "accept",
                        "decline",
                        "settings",
                        "members",
                        "web",
                        "ban",
                        "unban",
                        "bans",
                        "players",
                        "like",
                        "menu",
                        "user-setting",
                    )
                if (args.isEmpty()) {
                    subcommands
                } else {
                    subcommands.filter { it.startsWith(args[0].lowercase()) }
                }
            }

            args.size == 2 && args[0].lowercase() in listOf("join", "info", "delete") -> {
                val serverNames = server.allServers.map { it.serverInfo.name }
                serverNames.filter { it.startsWith(args[1].lowercase()) }
            }

            args.size == 3 && args[0].lowercase() == "create" -> {
                ServerTemplate.entries
                    .map { it.name.lowercase() }
                    .filter { it.startsWith(args[2].lowercase()) }
            }

            args.size == 3 && args[0].lowercase() == "role" -> {
                listOf("ADMIN", "MEMBER").filter { it.startsWith(args[2].uppercase()) }
            }

            args.size == 4 && args[0].lowercase() == "create" -> {
                GameMode.entries
                    .map { it.name.lowercase() }
                    .filter { it.startsWith(args[3].lowercase()) }
            }

            else -> emptyList()
        }
    }
}
