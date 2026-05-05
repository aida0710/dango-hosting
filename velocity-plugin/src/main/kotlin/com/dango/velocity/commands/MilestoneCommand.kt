package com.dango.velocity.commands

import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger

class MilestoneCommand(
    private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) : SimpleCommand {
    private val pageSize = 36

    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()

        if (source !is Player) {
            source.sendMessage(Component.text("このコマンドはプレイヤーのみ使用できます。", NamedTextColor.RED))
            return
        }

        val page = (invocation.arguments().firstOrNull()?.toIntOrNull() ?: 1).coerceAtLeast(1)

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val response = plugin.managerClient.getPlayerMilestones(source.uniqueId.toString())
                        if (response == null) {
                            source.sendMessage(
                                Component.text(
                                    "マイルストーンの取得に失敗しました。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val totalPages = maxOf(1, (response.milestones.size + pageSize - 1) / pageSize)
                        val currentPage = page.coerceAtMost(totalPages)
                        val start = (currentPage - 1) * pageSize
                        val pageMilestones = response.milestones.drop(start).take(pageSize)

                        source.sendMessage(
                            Component.text(
                                "--- マイルストーン (${response.achievedCount}/${response.totalCount})" +
                                    " ページ $currentPage/$totalPages ---",
                                NamedTextColor.GOLD,
                            ),
                        )
                        for (entry in pageMilestones) {
                            val icon = if (entry.achieved) "\u2714" else "\u2716"
                            val color = if (entry.achieved) NamedTextColor.GREEN else NamedTextColor.GRAY
                            source.sendMessage(
                                Component
                                    .text("  $icon ", color)
                                    .append(Component.text(entry.displayName, color)),
                            )
                        }

                        if (currentPage < totalPages) {
                            source.sendMessage(
                                Component.text(
                                    "次のページ: /milestone ${currentPage + 1}",
                                    NamedTextColor.YELLOW,
                                ),
                            )
                        }
                    }
                },
            ).schedule()
    }
}
