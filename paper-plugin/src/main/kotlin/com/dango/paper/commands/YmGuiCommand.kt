package com.dango.paper.commands

import com.dango.paper.ManagerClient
import com.dango.paper.gui.GuiManager
import com.dango.paper.gui.MainMenuGui
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

class YmGuiCommand(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : CommandExecutor {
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

        guiManager.openPage(sender, MainMenuGui(plugin, guiManager, managerClient, serverName))
        return true
    }
}
