package com.dango.manager.scheduler

import com.dango.manager.database.ServerRepository
import com.dango.manager.database.Servers
import com.dango.manager.util.MinecraftPingResult
import com.dango.manager.util.pingMinecraftServer
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class DynamicServerHealthChecker(
    private val serverRepo: ServerRepository,
    private val checkIntervalSeconds: Long = 30,
    private val pingFn: (host: String, port: Int, timeoutMs: Int) -> MinecraftPingResult? = ::pingMinecraftServer,
) {
    private val logger = LoggerFactory.getLogger(DynamicServerHealthChecker::class.java)
    private val cache = ConcurrentHashMap<String, ServerHealth>()
    private val executor =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "dynamic-health-checker").apply { isDaemon = true }
        }

    fun start() {
        logger.info("動的サーバーヘルスチェッカー開始 (間隔${checkIntervalSeconds}秒)")
        executor.scheduleAtFixedRate(::check, 0, checkIntervalSeconds, TimeUnit.SECONDS)
    }

    fun stop() {
        logger.info("動的サーバーヘルスチェッカー停止")
        executor.shutdown()
    }

    fun getHealth(serverName: String): ServerHealth? = cache[serverName]

    fun checkNow() = check()

    private fun check() {
        try {
            val servers = transaction { serverRepo.findRunning() }
            val runningNames = mutableSetOf<String>()
            for (server in servers) {
                val name = server[Servers.name]
                runningNames.add(name)
                val host = "mc-$name"

                val result = pingFn(host, 25565, 3000)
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
            // RUNNINGでなくなったサーバーのキャッシュを削除
            cache.keys.removeAll { it !in runningNames }
        } catch (e: Exception) {
            logger.error("動的サーバーヘルスチェックに失敗しました", e)
        }
    }
}
