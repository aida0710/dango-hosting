package com.dango.manager.docker

import com.dango.common.models.GameMode
import com.dango.common.models.ServerTemplate
import com.dango.manager.auth.ServerTokenService
import com.github.dockerjava.api.DockerClient
import com.github.dockerjava.api.model.AccessMode
import com.github.dockerjava.api.model.Bind
import com.github.dockerjava.api.model.HostConfig
import com.github.dockerjava.api.model.Volume
import com.github.dockerjava.core.DefaultDockerClientConfig
import com.github.dockerjava.core.DockerClientImpl
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient
import org.slf4j.LoggerFactory
import java.net.URI
import java.time.Duration

class DockerService(
    dockerHost: String = "unix:///var/run/docker.sock",
    internalApiKey: String = "",
    private val serverImage: String = "itzg/minecraft-server:latest",
    private val dataDir: String = "./data/servers",
    private val networkName: String = "dango-net",
    private val velocitySecret: String = "",
    private val patchesHostDir: String = "",
    private val paperPluginJar: String = "",
    private val minecraftOps: String = "",
    private val worldEditJar: String = "",
) {
    private val logger = LoggerFactory.getLogger(DockerService::class.java)
    private val serverTokenService = if (internalApiKey.isNotEmpty()) ServerTokenService(internalApiKey) else null
    private val client: DockerClient

    init {
        val config =
            DefaultDockerClientConfig
                .createDefaultConfigBuilder()
                .withDockerHost(dockerHost)
                .build()

        val httpClient =
            ApacheDockerHttpClient
                .Builder()
                .dockerHost(URI(dockerHost))
                .maxConnections(10)
                .connectionTimeout(Duration.ofSeconds(10))
                .build()

        client = DockerClientImpl.getInstance(config, httpClient)
    }

    fun createAndStart(config: ServerConfig): String {
        logger.info("サーバー用コンテナを作成中: ${config.name}")

        val envVars =
            mutableListOf(
                "EULA=TRUE",
                "TYPE=PAPER",
                "VERSION=LATEST",
                "OVERRIDE_SERVER_PROPERTIES=true",
                "MEMORY=${config.memoryMb}M",
                "MAX_PLAYERS=${config.maxPlayers}",
                "MODE=${config.gamemode.name.lowercase()}",
                "MOTD=${config.name}",
                "ONLINE_MODE=FALSE",
                "SERVER_PORT=25565",
            )

        if (config.template == ServerTemplate.FLAT) {
            envVars.add("LEVEL_TYPE=flat")
        }

        if (minecraftOps.isNotEmpty()) {
            envVars.add("OPS=$minecraftOps")
        }

        val binds =
            buildBinds(
                dataDir = dataDir,
                serverName = config.name,
                patchesHostDir = patchesHostDir,
                paperPluginJar = paperPluginJar,
                gameMode = config.gamemode,
                worldEditJar = worldEditJar,
            )

        if (velocitySecret.isNotEmpty()) {
            envVars.add("CFG_VELOCITY_SECRET=$velocitySecret")
        }

        if (paperPluginJar.isNotEmpty()) {
            envVars.add("MANAGER_URL=http://manager:8080/api")
            envVars.add("SERVER_NAME=mc-${config.name}")
            val serverToken =
                serverTokenService?.generateServerToken("mc-${config.name}")
                    ?: error("ServerTokenService is required when paperPluginJar is configured")
            envVars.add("INTERNAL_API_KEY=$serverToken")
        }

        val hostConfig =
            HostConfig
                .newHostConfig()
                .withMemory(config.memoryMb * 1024L * 1024L)
                .withMemorySwap(config.memoryMb * 2L * 1024L * 1024L)
                .withOomKillDisable(true)
                .withCpuQuota(400_000L)
                .withCpuPeriod(100_000L)
                .withPidsLimit(512L)
                .withBinds(*binds.toTypedArray())
                .withNetworkMode(networkName)

        ensureImageExists()

        // 既存の同名コンテナがあれば強制削除
        try {
            client.removeContainerCmd("mc-${config.name}").withForce(true).exec()
            logger.info("既存コンテナ mc-${config.name} を削除しました")
        } catch (_: Exception) {
            // コンテナが存在しない場合は無視
        }

        val entrypoint = buildEntrypoint(velocitySecret)

        val container =
            client
                .createContainerCmd(serverImage)
                .withName("mc-${config.name}")
                .withEnv(envVars)
                .withEntrypoint("sh", "-c", entrypoint)
                .withHostConfig(hostConfig)
                .withLabels(mapOf("dango" to "true", "server-name" to config.name))
                .exec()

        client.startContainerCmd(container.id).exec()
        logger.info("コンテナ ${container.id} を起動しました: ${config.name}")

        return container.id
    }

    fun stop(containerId: String) {
        logger.info("コンテナを停止中: $containerId")
        client.stopContainerCmd(containerId).withTimeout(30).exec()
    }

    fun remove(containerId: String) {
        logger.info("コンテナを削除中: $containerId")
        client.removeContainerCmd(containerId).withForce(true).exec()
    }

    fun isRunning(containerId: String): Boolean =
        try {
            val info = client.inspectContainerCmd(containerId).exec()
            info.state?.running == true
        } catch (_: Exception) {
            false
        }

    fun isHealthy(containerId: String): Boolean =
        try {
            val info = client.inspectContainerCmd(containerId).exec()
            val health = info.state?.health
            health?.status == "healthy"
        } catch (_: Exception) {
            false
        }

    private fun ensureImageExists() {
        try {
            client.inspectImageCmd(serverImage).exec()
        } catch (_: com.github.dockerjava.api.exception.NotFoundException) {
            logger.info("イメージが見つかりません。プル中: $serverImage")
            client.pullImageCmd(serverImage).start().awaitCompletion()
            logger.info("イメージのプル完了: $serverImage")
        }
    }

    companion object {
        fun buildBinds(
            dataDir: String,
            serverName: String,
            patchesHostDir: String,
            paperPluginJar: String,
            gameMode: GameMode = GameMode.SURVIVAL,
            worldEditJar: String = "",
        ): MutableList<Bind> {
            val binds =
                mutableListOf(
                    Bind("$dataDir/$serverName", Volume("/data")),
                )

            if (patchesHostDir.isNotEmpty()) {
                binds.add(Bind(patchesHostDir, Volume("/patches"), AccessMode.ro))
            }

            if (paperPluginJar.isNotEmpty()) {
                binds.add(Bind(paperPluginJar, Volume("/data/plugins/dango-paper.jar"), AccessMode.ro))
            }

            if (gameMode == GameMode.CREATIVE && worldEditJar.isNotEmpty()) {
                binds.add(Bind(worldEditJar, Volume("/data/plugins/worldedit.jar"), AccessMode.ro))
            }

            return binds
        }

        fun buildEntrypoint(velocitySecret: String): String =
            buildString {
                appendLine("mkdir -p /data/plugins/.paper-remapped /data/config &&")
                appendLine("echo 'proxies:' > /data/config/paper-global.yml &&")
                appendLine("echo '  velocity:' >> /data/config/paper-global.yml &&")
                appendLine("echo '    enabled: true' >> /data/config/paper-global.yml &&")
                appendLine("echo '    online-mode: true' >> /data/config/paper-global.yml &&")
                appendLine("echo '    secret: $velocitySecret' >> /data/config/paper-global.yml &&")
                appendLine("chown -R 1000:1000 /data/config /data/plugins/.paper-remapped &&")
                appendLine("exec /start")
            }
    }
}
