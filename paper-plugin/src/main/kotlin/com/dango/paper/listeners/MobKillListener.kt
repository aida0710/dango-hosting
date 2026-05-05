package com.dango.paper.listeners

import org.bukkit.entity.Monster
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class MobKillListener : Listener {
    private val buffer = ConcurrentHashMap<UUID, ConcurrentHashMap<String, Int>>()
    private val lock = Any()

    @EventHandler
    fun onEntityDeath(event: EntityDeathEvent) {
        val entity = event.entity
        val killer = entity.killer ?: return
        if (killer.gameMode != org.bukkit.GameMode.SURVIVAL) return
        if (entity !is Monster && !isBossMob(entity)) return

        val mobType = "minecraft:${entity.type.key.key}"

        buffer
            .getOrPut(killer.uniqueId) { ConcurrentHashMap() }
            .merge(mobType, 1) { old, new -> old + new }
    }

    private fun isBossMob(entity: org.bukkit.entity.LivingEntity): Boolean =
        entity.type.key.key in setOf("ender_dragon", "wither", "elder_guardian", "warden")

    fun drainBuffer(): Map<UUID, Map<String, Int>> =
        synchronized(lock) {
            val snapshot = HashMap<UUID, Map<String, Int>>()
            for ((uuid, mobs) in buffer) {
                snapshot[uuid] = HashMap(mobs)
            }
            buffer.clear()
            snapshot
        }

    fun mergeBack(data: Map<UUID, Map<String, Int>>) =
        synchronized(lock) {
            for ((uuid, mobs) in data) {
                val playerMap = buffer.getOrPut(uuid) { ConcurrentHashMap() }
                for ((mobType, count) in mobs) {
                    playerMap.merge(mobType, count) { old, new -> old + new }
                }
            }
        }
}
