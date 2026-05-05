package com.dango.paper.gui

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.ItemStack

class ConfirmationGui(
    private val guiManager: GuiManager,
    private val message: String,
    private val onConfirm: (Player) -> Unit,
    private val onCancel: (Player) -> Unit,
) : GuiPage("確認") {
    override fun open(player: Player) {
        val inventory = Bukkit.createInventory(null, 27, Component.text(title))

        // Message display (slot 4)
        val info = ItemStack(Material.PAPER)
        info.editMeta { meta ->
            meta.displayName(Component.text(message, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(4, info)

        // Confirm button (slot 11)
        val confirm = ItemStack(Material.LIME_WOOL)
        confirm.editMeta { meta ->
            meta.displayName(Component.text("確認", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(11, confirm)

        // Cancel button (slot 15)
        val cancel = ItemStack(Material.RED_WOOL)
        cancel.editMeta { meta ->
            meta.displayName(Component.text("キャンセル", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(15, cancel)

        player.openInventory(inventory)
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        when (event.rawSlot) {
            11 -> {
                player.closeInventory()
                onConfirm(player)
            }

            15 -> {
                player.closeInventory()
                onCancel(player)
            }
        }
    }
}
