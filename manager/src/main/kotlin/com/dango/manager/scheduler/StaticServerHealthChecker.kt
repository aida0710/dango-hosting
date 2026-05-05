package com.dango.manager.scheduler

import com.dango.manager.database.ServerRepository
import com.dango.manager.database.StaticServers
import com.dango.manager.util.MinecraftPingResult
import com.dango.manager.util.pingMinecraftServer
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class ServerHealth(
    val online: Boolean,
    val onlinePlayers: Int,
    val maxPlayers: Int,
)

class StaticServerHealthChecker(
    private val serverRepo: ServerRepository,
    private val checkIntervalSeconds: Long = 30,
    private val pingFn: (host: String, port: Int, timeoutMs: Int) -> MinecraftPingResult? = ::pingMinecraftServer,
) {
    private val logger = LoggerFactory.getLogger(StaticServerHealthChecker::class.java)
    private val cache = ConcurrentHashMap<String, ServerHealth>()
    private val executor =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "static-health-checker").apply { isDaemon = true }
        }

    fun start() {
        logger.info("静的サーバーヘルスチェッカー開始 (間隔${checkIntervalSeconds}秒)")
        executor.scheduleAtFixedRate(::check, 0, checkIntervalSeconds, TimeUnit.SECONDS)
    }

    fun stop() {
        logger.info("静的サーバーヘルスチェッカー停止")
        executor.shutdown()
    }

    fun getHealth(serverName: String): ServerHealth? = cache[serverName]

    fun checkNow() = check()

    private fun check() {
        try {
            val servers = transaction { serverRepo.listStaticServers() }
            for (server in servers) {
                val name = server[StaticServers.name]
                val port = server[StaticServers.port]
                val host = name

                val result = pingFn(host, port, 3000)
                cache[name] =
                    if (result != null) {
                        ServerHealth(
                            online = true,
                            onlinePlayers = result.onlinePlayers,
                            maxPlayers = result.maxPlayers,
                        )
                    } else {
                        ServerHealth(online = false, onlinePlayers = 0, maxPlayers = 0)
                    }
            }
        } catch (e: Exception) {
            logger.error("静的サーバーヘルスチェックに失敗しました", e)
        }
    }
}
