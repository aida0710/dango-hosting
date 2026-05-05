package com.dango.velocity

import com.dango.velocity.commands.*
import com.dango.velocity.listeners.ChatListener
import com.dango.velocity.listeners.PlayerListener
import com.dango.velocity.listeners.TabListManager
import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.proxy.ProxyServer
import org.slf4j.Logger

@Plugin(
    id = "dango",
    name = "Dango Hosting",
    version = "1.0.0",
    description = "Multi-server management plugin for Velocity",
    authors = ["aida0710"],
)
class DangoPlugin
    @Inject
    constructor(
        private val server: ProxyServer,
        private val logger: Logger,
    ) {
        lateinit var managerClient: ManagerClient
            private set

        val ops: Set<String> by lazy {
            System
                .getenv("MINECRAFT_OPS")
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()
        }

        private lateinit var playerListener: PlayerListener
        lateinit var chatListener: ChatListener
            private set

        @Subscribe
        fun onProxyInitialize(event: ProxyInitializeEvent) {
            val managerUrl = System.getenv("MANAGER_URL") ?: "http://localhost:8080/api"
            val internalApiKey = System.getenv("INTERNAL_API_KEY") ?: "dev-api-key-change-me"
            managerClient = ManagerClient(managerUrl, internalApiKey, logger)

            logger.info("Dango Hostingプラグインを初期化中...")
            logger.info("Manager URL: $managerUrl")

            // イベントリスナーを登録
            val tabListManager = TabListManager(server)
            chatListener = ChatListener(this, server, logger)
            playerListener = PlayerListener(this, server, logger, tabListManager, chatListener)
            server.eventManager.register(this, playerListener)
            server.eventManager.register(this, chatListener)
            playerListener.startPeriodicFlush()

            // コマンドを登録
            val commandManager = server.commandManager

            val mcsMeta =
                commandManager
                    .metaBuilder("dango")
                    .plugin(this)
                    .build()
            commandManager.register(mcsMeta, ServerCommand(this, server, logger))

            val lobbyMeta =
                commandManager
                    .metaBuilder("lobby")
                    .aliases("hub")
                    .plugin(this)
                    .build()
            commandManager.register(lobbyMeta, LobbyCommand(server, logger))

            val moneyMeta =
                commandManager
                    .metaBuilder("money")
                    .plugin(this)
                    .build()
            commandManager.register(moneyMeta, MoneyCommand(this, server, logger))

            val rankMeta =
                commandManager
                    .metaBuilder("rank")
                    .plugin(this)
                    .build()
            commandManager.register(rankMeta, RankCommand(this, server, logger))

            val rankUpMeta =
                commandManager
                    .metaBuilder("rankup")
                    .plugin(this)
                    .build()
            commandManager.register(rankUpMeta, RankUpCommand(this, server, logger))

            val titleMeta =
                commandManager
                    .metaBuilder("dangotitle")
                    .plugin(this)
                    .build()
            commandManager.register(titleMeta, TitleCommand(this, server, logger))

            val milestoneMeta =
                commandManager
                    .metaBuilder("milestone")
                    .plugin(this)
                    .build()
            commandManager.register(milestoneMeta, MilestoneCommand(this, server, logger))

            val banMeta =
                commandManager
                    .metaBuilder("dangoban")
                    .plugin(this)
                    .build()
            commandManager.register(banMeta, BanCommand(this, server, logger))

            logger.info("Dango Hostingプラグインの初期化が完了しました")
        }

        @Subscribe
        fun onProxyShutdown(event: ProxyShutdownEvent) {
            logger.info("Dango Hostingプラグインをシャットダウン中...")
            if (::playerListener.isInitialized) {
                playerListener.stopPeriodicFlush()
            }
            if (::managerClient.isInitialized) {
                managerClient.close()
            }
            logger.info("Dango Hostingプラグインのシャットダウンが完了しました")
        }
    }
