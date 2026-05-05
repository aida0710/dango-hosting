package com.dango.paper.listeners

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class BlockBreakListener : Listener {
    private val buffer = ConcurrentHashMap<UUID, ConcurrentHashMap<String, Int>>()
    private val lock = Any()

    @EventHandler
    fun onBlockBreak(event: BlockBreakEvent) {
        val player = event.player
        if (player.gameMode != org.bukkit.GameMode.SURVIVAL) return

        val blockId = "minecraft:${event.block.type.key.key}"

        buffer
            .getOrPut(player.uniqueId) { ConcurrentHashMap() }
            .merge(blockId, 1) { old, new -> old + new }
    }

    fun drainBuffer(): Map<UUID, Map<String, Int>> =
        synchronized(lock) {
            val snapshot = HashMap<UUID, Map<String, Int>>()
            for ((uuid, blocks) in buffer) {
                snapshot[uuid] = HashMap(blocks)
            }
            buffer.clear()
            snapshot
        }

    fun mergeBack(data: Map<UUID, Map<String, Int>>) =
        synchronized(lock) {
            for ((uuid, blocks) in data) {
                val playerMap = buffer.getOrPut(uuid) { ConcurrentHashMap() }
                for ((blockId, count) in blocks) {
                    playerMap.merge(blockId, count) { old, new -> old + new }
                }
            }
        }
}
