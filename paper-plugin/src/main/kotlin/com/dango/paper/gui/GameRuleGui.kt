package com.dango.paper.gui

import com.dango.paper.ManagerClient
import com.dango.paper.gui.MainMenuGui.Companion.createItem
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.GameRule
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class GameRuleGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("ゲームルール") {
    companion object {
        private data class GameRuleEntry(
            val rule: GameRule<Boolean>,
            val displayName: String,
            val icon: Material,
        )

        private val RULES =
            listOf(
                GameRuleEntry(GameRule.DO_MOB_SPAWNING, "Mobスポーン", Material.ZOMBIE_HEAD),
                GameRuleEntry(GameRule.DO_DAYLIGHT_CYCLE, "昼夜サイクル", Material.CLOCK),
                GameRuleEntry(GameRule.DO_WEATHER_CYCLE, "天候変化", Material.WATER_BUCKET),
                GameRuleEntry(GameRule.KEEP_INVENTORY, "インベントリ保持", Material.CHEST),
                GameRuleEntry(GameRule.MOB_GRIEFING, "Mob破壊", Material.CREEPER_HEAD),
                GameRuleEntry(GameRule.DO_FIRE_TICK, "火の延焼", Material.FLINT_AND_STEEL),
                GameRuleEntry(GameRule.DO_TILE_DROPS, "ブロックドロップ", Material.DIAMOND_PICKAXE),
                GameRuleEntry(GameRule.DO_INSOMNIA, "ファントムスポーン", Material.PHANTOM_MEMBRANE),
            )

        // 27スロットの中央行に配置 (slot 9~17)
        private const val SLOT_OFFSET = 9
    }

    override fun open(player: Player) {
        val world = player.world
        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

        RULES.forEachIndexed { index, entry ->
            val slot = SLOT_OFFSET + index
            val enabled = world.getGameRuleValue(entry.rule) ?: false
            inventory.setItem(slot, createRuleItem(entry, enabled))
        }

        inventory.setItem(22, createItem(Material.BARRIER, "戻る"))

        player.openInventory(inventory)
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        if (event.rawSlot == 22) {
            player.closeInventory()
            guiManager.openPage(player, SettingsGui(plugin, guiManager, managerClient, serverName))
            return
        }

        val ruleIndex = event.rawSlot - SLOT_OFFSET
        if (ruleIndex < 0 || ruleIndex >= RULES.size) return

        val entry = RULES[ruleIndex]
        val world = player.world
        val current = world.getGameRuleValue(entry.rule) ?: false
        val newValue = !current

        world.setGameRule(entry.rule, newValue)

        val statusText = if (newValue) "ON" else "OFF"
        val statusColor = if (newValue) NamedTextColor.GREEN else NamedTextColor.RED
        player.sendMessage(
            Component
                .text("${entry.displayName}を ", NamedTextColor.WHITE)
                .append(Component.text(statusText, statusColor))
                .append(Component.text(" に変更しました。", NamedTextColor.WHITE)),
        )

        // GUI更新
        player.closeInventory()
        guiManager.openPage(player, GameRuleGui(plugin, guiManager, managerClient, serverName))
    }

    private fun createRuleItem(
        entry: GameRuleEntry,
        enabled: Boolean,
    ): ItemStack {
        val material = if (enabled) Material.LIME_DYE else Material.RED_DYE
        val item = ItemStack(material)
        val statusText = if (enabled) "ON" else "OFF"
        val statusColor = if (enabled) NamedTextColor.GREEN else NamedTextColor.RED

        item.editMeta { meta ->
            meta.displayName(
                Component
                    .text(entry.displayName, NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false),
            )
            meta.lore(
                listOf(
                    Component
                        .text("状態: ", NamedTextColor.GRAY)
                        .append(Component.text(statusText, statusColor))
                        .decoration(TextDecoration.ITALIC, false),
                    Component
                        .text("クリックで切替", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false),
                ),
            )
        }
        return item
    }
}
