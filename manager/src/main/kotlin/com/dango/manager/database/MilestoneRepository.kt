package com.dango.manager.database

import com.dango.common.api.MilestoneEntry
import com.dango.common.api.MilestoneType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.time.Clock

class MilestoneRepository {
    fun achieve(
        playerUuid: String,
        milestone: MilestoneType,
    ): Boolean {
        if (isAchieved(playerUuid, milestone)) return false
        PlayerMilestones.insert {
            it[PlayerMilestones.playerUuid] = playerUuid
            it[PlayerMilestones.milestone] = milestone.name
            it[PlayerMilestones.achievedAt] = Clock.System.now()
        }
        return true
    }

    fun isAchieved(
        playerUuid: String,
        milestone: MilestoneType,
    ): Boolean =
        PlayerMilestones
            .selectAll()
            .where {
                (PlayerMilestones.playerUuid eq playerUuid) and
                    (PlayerMilestones.milestone eq milestone.name)
            }.count() > 0

    fun achieveWithReward(
        playerUuid: String,
        milestone: MilestoneType,
        playerRepo: PlayerRepository,
    ): Boolean {
        if (!achieve(playerUuid, milestone)) return false
        playerRepo.updateBalance(
            uuid = playerUuid,
            amount = milestone.reward,
            reason = "マイルストーン達成: ${milestone.displayName}",
        )
        return true
    }

    fun getPlayerMilestones(playerUuid: String): List<MilestoneEntry> {
        val achieved =
            PlayerMilestones
                .selectAll()
                .where { PlayerMilestones.playerUuid eq playerUuid }
                .mapNotNull { row ->
                    val type =
                        try {
                            MilestoneType.valueOf(row[PlayerMilestones.milestone])
                        } catch (_: IllegalArgumentException) {
                            null
                        }
                    type?.let { it to row[PlayerMilestones.achievedAt] }
                }.toMap()

        return MilestoneType.entries.map { type ->
            val achievedAt = achieved[type]
            MilestoneEntry(
                milestone = type,
                displayName = type.displayName,
                achieved = achievedAt != null,
                achievedAt = achievedAt?.toString(),
            )
        }
    }
}
