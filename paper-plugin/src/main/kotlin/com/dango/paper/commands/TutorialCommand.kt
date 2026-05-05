package com.dango.paper.commands

import com.dango.paper.gui.GuiManager
import com.dango.paper.gui.TutorialGui
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

class TutorialCommand(
    private val guiManager: GuiManager,
) : CommandExecutor,
    TabCompleter {
    override fun onCommand(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>,
    ): Boolean {
        if (sender !is Player) {
            sender.sendMessage(Component.text("プレイヤーのみ使用できます。", NamedTextColor.RED))
            return true
        }

        if (args.isEmpty()) {
            guiManager.openPage(sender, TutorialGui(guiManager))
            return true
        }

        val category = args[0].lowercase()
        if (category in TutorialGui.CATEGORY_IDS) {
            guiManager.openPage(sender, TutorialGui(guiManager, category))
        } else {
            sender.sendMessage(Component.text("不明なカテゴリです: $category", NamedTextColor.RED))
        }
        return true
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>,
    ): List<String> {
        if (args.size == 1) {
            return TutorialGui.CATEGORY_IDS.filter { it.startsWith(args[0].lowercase()) }
        }
        return emptyList()
    }
}
