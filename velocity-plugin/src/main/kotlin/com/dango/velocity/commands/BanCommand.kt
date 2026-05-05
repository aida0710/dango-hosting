package com.dango.velocity.commands

import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.ProxyServer
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger

class BanCommand(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        val args = invocation.arguments()

        if (!source.hasPermission("dango.ban")) {
            source.sendMessage(Component.text("権限がありません。", NamedTextColor.RED))
            return
        }

        if (args.isEmpty()) {
            sendUsage(source)
            return
        }

        when (args[0].lowercase()) {
            "add" -> handleAdd(source, args)
            "remove" -> handleRemove(source, args)
            "list" -> handleList(source)
            else -> sendUsage(source)
        }
    }

    private fun sendUsage(source: com.velocitypowered.api.command.CommandSource) {
        source.sendMessage(Component.text("--- Ban Commands ---", NamedTextColor.GOLD))
        source.sendMessage(
            Component
                .text("/dangoban add <player> <reason> [duration_seconds]", NamedTextColor.YELLOW)
                .append(Component.text(" - ネットワークBAN", NamedTextColor.GRAY)),
        )
        source.sendMessage(
            Component
                .text("/dangoban remove <player>", NamedTextColor.YELLOW)
                .append(Component.text(" - BAN解除", NamedTextColor.GRAY)),
        )
        source.sendMessage(
            Component
                .text("/dangoban list", NamedTextColor.YELLOW)
                .append(Component.text(" - BANリスト表示", NamedTextColor.GRAY)),
        )
    }

    private fun handleAdd(
        source: com.velocitypowered.api.command.CommandSource,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            source.sendMessage(
                Component.text(
                    "使用法: /dangoban add <player> <reason> [duration_seconds]",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        val targetName = args[1]
        val reason = args[2]
        val durationSeconds = args.getOrNull(3)?.toLongOrNull()

        val sourceUuid =
            if (source is com.velocitypowered.api.proxy.Player) {
                source.uniqueId.toString()
            } else {
                "CONSOLE"
            }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // オンラインプレイヤーを先に確認、いなければDBで名前検索
                        val onlineTarget = server.getPlayer(targetName).orElse(null)
                        val targetUuid =
                            onlineTarget?.uniqueId?.toString()
                                ?: plugin.managerClient.getPlayerByName(targetName)?.uuid

                        if (targetUuid == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success =
                            plugin.managerClient.banPlayer(
                                uuid = targetUuid,
                                bannedBy = sourceUuid,
                                reason = reason,
                                durationSeconds = durationSeconds,
                            )
                        if (success) {
                            source.sendMessage(
                                Component.text(
                                    "$targetName をBANしました。理由: $reason",
                                    NamedTextColor.GREEN,
                                ),
                            )
                            onlineTarget?.disconnect(Component.text("BANされました: $reason", NamedTextColor.RED))
                        } else {
                            source.sendMessage(Component.text("BANに失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleRemove(
        source: com.velocitypowered.api.command.CommandSource,
        args: Array<String>,
    ) {
        if (args.size < 2) {
            source.sendMessage(Component.text("使用法: /dangoban remove <player>", NamedTextColor.RED))
            return
        }

        val targetName = args[1]

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        // オンラインプレイヤーを先に確認、いなければDBで名前検索
                        val targetUuid =
                            server.getPlayer(targetName).map { it.uniqueId.toString() }.orElse(null)
                                ?: plugin.managerClient.getPlayerByName(targetName)?.uuid

                        if (targetUuid == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success = plugin.managerClient.unbanPlayer(targetUuid)
                        if (success) {
                            source.sendMessage(Component.text("$targetName のBANを解除しました。", NamedTextColor.GREEN))
                        } else {
                            source.sendMessage(Component.text("BAN解除に失敗しました。", NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }

    private fun handleList(source: com.velocitypowered.api.command.CommandSource) {
        // ネットワークBANリストは公開API経由で取得可能
        source.sendMessage(
            Component.text(
                "ネットワークBANリストはWebダッシュボードで確認できます: /dangobans",
                NamedTextColor.YELLOW,
            ),
        )
    }

    override fun suggest(invocation: SimpleCommand.Invocation): List<String> {
        val args = invocation.arguments()
        return when {
            args.isEmpty() || args.size == 1 -> {
                listOf("add", "remove", "list").filter { it.startsWith(args.getOrElse(0) { "" }.lowercase()) }
            }

            args.size == 2 && args[0].lowercase() in listOf("add", "remove") -> {
                server.allPlayers.map { it.username }.filter { it.startsWith(args[1]) }
            }

            else -> emptyList()
        }
    }

    override fun hasPermission(invocation: SimpleCommand.Invocation): Boolean =
        invocation.source().hasPermission("dango.ban")
}
