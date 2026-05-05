package com.dango.paper.gui

import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent

abstract class GuiPage(
    val title: String,
) {
    open fun matches(rawTitle: String): Boolean = rawTitle == title

    abstract fun open(player: Player)

    abstract fun onClick(event: InventoryClickEvent)

    open fun onClose(player: Player) {}
}
