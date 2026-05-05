package com.dango.velocity.commands

import com.dango.common.api.MilestoneType
import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger

class RankCommand(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        if (source !is Player) {
            source.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val rank = plugin.managerClient.getRank(source.uniqueId.toString())
                        if (rank == null) {
                            source.sendMessage(Component.text("ランク情報の取得に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        source.sendMessage(Component.text("--- あなたのランク ---", NamedTextColor.GOLD))
                        source.sendMessage(
                            Component
                                .text("  ランク: ", NamedTextColor.WHITE)
                                .append(Component.text(rank.rank.name, NamedTextColor.GREEN)),
                        )
                        source.sendMessage(
                            Component.text(
                                "  サーバー数: ${rank.currentServers}/${rank.maxServers}",
                                NamedTextColor.WHITE,
                            ),
                        )

                        val next = rank.rank.next()
                        if (next != null) {
                            source.sendMessage(
                                Component.text(
                                    "  次のランク: ${next.name} (${next.maxServers}サーバー) - 費用: ${next.upgradeCost}",
                                    NamedTextColor.GRAY,
                                ),
                            )
                            source.sendMessage(
                                Component.text(
                                    "  /rankup でアップグレードできます。",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                        } else {
                            source.sendMessage(Component.text("  最高ランクに到達しています！", NamedTextColor.AQUA))
                        }
                    }
                },
            ).schedule()
    }
}

class RankUpCommand(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        if (source !is Player) {
            source.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        when (val result = plugin.managerClient.purchaseRankUp(source.uniqueId.toString())) {
                            is com.dango.common.client.RankUpResult.Success -> {
                                source.sendMessage(
                                    Component
                                        .text(
                                            "${result.response.rank.name} にランクアップしました！",
                                            NamedTextColor.GREEN,
                                        ).append(
                                            Component.text(
                                                " サーバー上限: ${result.response.maxServers}",
                                                NamedTextColor.GRAY,
                                            ),
                                        ),
                                )

                                // マイルストーン: ランクアップした
                                val milestoneResult =
                                    plugin.managerClient.achieveMilestone(
                                        source.uniqueId.toString(),
                                        MilestoneType.RANKUP,
                                    )
                                if (milestoneResult?.achieved == true) {
                                    source.sendMessage(
                                        Component.text(
                                            "マイルストーン達成: " +
                                                "${milestoneResult.milestone.displayName}！" +
                                                "(+$${milestoneResult.reward})",
                                            NamedTextColor.GOLD,
                                        ),
                                    )
                                }
                            }

                            is com.dango.common.client.RankUpResult.MaxRank -> {
                                source.sendMessage(
                                    Component.text(
                                        "すでに最高ランクに到達しています！",
                                        NamedTextColor.AQUA,
                                    ),
                                )
                            }

                            is com.dango.common.client.RankUpResult.InsufficientBalance -> {
                                source.sendMessage(
                                    Component.text(
                                        "残高が不足しています。/money で残高を確認してください。",
                                        NamedTextColor.RED,
                                    ),
                                )
                            }

                            is com.dango.common.client.RankUpResult.Error -> {
                                source.sendMessage(Component.text("ランクアップに失敗しました。", NamedTextColor.RED))
                            }
                        }
                    }
                },
            ).schedule()
    }
}
