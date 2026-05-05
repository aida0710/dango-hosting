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

class MoneyCommand(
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

        when {
            args.isEmpty() -> showBalance(source)
            args[0].equals("pay", ignoreCase = true) -> handlePay(source, args)
            args[0].equals("give", ignoreCase = true) -> handleGive(source, args)
            args[0].equals("take", ignoreCase = true) -> handleTake(source, args)
            args[0].equals("set", ignoreCase = true) -> handleSet(source, args)
            else -> showOtherBalance(source, args[0])
        }
    }

    private fun showBalance(source: Player) {
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val playerData = plugin.managerClient.getPlayer(source.uniqueId.toString())
                        if (playerData == null) {
                            source.sendMessage(Component.text("残高の取得に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }
                        source.sendMessage(
                            Component
                                .text("残高: ", NamedTextColor.GOLD)
                                .append(Component.text("$${playerData.balance}", NamedTextColor.GREEN)),
                        )

                        // マイルストーン: /moneyコマンドを使った
                        val milestoneResult =
                            plugin.managerClient.achieveMilestone(source.uniqueId.toString(), MilestoneType.USE_MONEY)
                        if (milestoneResult?.achieved == true) {
                            source.sendMessage(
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

    private fun showOtherBalance(
        source: Player,
        targetName: String,
    ) {
        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val playerData = plugin.managerClient.getPlayerByName(targetName)
                        if (playerData == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }
                        source.sendMessage(
                            Component
                                .text("${playerData.name} の残高: ", NamedTextColor.GOLD)
                                .append(Component.text("$${playerData.balance}", NamedTextColor.GREEN)),
                        )
                    }
                },
            ).schedule()
    }

    @Suppress("ReturnCount", "LongMethod")
    private fun handlePay(
        source: Player,
        args: Array<String>,
    ) {
        if (args.size < 3) {
            source.sendMessage(Component.text("使用法: /money pay <プレイヤー> <金額>", NamedTextColor.RED))
            return
        }

        val targetName = args[1]
        val amount = args[2].toLongOrNull()

        if (amount == null || amount <= 0) {
            source.sendMessage(Component.text("金額は正の数で指定してください。", NamedTextColor.RED))
            return
        }

        val targetPlayer = server.getPlayer(targetName).orElse(null)
        if (targetPlayer == null) {
            source.sendMessage(
                Component.text(
                    "プレイヤー '$targetName' はオンラインではありません。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        if (targetPlayer.uniqueId == source.uniqueId) {
            source.sendMessage(Component.text("自分自身には送金できません。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val currentServer = source.currentServer.orElse(null)
                        if (currentServer != null) {
                            val serverInfo = plugin.managerClient.getServer(currentServer.serverInfo.name)
                            if (serverInfo != null && !serverInfo.gamemode.isEconomyEnabled()) {
                                source.sendMessage(
                                    Component.text(
                                        "このサーバーでは経済機能が無効です（クリエイティブモード）。",
                                        NamedTextColor.RED,
                                    ),
                                )
                                return@runBlocking
                            }
                        }

                        val serverName = currentServer?.serverInfo?.name

                        val result =
                            plugin.managerClient.transferBalance(
                                fromUuid = source.uniqueId.toString(),
                                toUuid = targetPlayer.uniqueId.toString(),
                                amount = amount,
                                reason = "Payment from ${source.username} to ${targetPlayer.username}",
                                serverName = serverName,
                            )

                        if (result == null) {
                            source.sendMessage(
                                Component.text(
                                    "送金に失敗しました。再試行してください。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        if (!result.success) {
                            source.sendMessage(Component.text(result.message, NamedTextColor.RED))
                            return@runBlocking
                        }

                        source.sendMessage(
                            Component
                                .text("${targetPlayer.username} に ", NamedTextColor.GREEN)
                                .append(Component.text("$$amount", NamedTextColor.GOLD))
                                .append(Component.text(" を送金しました", NamedTextColor.GREEN)),
                        )

                        targetPlayer.sendMessage(
                            Component
                                .text("${source.username} から ", NamedTextColor.GREEN)
                                .append(Component.text("$$amount", NamedTextColor.GOLD))
                                .append(Component.text(" を受け取りました", NamedTextColor.GREEN)),
                        )

                        logger.info("${source.username} が ${targetPlayer.username} に $$amount を送金しました")

                        // マイルストーン: 他プレイヤーに送金した
                        val milestoneResult =
                            plugin.managerClient.achieveMilestone(
                                source.uniqueId.toString(),
                                MilestoneType.USE_PAY,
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
                },
            ).schedule()
    }

    private fun handleGive(
        source: Player,
        args: Array<String>,
    ) {
        if (!isOp(source)) {
            source.sendMessage(Component.text("このコマンドはOP専用です。", NamedTextColor.RED))
            return
        }

        if (args.size < 3) {
            source.sendMessage(Component.text("使用法: /money give <プレイヤー> <金額>", NamedTextColor.RED))
            return
        }

        val targetName = args[1]
        val amount = args[2].toLongOrNull()

        if (amount == null || amount <= 0) {
            source.sendMessage(Component.text("金額は正の数で指定してください。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val targetData = plugin.managerClient.getPlayerByName(targetName)
                        if (targetData == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success =
                            plugin.managerClient.updateBalance(
                                uuid = targetData.uuid,
                                amount = amount,
                                reason = "Admin give by ${source.username}",
                                serverName = null,
                            )

                        if (!success) {
                            source.sendMessage(Component.text("通貨付与に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        source.sendMessage(
                            Component
                                .text("$targetName に ", NamedTextColor.GREEN)
                                .append(Component.text("$$amount", NamedTextColor.GOLD))
                                .append(Component.text(" を付与しました", NamedTextColor.GREEN)),
                        )
                        logger.info("${source.username} が $targetName に $$amount を付与しました")
                    }
                },
            ).schedule()
    }

    private fun handleTake(
        source: Player,
        args: Array<String>,
    ) {
        if (!isOp(source)) {
            source.sendMessage(Component.text("このコマンドはOP専用です。", NamedTextColor.RED))
            return
        }

        if (args.size < 3) {
            source.sendMessage(Component.text("使用法: /money take <プレイヤー> <金額>", NamedTextColor.RED))
            return
        }

        val targetName = args[1]
        val amount = args[2].toLongOrNull()

        if (amount == null || amount <= 0) {
            source.sendMessage(Component.text("金額は正の数で指定してください。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val targetData = plugin.managerClient.getPlayerByName(targetName)
                        if (targetData == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val success =
                            plugin.managerClient.updateBalance(
                                uuid = targetData.uuid,
                                amount = -amount,
                                reason = "Admin take by ${source.username}",
                                serverName = null,
                            )

                        if (!success) {
                            source.sendMessage(Component.text("通貨没収に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        source.sendMessage(
                            Component
                                .text("$targetName から ", NamedTextColor.GREEN)
                                .append(Component.text("$$amount", NamedTextColor.GOLD))
                                .append(Component.text(" を没収しました", NamedTextColor.GREEN)),
                        )
                        logger.info("${source.username} が $targetName から $$amount を没収しました")
                    }
                },
            ).schedule()
    }

    private fun handleSet(
        source: Player,
        args: Array<String>,
    ) {
        if (!isOp(source)) {
            source.sendMessage(Component.text("このコマンドはOP専用です。", NamedTextColor.RED))
            return
        }

        if (args.size < 3) {
            source.sendMessage(Component.text("使用法: /money set <プレイヤー> <金額>", NamedTextColor.RED))
            return
        }

        val targetName = args[1]
        val targetAmount = args[2].toLongOrNull()

        if (targetAmount == null || targetAmount < 0) {
            source.sendMessage(Component.text("金額は0以上の数で指定してください。", NamedTextColor.RED))
            return
        }

        server.scheduler
            .buildTask(
                plugin,
                Runnable {
                    runBlocking {
                        val targetData = plugin.managerClient.getPlayerByName(targetName)
                        if (targetData == null) {
                            source.sendMessage(
                                Component.text(
                                    "プレイヤー '$targetName' が見つかりません。",
                                    NamedTextColor.RED,
                                ),
                            )
                            return@runBlocking
                        }

                        val diff = targetAmount - targetData.balance
                        val success =
                            plugin.managerClient.updateBalance(
                                uuid = targetData.uuid,
                                amount = diff,
                                reason = "Admin set by ${source.username} (${targetData.balance} -> $targetAmount)",
                                serverName = null,
                            )

                        if (!success) {
                            source.sendMessage(Component.text("残高設定に失敗しました。", NamedTextColor.RED))
                            return@runBlocking
                        }

                        source.sendMessage(
                            Component
                                .text("$targetName の残高を ", NamedTextColor.GREEN)
                                .append(Component.text("$$targetAmount", NamedTextColor.GOLD))
                                .append(Component.text(" に設定しました", NamedTextColor.GREEN)),
                        )
                        logger.info("${source.username} が $targetName の残高を $$targetAmount に設定しました")
                    }
                },
            ).schedule()
    }

    private fun isOp(source: Player): Boolean = plugin.ops.contains(source.username)

    override fun suggest(invocation: SimpleCommand.Invocation): List<String> {
        val source = invocation.source()
        val args = invocation.arguments()

        return when {
            args.size <= 1 -> {
                val prefix = if (args.isNotEmpty()) args[0].lowercase() else ""
                val subcommands = mutableListOf("pay")
                if (source is Player && isOp(source)) {
                    subcommands.addAll(listOf("give", "take", "set"))
                }
                val playerNames = server.allPlayers.map { it.username }
                (subcommands + playerNames).filter { it.lowercase().startsWith(prefix) }
            }

            args.size == 2 && args[0].lowercase() in listOf("pay", "give", "take", "set") -> {
                val prefix = args[1].lowercase()
                server.allPlayers
                    .map { it.username }
                    .filter { it.lowercase().startsWith(prefix) }
            }

            else -> emptyList()
        }
    }
}
