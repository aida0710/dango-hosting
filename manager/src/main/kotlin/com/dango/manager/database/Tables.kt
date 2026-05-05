package com.dango.manager.database

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.datetime.timestamp

object Players : Table("players") {
    val uuid = varchar("uuid", 36)
    val name = varchar("name", 16)
    val balance = long("balance").default(0)
    val title = varchar("title", 8).nullable().default(null)
    val createdAt = timestamp("created_at")
    val lastLogin = timestamp("last_login")

    override val primaryKey = PrimaryKey(uuid)
}

object Servers : Table("servers") {
    val id = integer("id").autoIncrement()
    val name = varchar("name", 32).uniqueIndex()
    val ownerUuid = varchar("owner_uuid", 36).references(Players.uuid)
    val template = varchar("template", 32)
    val gamemode = varchar("gamemode", 16)
    val port = integer("port").uniqueIndex()
    val containerId = varchar("container_id", 64).nullable()
    val status = varchar("status", 16)
    val maxPlayers = integer("max_players").default(10)
    val createdAt = timestamp("created_at")
    val lastActive = timestamp("last_active").nullable()
    val accessMode = varchar("access_mode", 16).default("PRIVATE")
    val password = varchar("password", 60).nullable()
    val guestGamemode = varchar("guest_gamemode", 16).default("ADVENTURE")
    val worldBorderRadius = integer("world_border_radius").default(8000)
    val allowGuestStart = bool("allow_guest_start").default(true)
    val difficulty = varchar("difficulty", 16).default("NORMAL")

    override val primaryKey = PrimaryKey(id)
}

object StaticServers : Table("static_servers") {
    val id = integer("id").autoIncrement()
    val name = varchar("name", 32).uniqueIndex()
    val port = integer("port")
    val serverType = varchar("server_type", 16)

    override val primaryKey = PrimaryKey(id)
}

object Logs : Table("logs") {
    val id = long("id").autoIncrement()
    val timestamp = timestamp("timestamp")
    val logType = varchar("log_type", 32)
    val playerUuid = varchar("player_uuid", 36).nullable()
    val serverName = varchar("server_name", 32).nullable()
    val message = text("message")
    val metadata = text("metadata").nullable()

    override val primaryKey = PrimaryKey(id)

    init {
        index(false, timestamp)
        index(false, logType)
        index(false, playerUuid)
    }
}

object EconomyTransactions : Table("economy_transactions") {
    val id = long("id").autoIncrement()
    val timestamp = timestamp("timestamp")
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val amount = long("amount")
    val balanceAfter = long("balance_after")
    val reason = varchar("reason", 512)
    val serverName = varchar("server_name", 32).nullable()
    val metadata = text("metadata").nullable()

    override val primaryKey = PrimaryKey(id)
}

object PlayerRanks : Table("player_ranks") {
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val rank = varchar("rank", 16).default("FREE")
    val maxServers = integer("max_servers").default(1)

    override val primaryKey = PrimaryKey(playerUuid)
}

object ServerMembers : Table("server_members") {
    val id = integer("id").autoIncrement()
    val serverName = varchar("server_name", 32).references(Servers.name)
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val role = varchar("role", 16)
    val gamemodeOverride = varchar("gamemode_override", 16).nullable()

    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(serverName, playerUuid)
    }
}

object ServerInvitations : Table("server_invitations") {
    val id = integer("id").autoIncrement()
    val serverName = varchar("server_name", 32).references(Servers.name)
    val inviterUuid = varchar("inviter_uuid", 36).references(Players.uuid)
    val inviteeUuid = varchar("invitee_uuid", 36).references(Players.uuid)
    val role = varchar("role", 16)
    val status = varchar("status", 16).default(com.dango.common.models.InvitationStatus.PENDING.name)
    val createdAt = timestamp("created_at")

    override val primaryKey = PrimaryKey(id)
}

object BlockStats : Table("block_stats") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val serverName = varchar("server_name", 32)
    val blockId = varchar("block_id", 64)
    val count = long("count").default(0)
    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(playerUuid, serverName, blockId)
    }
}

object MobKillStats : Table("mob_kill_stats") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val serverName = varchar("server_name", 32)
    val mobType = varchar("mob_type", 64)
    val count = long("count").default(0)
    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(playerUuid, serverName, mobType)
    }
}

object PlaytimeStats : Table("playtime_stats") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val serverName = varchar("server_name", 32)
    val totalSeconds = long("total_seconds").default(0)
    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(playerUuid, serverName)
    }
}

object BlockPlaceStats : Table("block_place_stats") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val serverName = varchar("server_name", 32)
    val blockId = varchar("block_id", 64)
    val count = long("count").default(0)
    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(playerUuid, serverName, blockId)
    }
}

object NetworkBans : Table("network_bans") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val bannedBy = varchar("banned_by", 36)
    val reason = text("reason")
    val expiresAt = timestamp("expires_at").nullable().default(null)
    val createdAt = timestamp("created_at")
    val active = bool("active").default(true)

    override val primaryKey = PrimaryKey(id)

    init {
        // BANチェッククエリ (playerUuid, active) に最適化された複合インデックス
        index(false, playerUuid, active)
    }
}

object PlayerMilestones : Table("player_milestones") {
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val milestone = varchar("milestone", 32)
    val achievedAt = timestamp("achieved_at")

    override val primaryKey = PrimaryKey(playerUuid, milestone)
}

object ServerBans : Table("server_bans") {
    val id = long("id").autoIncrement()
    val serverName = varchar("server_name", 32).references(Servers.name)
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val bannedBy = varchar("banned_by", 36)
    val reason = text("reason")
    val createdAt = timestamp("created_at")
    val active = bool("active").default(true)

    override val primaryKey = PrimaryKey(id)

    init {
        // BANチェッククエリ (serverName, playerUuid, active) に最適化された複合インデックス
        index(false, serverName, playerUuid, active)
    }
}

object ServerLikes : Table("server_likes") {
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val serverName = varchar("server_name", 32).references(Servers.name)
    val createdAt = timestamp("created_at")

    override val primaryKey = PrimaryKey(playerUuid, serverName)
}

object PlayerSettings : Table("player_settings") {
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val showMenuItem = bool("show_menu_item").default(true)
    override val primaryKey = PrimaryKey(playerUuid)
}

object CodeRedemptions : Table("code_redemptions") {
    val id = long("id").autoIncrement()
    val playerUuid = varchar("player_uuid", 36).references(Players.uuid)
    val code = varchar("code", 64)
    val redeemedAt = timestamp("redeemed_at")

    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(playerUuid, code)
    }
}
