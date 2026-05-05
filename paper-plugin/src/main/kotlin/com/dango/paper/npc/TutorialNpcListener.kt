package com.dango.paper.npc

import com.dango.paper.gui.GuiManager
import com.dango.paper.gui.TutorialGui
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Villager
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerInteractAtEntityEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin

class TutorialNpcListener(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val walkthrough: TutorialWalkthrough,
) : Listener {
    @EventHandler
    fun onInteract(event: PlayerInteractEntityEvent) {
        val entity = event.rightClicked
        if (entity !is Villager) return

        val hasKey = entity.persistentDataContainer.has(TutorialNpcManager.NPC_KEY, PersistentDataType.BYTE)
        if (!hasKey) return

        event.isCancelled = true

        val player = event.player

        // サウンド・パーティクル演出
        player.playSound(player.location, Sound.ENTITY_VILLAGER_YES, 1.0f, 1.0f)
        entity.world.spawnParticle(
            Particle.HEART,
            entity.location.clone().add(0.0, 2.2, 0.0),
            3,
            0.3,
            0.2,
            0.3,
            0.0,
        )

        // ChestGUIを開く
        guiManager.openPage(player, TutorialGui(guiManager))

        // ウォークスルー進行
        walkthrough.onNpcInteract(player)
    }

    @EventHandler
    fun onInteractAt(event: PlayerInteractAtEntityEvent) {
        val entity = event.rightClicked
        if (entity !is Villager) return

        val hasKey = entity.persistentDataContainer.has(TutorialNpcManager.NPC_KEY, PersistentDataType.BYTE)
        if (!hasKey) return

        event.isCancelled = true
    }
}
