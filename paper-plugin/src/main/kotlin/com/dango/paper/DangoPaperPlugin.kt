package com.dango.paper

import com.dango.paper.commands.CodeCommand
import com.dango.paper.commands.ShopCommand
import com.dango.paper.commands.TutorialCommand
import com.dango.paper.commands.YmGuiCommand
import com.dango.paper.gui.GuiManager
import com.dango.paper.listeners.*
import com.dango.paper.npc.TutorialNpcListener
import com.dango.paper.npc.TutorialNpcManager
import com.dango.paper.npc.TutorialWalkthrough
import com.dango.paper.scheduler.BatchReporter
import kotlinx.coroutines.runBlocking
import org.bukkit.plugin.java.JavaPlugin

class DangoPaperPlugin : JavaPlugin() {
    private lateinit var managerClient: ManagerClient
    private lateinit var batchReporter: BatchReporter
    private lateinit var serverName: String
    private var tutorialNpcManager: TutorialNpcManager? = null
    private var tutorialWalkthrough: TutorialWalkthrough? = null

    override fun onEnable() {
        val managerUrl = System.getenv("MANAGER_URL") ?: "http://localhost:8080/api"
        serverName = System.getenv("SERVER_NAME") ?: "unknown"
        val internalApiKey = System.getenv("INTERNAL_API_KEY") ?: "dev-api-key-change-me"

        managerClient = ManagerClient(managerUrl, internalApiKey, logger)

        logger.info("Dango Hostingプラグインを初期化中...")
        logger.info("Manager URL: $managerUrl")
        logger.info("サーバー名: $serverName")

        val blockBreakListener = BlockBreakListener()
        val mobKillListener = MobKillListener()
        val blockPlaceListener = BlockPlaceListener()

        server.pluginManager.registerEvents(blockBreakListener, this)
        server.pluginManager.registerEvents(mobKillListener, this)
        server.pluginManager.registerEvents(blockPlaceListener, this)
        server.pluginManager.registerEvents(JoinQuitListener(), this)
        server.pluginManager.registerEvents(ChatListener(), this)
        server.pluginManager.registerEvents(DimensionListener(this, managerClient), this)

        batchReporter =
            BatchReporter(
                plugin = this,
                managerClient = managerClient,
                blockBreakListener = blockBreakListener,
                mobKillListener = mobKillListener,
                blockPlaceListener = blockPlaceListener,
                serverName = serverName,
                logger = logger,
            )
        batchReporter.start()

        val shopCommand = ShopCommand(this, managerClient)
        getCommand("shop")?.setExecutor(shopCommand)
        server.pluginManager.registerEvents(shopCommand, this)

        val guiManager = GuiManager()
        server.pluginManager.registerEvents(guiManager, this)
        val ymGuiCommand = YmGuiCommand(this, guiManager, managerClient, serverName)
        getCommand("dango-gui")?.setExecutor(ymGuiCommand)

        // ロビーサーバーの場合はウォークスルーを先に初期化
        var walkthrough: TutorialWalkthrough? = null
        if (serverName == "lobby") {
            val npcManager = TutorialNpcManager(this)
            tutorialNpcManager = npcManager
            walkthrough = TutorialWalkthrough(this)
            tutorialWalkthrough = walkthrough
        }

        // ホットバー9番にメニューアイテム（ネザースター）を配置
        val menuItemListener = MenuItemListener(this, guiManager, managerClient, serverName, walkthrough)
        server.pluginManager.registerEvents(menuItemListener, this)

        // BungeeCord messaging channel for server transfers
        server.messenger.registerOutgoingPluginChannel(this, "BungeeCord")

        // ワールドボーダー・難易度設定（ワールド読み込み待ち5秒）
        server.scheduler.runTaskLater(
            this,
            Runnable {
                applyWorldBorder()
                applyDifficulty()
            },
            100L,
        )

        // ロビーサーバーの場合のみチュートリアルNPCを設置
        if (serverName == "lobby" && walkthrough != null) {
            val npcManager = tutorialNpcManager!!
            server.pluginManager.registerEvents(TutorialNpcListener(this, guiManager, walkthrough), this)
            server.pluginManager.registerEvents(walkthrough, this)
            getCommand("tutorial")?.let { cmd ->
                val tutorialCommand = TutorialCommand(guiManager)
                cmd.setExecutor(tutorialCommand)
                cmd.tabCompleter = tutorialCommand
            }
            // ワールド読み込み後にNPCをスポーン＆ロビー用ゲームルール設定
            server.scheduler.runTaskLater(
                this,
                Runnable {
                    npcManager.spawnAtDefaultLocation()
                    applyLobbyGameRules()
                },
                100L,
            )
            getCommand("dangocode")?.setExecutor(CodeCommand(this, managerClient))
            logger.info("チュートリアルNPCシステムを初期化しました")
        }

        logger.info("Dango Hostingプラグインの初期化が完了しました")
    }

