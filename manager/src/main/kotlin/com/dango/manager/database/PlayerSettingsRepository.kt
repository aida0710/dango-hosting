package com.dango.manager.database

import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class PlayerSettingsRepository {
    fun getSettings(playerUuid: String): PlayerSettingsRow {
        val row =
            PlayerSettings
                .selectAll()
                .where { PlayerSettings.playerUuid eq playerUuid }
                .singleOrNull()
        return if (row != null) {
            PlayerSettingsRow(showMenuItem = row[PlayerSettings.showMenuItem])
        } else {
            PlayerSettingsRow() // defaults
        }
    }

    fun updateSettings(
        playerUuid: String,
        showMenuItem: Boolean? = null,
    ) {
        val existing =
            PlayerSettings
                .selectAll()
                .where { PlayerSettings.playerUuid eq playerUuid }
                .singleOrNull()
        if (existing == null) {
            PlayerSettings.insert {
                it[PlayerSettings.playerUuid] = playerUuid
                if (showMenuItem != null) it[PlayerSettings.showMenuItem] = showMenuItem
            }
        } else {
            PlayerSettings.update({ PlayerSettings.playerUuid eq playerUuid }) {
                if (showMenuItem != null) it[PlayerSettings.showMenuItem] = showMenuItem
            }
        }
    }

    data class PlayerSettingsRow(
        val showMenuItem: Boolean = true,
    )
}
