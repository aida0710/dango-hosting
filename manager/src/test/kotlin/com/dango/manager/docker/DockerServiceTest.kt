package com.dango.manager.docker

import com.dango.common.models.GameMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DockerServiceTest {
    @Test
    fun `buildBinds mounts paper plugin as dango-paper jar`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "test",
                patchesHostDir = "/host/patches",
                paperPluginJar = "/host/dango-paper-plugin-1.0.0.jar",
            )

        val pluginBind = binds.find { it.volume.path.contains("plugins") }
        assertNotNull(pluginBind, "plugin bind mount should exist")
        assertEquals("/data/plugins/dango-paper.jar", pluginBind.volume.path)
        assertEquals("/host/dango-paper-plugin-1.0.0.jar", pluginBind.path)
    }

    @Test
    fun `buildBinds includes data directory`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "my-server",
                patchesHostDir = "",
                paperPluginJar = "",
            )

        val dataBind = binds.find { it.volume.path == "/data" }
        assertNotNull(dataBind)
        assertEquals("/host/data/my-server", dataBind.path)
    }

    @Test
    fun `buildBinds includes patches when patchesHostDir is set`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "test",
                patchesHostDir = "/host/patches",
                paperPluginJar = "",
            )

        val patchesBind = binds.find { it.volume.path == "/patches" }
        assertNotNull(patchesBind)
    }

    @Test
    fun `buildBinds includes WorldEdit jar when gamemode is CREATIVE`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "test",
                patchesHostDir = "",
                paperPluginJar = "",
                gameMode = GameMode.CREATIVE,
                worldEditJar = "/host/worldedit-bukkit-7.4.0.jar",
            )

        val worldEditBind = binds.find { it.volume.path == "/data/plugins/worldedit.jar" }
        assertNotNull(worldEditBind, "WorldEdit bind mount should exist for CREATIVE mode")
        assertEquals("/host/worldedit-bukkit-7.4.0.jar", worldEditBind.path)
    }

    @Test
    fun `buildBinds does not include WorldEdit jar when gamemode is SURVIVAL`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "test",
                patchesHostDir = "",
                paperPluginJar = "",
                gameMode = GameMode.SURVIVAL,
                worldEditJar = "/host/worldedit-bukkit-7.4.0.jar",
            )

        val worldEditBind = binds.find { it.volume.path == "/data/plugins/worldedit.jar" }
        assertNull(worldEditBind, "WorldEdit bind mount should NOT exist for SURVIVAL mode")
    }

    @Test
    fun `buildBinds does not include WorldEdit jar when worldEditJar is empty`() {
        val binds =
            DockerService.buildBinds(
                dataDir = "/host/data",
                serverName = "test",
                patchesHostDir = "",
                paperPluginJar = "",
                gameMode = GameMode.CREATIVE,
                worldEditJar = "",
            )

        val worldEditBind = binds.find { it.volume.path == "/data/plugins/worldedit.jar" }
        assertNull(worldEditBind, "WorldEdit bind mount should NOT exist when worldEditJar is empty")
    }
}