    override fun onDisable() {
        logger.info("Dango Hostingプラグインをシャットダウン中...")
        tutorialWalkthrough?.shutdown()
        tutorialNpcManager?.removeNpc()
        syncWorldBorderToDb()
        if (::batchReporter.isInitialized) {
            batchReporter.stop()
        }
        if (::managerClient.isInitialized) {
            managerClient.close()
        }
        logger.info("Dango Hostingプラグインのシャットダウンが完了しました")
    }

    private fun applyLobbyGameRules() {
        val world = server.worlds.firstOrNull() ?: return
        world.setGameRule(org.bukkit.GameRule.DO_DAYLIGHT_CYCLE, false)
        world.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, false)
        world.setGameRule(org.bukkit.GameRule.DO_WEATHER_CYCLE, false)
        world.setGameRule(org.bukkit.GameRule.DO_FIRE_TICK, false)
        world.setGameRule(org.bukkit.GameRule.RANDOM_TICK_SPEED, 0)
        world.difficulty = org.bukkit.Difficulty.PEACEFUL
        world.time = 0
        world.setSpawnLocation(27, 86, -8)
        world.livingEntities
            .filter { it !is org.bukkit.entity.Player && it !is org.bukkit.entity.ArmorStand }
            .forEach { it.remove() }
        logger.info("ロビー用ゲームルールを適用しました（時間固定: 0、モブスポーン無効、スポーン: 27,86,-8）")
    }

    private fun applyDifficulty() {
        if (serverName == "lobby") return // ロビーはapplyLobbyGameRulesで設定済み

        val world = server.worlds.firstOrNull() ?: return
        val serverInfo = runBlocking { managerClient.getServer(serverName) } ?: return
        val difficulty =
            when (serverInfo.difficulty) {
                com.dango.common.models.Difficulty.PEACEFUL -> org.bukkit.Difficulty.PEACEFUL
                com.dango.common.models.Difficulty.EASY -> org.bukkit.Difficulty.EASY
                com.dango.common.models.Difficulty.NORMAL -> org.bukkit.Difficulty.NORMAL
                com.dango.common.models.Difficulty.HARD -> org.bukkit.Difficulty.HARD
            }
        world.difficulty = difficulty
        logger.info("難易度を設定: $difficulty")
    }

    private fun applyWorldBorder() {
        val world =
            server.worlds.firstOrNull() ?: run {
                logger.warning("ワールドが見つかりません。ワールドボーダー設定をスキップします")
                return
            }

        val radius =
            runBlocking {
                managerClient.getServerConfig(serverName)?.worldBorderRadius
            } ?: 8000

        world.worldBorder.center = world.spawnLocation
        world.worldBorder.size = radius * 2.0
        logger.info("ワールドボーダーを設定: 半径$radius (直径${radius * 2})")
    }

    private fun syncWorldBorderToDb() {
        if (!::managerClient.isInitialized || !::serverName.isInitialized) return

        val world = server.worlds.firstOrNull() ?: return
        val currentRadius = (world.worldBorder.size / 2.0).toInt()

        runBlocking {
            managerClient.updateWorldBorder(serverName, currentRadius)
        }
        logger.info("ワールドボーダーをDBに同期: 半径$currentRadius")
    }
}
