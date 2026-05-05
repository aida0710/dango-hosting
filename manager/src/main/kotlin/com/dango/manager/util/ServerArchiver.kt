package com.dango.manager.util

import org.slf4j.LoggerFactory
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ServerArchiver {
    private val logger = LoggerFactory.getLogger(ServerArchiver::class.java)
    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    fun archive(
        localDataDir: String,
        archiveDir: String,
        serverName: String,
    ): Boolean {
        val serverDir = File(localDataDir, serverName)
        val timestamp = LocalDateTime.now().format(timestampFormatter)
        val archiveFile = File(archiveDir, "${serverName}_$timestamp.tar.gz")

        File(archiveDir).mkdirs()

        if (!serverDir.exists() || !serverDir.isDirectory) {
            logger.info("$serverName のサーバーデータディレクトリが見つかりません。アーカイブをスキップします")
            return true
        }

        val process =
            ProcessBuilder("tar", "-czf", archiveFile.absolutePath, "-C", localDataDir, serverName)
                .redirectErrorStream(true)
                .start()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val output = process.inputStream.bufferedReader().readText()
            logger.error("$serverName のtar圧縮に失敗 (終了コード$exitCode): $output")
            return false
        }
        logger.info("$serverName をアーカイブしました: ${archiveFile.absolutePath}")

        if (serverDir.deleteRecursively()) {
            logger.info("$serverName のサーバーデータディレクトリを削除しました")
        } else {
            logger.warn("$serverName のサーバーデータディレクトリの削除に失敗しました")
        }

        return true
    }
}
