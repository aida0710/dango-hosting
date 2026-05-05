package com.dango.paper.npc

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Villager
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class TutorialNpcManager(
    private val plugin: JavaPlugin,
) {
    companion object {
        val NPC_KEY = NamespacedKey("dango", "tutorial_npc")
        private const val PROXIMITY_DISTANCE_SQ = 25.0 // 5ブロック
    }

    private var npcEntity: Villager? = null
    private var lookTask: BukkitTask? = null
    private var particleTask: BukkitTask? = null
    private val notifiedPlayers = ConcurrentHashMap.newKeySet<UUID>()

    fun spawnNpc(location: Location) {
        removeNpc()

        val villager =
            location.world.spawn(location, Villager::class.java) { entity ->
                entity.setAI(false)
                entity.isInvulnerable = true
                entity.isSilent = true
                entity.setGravity(false)
                entity.isCollidable = false
                entity.isPersistent = true
                entity.villagerType = Villager.Type.PLAINS
                entity.profession = Villager.Profession.LIBRARIAN
                entity.customName(
                    net.kyori.adventure.text.Component
                        .text("案内人", net.kyori.adventure.text.format.NamedTextColor.GOLD)
                        .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD),
                )
                entity.isCustomNameVisible = true
                entity.persistentDataContainer.set(NPC_KEY, PersistentDataType.BYTE, 1.toByte())
            }

        npcEntity = villager
        startLookTask()
        startParticleTask()
        plugin.logger.info("チュートリアルNPCをスポーンしました: ${location.toVector()}")
    }

    fun removeNpc() {
        stopLookTask()
        stopParticleTask()
        npcEntity?.remove()
        npcEntity = null
    }

    private fun startLookTask() {
        lookTask =
            plugin.server.scheduler.runTaskTimer(
                plugin,
                Runnable {
                    val npc = npcEntity ?: return@Runnable
                    val nearest =
                        npc.world.players
                            .filter { it.location.distanceSquared(npc.location) <= 100.0 } // 10ブロック以内
                            .minByOrNull { it.location.distanceSquared(npc.location) }
                            ?: return@Runnable

                    val target = nearest.eyeLocation
                    val direction = target.toVector().subtract(npc.eyeLocation.toVector())
                    val loc = npc.location.clone()
                    loc.direction = direction
                    npc.teleport(loc)
                },
                10L,
                10L,
            )
    }

    private fun stopLookTask() {
        lookTask?.cancel()
        lookTask = null
    }

    private fun startParticleTask() {
        var tick = 0.0
        particleTask =
            plugin.server.scheduler.runTaskTimer(
                plugin,
                Runnable {
                    val npc = npcEntity ?: return@Runnable
                    val loc = npc.location.clone().add(0.0, 1.5, 0.0)

                    // エンチャントパーティクルを円形に生成
                    tick += 0.3
                    val x = Math.cos(tick) * 0.8
                    val z = Math.sin(tick) * 0.8
                    loc.world.spawnParticle(Particle.ENCHANT, loc.clone().add(x, 0.0, z), 3, 0.1, 0.2, 0.1, 0.0)

                    // 近接検知: 5ブロック以内のプレイヤーに通知
                    for (player in npc.world.players) {
                        val distSq = player.location.distanceSquared(npc.location)
                        if (distSq <= PROXIMITY_DISTANCE_SQ) {
                            if (notifiedPlayers.add(player.uniqueId)) {
                                player.sendActionBar(
                                    Component.text("右クリックで案内人に話しかけよう", NamedTextColor.GREEN),
                                )
                                player.playSound(player.location, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.0f)
                            }
                        } else {
                            notifiedPlayers.remove(player.uniqueId)
                        }
                    }
                },
                20L,
                20L,
            )
    }

    private fun stopParticleTask() {
        particleTask?.cancel()
        particleTask = null
    }

    fun spawnAtDefaultLocation() {
        val world =
            plugin.server.worlds.firstOrNull() ?: run {
                plugin.logger.warning("ワールドが見つかりません。NPC配置をスキップします")
                return
            }

        val npcLocation = Location(world, 31.0, 84.0, -4.5)
        npcLocation.yaw = -90f // スポーン方向を向く

        spawnNpc(npcLocation)
    }
}
