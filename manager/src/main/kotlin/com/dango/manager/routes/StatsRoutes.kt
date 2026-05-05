package com.dango.manager.routes

import com.dango.common.api.*
import com.dango.common.models.LevelType
import com.dango.manager.auth.rejectDynamicServer
import com.dango.manager.auth.requireServerAccess
import com.dango.manager.database.*
import com.dango.manager.levels.LevelCalculator
import com.dango.manager.levels.LevelConfig
import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@Suppress("LongMethod", "CyclomaticComplexMethod")
fun Route.statsRoutes(
    statsRepo: StatsRepository,
    playerRepo: PlayerRepository,
    logRepo: LogRepository,
    serverRepo: ServerRepository = ServerRepository(),
    milestoneRepo: MilestoneRepository = MilestoneRepository(),
) {
    route("/stats") {
        post("/batch") {
            val request = call.receive<BatchStatsRequest>()
            if (!call.requireServerAccess(request.serverName)) return@post

            if (request.entries.size > 100) {
                return@post call.respondText("entries must not exceed 100", status = HttpStatusCode.BadRequest)
            }
            for (entry in request.entries) {
                val hasNegative =
                    entry.blocks.any { it.value < 0 } ||
                        entry.mobKills.any { it.value < 0 } ||
                        entry.blockPlaces.any { it.value < 0 }
                if (hasNegative) {
                    return@post call.respondText(
                        "Negative stat values are not allowed",
                        status = HttpStatusCode.BadRequest,
                    )
                }
            }

            val rewards =
                transaction {
                    // サーバーのアクティブ状態を更新（AutoStop対策）
                    serverRepo.updateLastActive(request.serverName)

                    val result = mutableListOf<RewardEntry>()

                    for (entry in request.entries) {
                        if (playerRepo.findByUuid(entry.playerUuid) == null) continue

                        // レベルアップチェック用: 処理前のレベルを記録
                        val levelsBefore =
                            mapOf(
                                LevelType.MINER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.MINER,
                                        statsRepo.getTotalBlocks(entry.playerUuid),
                                    ),
                                LevelType.BUILDER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.BUILDER,
                                        statsRepo.getTotalBlockPlaces(entry.playerUuid),
                                    ),
                                LevelType.SLAYER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.SLAYER,
                                        statsRepo.getTotalMobKills(entry.playerUuid),
                                    ),
                            )

                        if (entry.blocks.isNotEmpty()) {
                            statsRepo.addBlockStats(entry.playerUuid, request.serverName, entry.blocks)
                        }
                        if (entry.mobKills.isNotEmpty()) {
                            statsRepo.addMobKillStats(entry.playerUuid, request.serverName, entry.mobKills)
                        }
                        if (entry.blockPlaces.isNotEmpty()) {
                            statsRepo.addBlockPlaceStats(entry.playerUuid, request.serverName, entry.blockPlaces)
                        }

                        // レベルアップチェック
                        var levelUpBonus = 0L
                        val levelUpMessages = mutableListOf<String>()
                        val levelsAfter =
                            mapOf(
                                LevelType.MINER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.MINER,
                                        statsRepo.getTotalBlocks(entry.playerUuid),
                                    ),
                                LevelType.BUILDER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.BUILDER,
                                        statsRepo.getTotalBlockPlaces(entry.playerUuid),
                                    ),
                                LevelType.SLAYER to
                                    LevelCalculator.calculateLevel(
                                        LevelType.SLAYER,
                                        statsRepo.getTotalMobKills(entry.playerUuid),
                                    ),
                            )
                        for ((type, newLevel) in levelsAfter) {
                            val oldLevel = levelsBefore[type] ?: 1
                            if (newLevel > oldLevel) {
                                for (lv in (oldLevel + 1)..newLevel) {
                                    val bonus = LevelConfig.levelUpReward(lv)
                                    levelUpBonus += bonus
                                    levelUpMessages.add("${type.displayName}Lv$lv (+$bonus)")
                                }
                            }
                        }

                        // マイルストーン: ブロック採掘チェック
                        val blockMilestoneMapping =
                            mapOf(
                                "minecraft:diamond_ore" to MilestoneType.MINE_DIAMOND,
                                "minecraft:deepslate_diamond_ore" to MilestoneType.MINE_DIAMOND,
                                "minecraft:ancient_debris" to MilestoneType.MINE_ANCIENT_DEBRIS,
                            )
                        for ((blockType, milestoneType) in blockMilestoneMapping) {
                            if (entry.blocks.containsKey(blockType)) {
                                if (milestoneRepo.achieve(entry.playerUuid, milestoneType)) {
                                    playerRepo.updateBalance(
                                        entry.playerUuid,
                                        milestoneType.reward,
                                        "マイルストーン達成: ${milestoneType.displayName}",
                                    )
                                    levelUpMessages.add(
                                        "マイルストーン: ${milestoneType.displayName} (+${milestoneType.reward})",
                                    )
                                }
                            }
                        }

                        // マイルストーン: ボス討伐チェック
                        val bossMilestoneMapping =
                            mapOf(
                                "minecraft:wither" to MilestoneType.KILL_WITHER,
                                "minecraft:ender_dragon" to MilestoneType.KILL_ENDER_DRAGON,
                                "minecraft:elder_guardian" to MilestoneType.KILL_ELDER_GUARDIAN,
                                "minecraft:warden" to MilestoneType.KILL_WARDEN,
                            )
                        for ((mobType, milestoneType) in bossMilestoneMapping) {
                            if (entry.mobKills.containsKey(mobType)) {
                                if (milestoneRepo.achieve(entry.playerUuid, milestoneType)) {
                                    playerRepo.updateBalance(
                                        entry.playerUuid,
                                        milestoneType.reward,
                                        "マイルストーン達成: ${milestoneType.displayName}",
                                    )
                                    levelUpMessages.add(
                                        "マイルストーン: ${milestoneType.displayName} (+${milestoneType.reward})",
                                    )
                                }
                            }
                        }

                        // マイルストーン: 累計ブロック採掘チェック
                        val totalBlocks = statsRepo.getTotalBlocks(entry.playerUuid)
                        val blockThresholds =
                            listOf(
                                1_000L to MilestoneType.TOTAL_BLOCKS_1000,
                                10_000L to MilestoneType.TOTAL_BLOCKS_10000,
                                50_000L to MilestoneType.TOTAL_BLOCKS_50000,
                                200_000L to MilestoneType.TOTAL_BLOCKS_200000,
                                1_000_000L to MilestoneType.TOTAL_BLOCKS_1000000,
                            )
                        for ((threshold, mt) in blockThresholds) {
                            if (totalBlocks >= threshold) {
                                if (milestoneRepo.achieve(entry.playerUuid, mt)) {
                                    playerRepo.updateBalance(
                                        entry.playerUuid,
                                        mt.reward,
                                        "マイルストーン達成: ${mt.displayName}",
                                    )
                                    levelUpMessages.add("マイルストーン: ${mt.displayName} (+${mt.reward})")
                                }
                            }
                        }

                        // マイルストーン: 累計Mob討伐チェック
                        val totalKills = statsRepo.getTotalMobKills(entry.playerUuid)
                        val killThresholds =
                            listOf(
                                100L to MilestoneType.TOTAL_KILLS_100,
                                1_000L to MilestoneType.TOTAL_KILLS_1000,
                                5_000L to MilestoneType.TOTAL_KILLS_5000,
                                20_000L to MilestoneType.TOTAL_KILLS_20000,
                                100_000L to MilestoneType.TOTAL_KILLS_100000,
                            )
                        for ((threshold, mt) in killThresholds) {
                            if (totalKills >= threshold) {
                                if (milestoneRepo.achieve(entry.playerUuid, mt)) {
                                    playerRepo.updateBalance(
                                        entry.playerUuid,
                                        mt.reward,
                                        "マイルストーン達成: ${mt.displayName}",
                                    )
                                    levelUpMessages.add("マイルストーン: ${mt.displayName} (+${mt.reward})")
                                }
                            }
                        }

                        // マイルストーン: レベル到達チェック
                        val milestoneLevelMapping =
                            mapOf(
                                LevelType.MINER to
                                    listOf(
                                        10 to MilestoneType.LEVEL_MINING_10,
                                        50 to MilestoneType.LEVEL_MINING_50,
                                        100 to MilestoneType.LEVEL_MINING_100,
                                        150 to MilestoneType.LEVEL_MINING_150,
                                    ),
                                LevelType.BUILDER to
                                    listOf(
                                        10 to MilestoneType.LEVEL_BUILDER_10,
                                        50 to MilestoneType.LEVEL_BUILDER_50,
                                        100 to MilestoneType.LEVEL_BUILDER_100,
                                        150 to MilestoneType.LEVEL_BUILDER_150,
                                    ),
                                LevelType.SLAYER to
                                    listOf(
                                        10 to MilestoneType.LEVEL_SLAYER_10,
                                        50 to MilestoneType.LEVEL_SLAYER_50,
                                        100 to MilestoneType.LEVEL_SLAYER_100,
                                        150 to MilestoneType.LEVEL_SLAYER_150,
                                    ),
                            )
                        for ((type, newLevel) in levelsAfter) {
                            val thresholds = milestoneLevelMapping[type] ?: continue
                            for ((threshold, mt) in thresholds) {
                                if (newLevel >= threshold) {
                                    if (milestoneRepo.achieve(entry.playerUuid, mt)) {
                                        playerRepo.updateBalance(
                                            entry.playerUuid,
                                            mt.reward,
                                            "マイルストーン達成: ${mt.displayName}",
                                        )
                                        levelUpMessages.add(
                                            "マイルストーン: ${mt.displayName} (+${mt.reward})",
                                        )
                                    }
                                }
                            }
                        }

                        val fullDetails =
                            if (levelUpMessages.isNotEmpty()) {
                                "レベルアップ！${levelUpMessages.joinToString(", ")}"
                            } else {
                                ""
                            }

                        if (levelUpBonus > 0) {
                            playerRepo.updateBalance(
                                uuid = entry.playerUuid,
                                amount = levelUpBonus,
                                reason = fullDetails,
                                serverName = request.serverName,
                            )
                            logRepo.log(
                                logType = "reward",
                                message = "Player ${entry.playerUuid} earned $levelUpBonus: $fullDetails",
                                playerUuid = entry.playerUuid,
                                serverName = request.serverName,
                            )
                        }
                        result.add(RewardEntry(entry.playerUuid, levelUpBonus, fullDetails))
                    }

                    result
                }

            call.respond(BatchStatsResponse(rewards))
        }

        post("/playtime") {
            val request = call.receive<PlaytimeUpdateRequest>()
            if (!call.requireServerAccess(request.serverName)) return@post
            if (request.seconds !in 1..86400) {
                return@post call.respondText("seconds must be between 1 and 86400", status = HttpStatusCode.BadRequest)
            }
            transaction {
                statsRepo.addPlaytime(request.playerUuid, request.serverName, request.seconds)
                // マイルストーン: プレイ時間累計チェック
                val totalPlaytime = statsRepo.getTotalPlaytime(request.playerUuid)
                val playtimeThresholds =
                    listOf(
                        3_600L to MilestoneType.PLAYTIME_1H,
                        36_000L to MilestoneType.PLAYTIME_10H,
                        180_000L to MilestoneType.PLAYTIME_50H,
                        720_000L to MilestoneType.PLAYTIME_200H,
                    )
                for ((threshold, mt) in playtimeThresholds) {
                    if (totalPlaytime >= threshold) {
                        milestoneRepo.achieveWithReward(request.playerUuid, mt, playerRepo)
                    }
                }

                // マイルストーン: 市民レベル到達チェック
                val citizenLevel = LevelCalculator.calculateLevel(LevelType.CITIZEN, totalPlaytime)
                val citizenThresholds =
                    listOf(
                        10 to MilestoneType.LEVEL_CITIZEN_10,
                        50 to MilestoneType.LEVEL_CITIZEN_50,
                        100 to MilestoneType.LEVEL_CITIZEN_100,
                        150 to MilestoneType.LEVEL_CITIZEN_150,
                    )
                for ((threshold, mt) in citizenThresholds) {
                    if (citizenLevel >= threshold) {
                        if (milestoneRepo.achieve(request.playerUuid, mt)) {
                            playerRepo.updateBalance(
                                request.playerUuid,
                                mt.reward,
                                "マイルストーン達成: ${mt.displayName}",
                            )
                        }
                    }
                }
            }
            call.respondText("OK", status = HttpStatusCode.OK)
        }

        get("/player/{uuid}") {
            if (call.rejectDynamicServer()) return@get
            val uuid =
                call.parameters["uuid"] ?: return@get call.respondText(
                    "Missing player UUID",
                    status = HttpStatusCode.BadRequest,
                )
            val statsResponse =
                transaction {
                    PlayerStatsResponse(
                        playerUuid = uuid,
                        blocks = statsRepo.getBlockStats(uuid),
                        mobKills = statsRepo.getMobKillStats(uuid),
                        blockPlaces = statsRepo.getBlockPlaceStats(uuid),
                        playtimeSeconds = statsRepo.getTotalPlaytime(uuid),
                        playtimeByServer = statsRepo.getPlaytimeByServer(uuid),
                    )
                }
            call.respond(statsResponse)
        }
    }
}
