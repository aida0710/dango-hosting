package com.dango.manager.scheduler

import com.dango.common.models.ServerStatus
import com.dango.manager.database.LogRepository
import com.dango.manager.database.ServerRepository
import com.dango.manager.database.Servers
import com.dango.manager.docker.DockerService
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

class AutoStopScheduler(
    private val serverRepo: ServerRepository,
    private val dockerService: DockerService,
    private val logRepo: LogRepository,
    private val idleTimeoutMinutes: Long = 120,
    private val checkIntervalSeconds: Long = 30,
) {
    private val logger = LoggerFactory.getLogger(AutoStopScheduler::class.java)
    private val executor =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "auto-stop-scheduler").apply { isDaemon = true }
        }

    fun start() {
        logger.info("自動停止スケジューラ開始 (チェック間隔${checkIntervalSeconds}秒, タイムアウト${idleTimeoutMinutes}分)")
        executor.scheduleAtFixedRate(::check, checkIntervalSeconds, checkIntervalSeconds, TimeUnit.SECONDS)
    }

    fun stop() {
        executor.shutdown()
    }

    internal fun check() {
        try {
            val runningServers = transaction { serverRepo.findRunning() }
            val now = Clock.System.now()

            @Suppress("LoopWithTooManyJumpStatements")
            for (server in runningServers) {
                val containerId = server[Servers.containerId] ?: continue
                val name = server[Servers.name]

                if (!dockerService.isRunning(containerId)) {
                    logger.warn("サーバー $name のコンテナが停止しています。ステータスを更新します")
                    transaction {
                        serverRepo.updateStatus(name, ServerStatus.STOPPED)
                        logRepo.log(
                            "server_crash",
                            "サーバー $name のコンテナが予期せず停止しました",
                            serverName = name,
                        )
                    }
                    continue
                }

                val lastActive = server[Servers.lastActive] ?: server[Servers.createdAt]
                val idleDuration = now - lastActive
                val idleMinutes = idleDuration.inWholeMinutes
                if (idleMinutes >= idleTimeoutMinutes) {
                    logger.info("サーバー $name が${idleMinutes}分アイドル状態のため停止します")
                    try {
                        dockerService.stop(containerId)
                        transaction {
                            serverRepo.updateStatus(name, ServerStatus.STOPPED)
                            logRepo.log(
                                "server_auto_stop",
                                "サーバー $name を${idleMinutes}分のアイドル後に自動停止しました",
                                serverName = name,
                            )
                        }
                    } catch (e: Exception) {
                        logger.error("サーバー $name の自動停止に失敗しました", e)
                    }
                }
            }
        } catch (e: Exception) {
            logger.error("自動停止チェックに失敗しました", e)
        }
    }
}
