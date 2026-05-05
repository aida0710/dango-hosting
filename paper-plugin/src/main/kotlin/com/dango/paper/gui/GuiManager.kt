package com.dango.paper.gui

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class GuiManager : Listener {
    private val playerPages = ConcurrentHashMap<UUID, GuiPage>()
    private val reopening = ConcurrentHashMap<UUID, Boolean>()

    fun openPage(
        player: Player,
        page: GuiPage,
    ) {
        if (playerPages.containsKey(player.uniqueId)) {
            reopening[player.uniqueId] = true
        }
        playerPages[player.uniqueId] = page
        page.open(player)
    }

    fun registerPage(
        player: Player,
        page: GuiPage,
    ) {
        playerPages[player.uniqueId] = page
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val page = playerPages[player.uniqueId] ?: return
        val title = PlainTextComponentSerializer.plainText().serialize(event.view.title())
        if (!page.matches(title)) return
        event.isCancelled = true
        page.onClick(event)
    }

    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        if (reopening.remove(player.uniqueId) != null) return
        val page = playerPages[player.uniqueId] ?: return
        val title = PlainTextComponentSerializer.plainText().serialize(event.view.title())
        if (!page.matches(title)) return
        page.onClose(player)
        playerPages.remove(player.uniqueId)
    }
}
