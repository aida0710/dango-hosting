package com.dango.paper.gui

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.Sign
import org.bukkit.block.sign.Side
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.SignChangeEvent
import org.bukkit.plugin.java.JavaPlugin

class SignInputGui(
    private val plugin: JavaPlugin,
    private val prompt: String,
    private val onSubmit: (Player, String) -> Unit,
) : Listener {
    private var signLocation: Location? = null
    private var originalBlockType: Material? = null

    fun open(player: Player) {
        plugin.server.pluginManager.registerEvents(this, plugin)

        // プレイヤーの足元に一時的な看板を設置（クライアントに確実に届く位置）
        val location =
            player.location.clone().apply {
                x = blockX + 0.5
                y = blockY.toDouble()
                z = blockZ + 0.5
            }
        signLocation = location
        originalBlockType = location.block.type
        location.block.type = Material.OAK_SIGN

        val sign = location.block.state as Sign
        sign.getSide(Side.FRONT).line(1, Component.text("^^^^^^^^^^"))
        sign.getSide(Side.FRONT).line(2, Component.text(prompt))
        sign.update(true, false)

        // クライアントへのブロック同期を待ってから看板エディタを開く
        Bukkit.getScheduler().runTaskLater(
            plugin,
            Runnable {
                player.openSign(sign, Side.FRONT)
            },
            2L,
        )
    }

    private fun restoreBlock() {
        val loc = signLocation ?: return
        val original = originalBlockType ?: return
        loc.block.type = original
        signLocation = null
        originalBlockType = null
    }

    @EventHandler
    fun onSignChange(event: SignChangeEvent) {
        val player = event.player
        event.isCancelled = true

        SignChangeEvent.getHandlerList().unregister(this)
        restoreBlock()

        val text =
            event
                .line(0)
                ?.let {
                    net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                        .plainText()
                        .serialize(it)
                }?.trim() ?: ""

        if (text.isNotEmpty()) {
            onSubmit(player, text)
        }
    }
}
