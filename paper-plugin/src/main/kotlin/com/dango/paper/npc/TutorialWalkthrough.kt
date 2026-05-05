package com.dango.paper.npc

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.title.Title
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask
import java.time.Duration
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class TutorialWalkthrough(
    private val plugin: JavaPlugin,
) : Listener {
    enum class WalkthroughStep { WELCOME, TALK_TO_NPC, OPEN_MENU, COMPLETE }

    private val playerSteps = ConcurrentHashMap<UUID, WalkthroughStep>()
    private var actionBarTask: BukkitTask? = null
    private var particleTask: BukkitTask? = null

    init {
        startActionBarTask()
        startParticleTask()
    }

    fun startWalkthrough(player: Player) {
        playerSteps[player.uniqueId] = WalkthroughStep.WELCOME

        // WELCOME: Title演出
        player.showTitle(
            Title.title(
                Component.text("ようこそ！", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("Dango Hostingへ", NamedTextColor.YELLOW),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500)),
            ),
        )
        player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f)

        // 4秒後にTALK_TO_NPCへ自動進行
        plugin.server.scheduler.runTaskLater(
            plugin,
            Runnable {
                if (playerSteps[player.uniqueId] == WalkthroughStep.WELCOME) {
                    advanceTo(player, WalkthroughStep.TALK_TO_NPC)
                }
            },
            80L,
        ) // 4秒
    }

    fun onNpcInteract(player: Player) {
        if (playerSteps[player.uniqueId] == WalkthroughStep.TALK_TO_NPC) {
            advanceTo(player, WalkthroughStep.OPEN_MENU)
        }
    }

    fun onMenuOpen(player: Player) {
        if (playerSteps[player.uniqueId] == WalkthroughStep.OPEN_MENU) {
            advanceTo(player, WalkthroughStep.COMPLETE)
        }
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        playerSteps.remove(event.player.uniqueId)
    }

    private fun advanceTo(
        player: Player,
        step: WalkthroughStep,
    ) {
        if (!player.isOnline) {
            playerSteps.remove(player.uniqueId)
            return
        }

        if (step == WalkthroughStep.COMPLETE) {
            completeWalkthrough(player)
            return
        }

        playerSteps[player.uniqueId] = step
        player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f)
    }

    private fun completeWalkthrough(player: Player) {
        playerSteps.remove(player.uniqueId)

        // Title演出
        player.showTitle(
            Title.title(
                Component.text("チュートリアル完了！", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("楽しいサーバーライフを！", NamedTextColor.GREEN),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500)),
            ),
        )
        player.playSound(player.location, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f)

        // 完了メッセージ
        plugin.server.scheduler.runTaskLater(
            plugin,
            Runnable {
                player.sendMessage(Component.empty())
                player.sendMessage(Component.text("═══════════════════════════════", NamedTextColor.GOLD))
                player.sendMessage(
                    Component.text("  チュートリアル完了！", NamedTextColor.GREEN, TextDecoration.BOLD),
                )
                player.sendMessage(Component.text("═══════════════════════════════", NamedTextColor.GOLD))
                player.sendMessage(Component.empty())
                player.sendMessage(
                    Component.text(
                        "  案内人に話しかけるか /tutorial でいつでも確認できます",
                        NamedTextColor.GRAY,
                    ),
                )
                player.sendMessage(Component.empty())
            },
            20L,
        )
    }

    private fun startActionBarTask() {
        actionBarTask =
            plugin.server.scheduler.runTaskTimer(
                plugin,
                Runnable {
                    for ((uuid, step) in playerSteps) {
                        val player = plugin.server.getPlayer(uuid) ?: continue
                        val message =
                            when (step) {
                                WalkthroughStep.WELCOME -> null
                                WalkthroughStep.TALK_TO_NPC ->
                                    Component.text("案内人に右クリックで話しかけてみよう！", NamedTextColor.GREEN)

                                WalkthroughStep.OPEN_MENU ->
                                    Component.text("ホットバーのネザースターでメニューを開こう！", NamedTextColor.GREEN)

                                WalkthroughStep.COMPLETE -> null
                            }
                        if (message != null) {
                            player.sendActionBar(message)
                        }
                    }
                },
                40L,
                40L,
            )
    }

    private fun startParticleTask() {
        particleTask =
            plugin.server.scheduler.runTaskTimer(
                plugin,
                Runnable {
                    @Suppress("LoopWithTooManyJumpStatements")
                    for ((uuid, step) in playerSteps) {
                        if (step != WalkthroughStep.TALK_TO_NPC) continue
                        val player = plugin.server.getPlayer(uuid) ?: continue

                        // NPC方向へパーティクルを生成してガイド
                        val world = player.world
                        val npcEntities =
                            world.entities.filter { entity ->
                                entity is org.bukkit.entity.Villager &&
                                    entity.persistentDataContainer.has(
                                        TutorialNpcManager.NPC_KEY,
                                        org.bukkit.persistence.PersistentDataType.BYTE,
                                    )
                            }
                        val npc =
                            npcEntities.minByOrNull {
                                it.location.distanceSquared(player.location)
                            } ?: continue

                        val playerLoc = player.location.clone().add(0.0, 1.0, 0.0)
                        val npcLoc = npc.location.clone().add(0.0, 1.0, 0.0)
                        val direction = npcLoc.toVector().subtract(playerLoc.toVector()).normalize()

                        // プレイヤーからNPC方向に3つのパーティクルを配置
                        for (i in 1..3) {
                            val pos = playerLoc.clone().add(direction.clone().multiply(i.toDouble() * 1.0))
                            player.spawnParticle(Particle.END_ROD, pos, 1, 0.0, 0.0, 0.0, 0.0)
                        }
                    }
                },
                20L,
                20L,
            )
    }

    fun shutdown() {
        actionBarTask?.cancel()
        actionBarTask = null
        particleTask?.cancel()
        particleTask = null
        playerSteps.clear()
    }
}
