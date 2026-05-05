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

class TitleCommand(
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

        val args = invocation.arguments()

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        if (args.isEmpty()) {
                            source.sendMessage(
                                Component.text(
                                    "使い方: /dangotitle <称号> または /dangotitle clear",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                            return@runBlocking
                        }

                        if (args[0] == "clear") {
                            val success = plugin.managerClient.removeTitle(source.uniqueId.toString())
                            if (success) {
                                plugin.chatListener.cacheTitle(source.uniqueId, null)
                                source.sendMessage(Component.text("称号を削除しました", NamedTextColor.GREEN))
                            } else {
                                source.sendMessage(Component.text("称号の削除に失敗しました", NamedTextColor.RED))
                            }
                            return@runBlocking
                        }

                        val title = args.joinToString(" ")
                        val response = plugin.managerClient.setTitle(source.uniqueId.toString(), title)
                        if (response == null) {
                            source.sendMessage(Component.text("称号の設定に失敗しました", NamedTextColor.RED))
                            return@runBlocking
                        }

                        if (response.success) {
                            plugin.chatListener.cacheTitle(source.uniqueId, title)
                            source.sendMessage(Component.text(response.message, NamedTextColor.GREEN))

                            // マイルストーン: 称号を設定した
                            val milestoneResult =
                                plugin.managerClient.achieveMilestone(
                                    source.uniqueId.toString(),
                                    MilestoneType.SET_TITLE,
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
                        } else {
                            source.sendMessage(Component.text(response.message, NamedTextColor.RED))
                        }
                    }
                },
            ).schedule()
    }
}
