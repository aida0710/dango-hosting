package com.dango.paper.scheduler

import com.dango.common.api.BatchStatsEntry
import com.dango.common.api.BatchStatsRequest
import com.dango.paper.ManagerClient
import com.dango.paper.listeners.BlockBreakListener
import com.dango.paper.listeners.BlockPlaceListener
import com.dango.paper.listeners.MobKillListener
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask
import java.util.*
import java.util.logging.Logger

class BatchReporter(
    private val plugin: JavaPlugin,
    private val managerClient: ManagerClient,
    private val blockBreakListener: BlockBreakListener,
    private val mobKillListener: MobKillListener,
    private val blockPlaceListener: BlockPlaceListener,
    private val serverName: String,
    private val logger: Logger,
) {
    private var task: BukkitTask? = null

    fun start() {
        task = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, Runnable { report() }, 600L, 600L)
    }

    fun stop() {
        task?.cancel()
        report()
    }

    private fun report() {
        val blocks = blockBreakListener.drainBuffer()
        val mobs = mobKillListener.drainBuffer()
        val places = blockPlaceListener.drainBuffer()

        val allPlayerUuids = blocks.keys + mobs.keys + places.keys
        if (allPlayerUuids.isEmpty()) return

        val entries =
            allPlayerUuids.map { uuid ->
                BatchStatsEntry(
                    playerUuid = uuid.toString(),
                    blocks = blocks[uuid]?.mapValues { it.value } ?: emptyMap(),
                    mobKills = mobs[uuid]?.mapValues { it.value } ?: emptyMap(),
                    blockPlaces = places[uuid]?.mapValues { it.value } ?: emptyMap(),
                )
            }

        val request = BatchStatsRequest(serverName = serverName, entries = entries)

        try {
            val response = runBlocking { managerClient.sendBatchStats(request) }
            if (response != null) {
                for (reward in response.rewards) {
                    if (reward.amount > 0) {
                        notifyPlayer(UUID.fromString(reward.playerUuid), reward.amount, reward.details)
                    }
                }
            } else {
                logger.warning("バッチ統計のManager送信に失敗、バッファを復元します")
                restoreBuffers(blocks, mobs, places)
            }
        } catch (e: Exception) {
            logger.warning("バッチ統計送信エラー: ${e.message}、バッファを復元します")
            restoreBuffers(blocks, mobs, places)
        }
    }

    private fun restoreBuffers(
        blocks: Map<UUID, Map<String, Int>>,
        mobs: Map<UUID, Map<String, Int>>,
        places: Map<UUID, Map<String, Int>>,
    ) {
        blockBreakListener.mergeBack(blocks)
        mobKillListener.mergeBack(mobs)
        blockPlaceListener.mergeBack(places)
    }

    private fun notifyPlayer(
        uuid: UUID,
        amount: Long,
        details: String,
    ) {
        val player = Bukkit.getPlayer(uuid) ?: return
        Bukkit.getScheduler().runTask(
            plugin,
            Runnable {
                player.sendMessage(
                    Component
                        .text("+$amount", NamedTextColor.GREEN)
                        .append(Component.text(" ($details)", NamedTextColor.GRAY)),
                )
            },
        )
    }
}
