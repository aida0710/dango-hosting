package com.dango.manager.scheduler

import com.dango.common.models.ServerStatus
import com.dango.manager.database.LogRepository
import com.dango.manager.database.ServerRepository
import com.dango.manager.database.Servers
import com.dango.manager.docker.DockerService
import com.dango.manager.util.ServerArchiver
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

class ArchiveScheduler(
    private val serverRepo: ServerRepository,
    private val dockerService: DockerService,
    private val logRepo: LogRepository,
    private val localDataDir: String,
    private val archiveDir: String,
    private val inactiveDays: Long = 60,
    private val checkIntervalHours: Long = 6,
) {
    private val logger = LoggerFactory.getLogger(ArchiveScheduler::class.java)
    private val executor =
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "archive-scheduler").apply { isDaemon = true }
        }

    fun start() {
        logger.info("アーカイブスケジューラ開始 (チェック間隔${checkIntervalHours}時間, 非アクティブ閾値${inactiveDays}日)")
        File(archiveDir).mkdirs()
        executor.scheduleAtFixedRate(::check, checkIntervalHours, checkIntervalHours, TimeUnit.HOURS)
    }

    fun stop() {
        executor.shutdown()
    }

    private fun check() {
        try {
            val servers = transaction { serverRepo.listAll() }
            val now = Clock.System.now()
            val threshold = now - inactiveDays.days

            @Suppress("LoopWithTooManyJumpStatements")
            for (server in servers) {
                val name = server[Servers.name]
                val status = ServerStatus.valueOf(server[Servers.status])

                if (status == ServerStatus.CREATING || status == ServerStatus.FAILED) continue

                val lastActive = server[Servers.lastActive] ?: server[Servers.createdAt]
                if (lastActive > threshold) continue

                try {
                    archiveServer(name, server[Servers.containerId], status)
                } catch (e: Exception) {
                    logger.error("サーバー $name のアーカイブに失敗しました", e)
                }
            }
        } catch (e: Exception) {
            logger.error("アーカイブチェックに失敗しました", e)
        }
    }

    private fun archiveServer(
        name: String,
        containerId: String?,
        status: ServerStatus,
    ) {
        // レース条件対策: lastActiveを再チェック
        val fresh = transaction { serverRepo.findByName(name) } ?: return
        val now = Clock.System.now()
        val threshold = now - inactiveDays.days
        val freshLastActive = fresh[Servers.lastActive] ?: fresh[Servers.createdAt]
        if (freshLastActive > threshold) {
            logger.info("サーバー $name は前回チェック以降にアクティブになったため、アーカイブをスキップします")
            return
        }

        logger.info("サーバー $name をアーカイブ中 (最終アクティブ: $freshLastActive)")

        // コンテナ停止・削除
        if (status == ServerStatus.RUNNING && containerId != null) {
            try {
                dockerService.stop(containerId)
            } catch (e: Exception) {
                logger.warn("$name のコンテナ停止に失敗: ${e.message}")
            }
        }
        if (containerId != null) {
            try {
                dockerService.remove(containerId)
            } catch (e: Exception) {
                logger.warn("$name のコンテナ削除に失敗: ${e.message}")
            }
        }

        // ワールドデータを圧縮
        if (!ServerArchiver.archive(localDataDir, archiveDir, name)) {
            return // 圧縮が失敗したらDBは消さない
        }

        // DBレコード削除
        transaction {
            serverRepo.delete(name)
            logRepo.log(
                "server_archived",
                "サーバー $name を${inactiveDays}日間の非アクティブ後にアーカイブしました",
                serverName = name,
            )
        }
        logger.info("サーバー $name をアーカイブしDBから削除しました")
    }
}
