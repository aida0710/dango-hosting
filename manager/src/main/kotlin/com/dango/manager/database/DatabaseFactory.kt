package com.dango.manager.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

object DatabaseFactory {
    fun init(
        jdbcUrl: String = "jdbc:postgresql://localhost:5432/dango",
        user: String = "dango",
        password: String = "dango",
    ) {
        val config =
            HikariConfig().apply {
                this.jdbcUrl = jdbcUrl
                driverClassName = "org.postgresql.Driver"
                username = user
                this.password = password
                maximumPoolSize = 10
            }
        val dataSource = HikariDataSource(config)
        Database.connect(dataSource)

        transaction {
            SchemaUtils.createMissingTablesAndColumns(
                Players,
                Servers,
                StaticServers,
                Logs,
                EconomyTransactions,
                PlayerRanks,
                ServerMembers,
                ServerInvitations,
                BlockStats,
                MobKillStats,
                PlaytimeStats,
                BlockPlaceStats,
                PlayerMilestones,
                NetworkBans,
                ServerBans,
                ServerLikes,
                CodeRedemptions,
                PlayerSettings,
            )

            // 静的サーバーが空の場合はシードデータを挿入
            if (StaticServers.selectAll().empty()) {
                StaticServers.insert {
                    it[name] = "lobby"
                    it[port] = 25565
                    it[serverType] = "lobby"
                }
                StaticServers.insert {
                    it[name] = "master"
                    it[port] = 25565
                    it[serverType] = "master"
                }
            }
        }
    }
}
