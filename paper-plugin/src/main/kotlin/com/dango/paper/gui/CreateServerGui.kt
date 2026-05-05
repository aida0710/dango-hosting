package com.dango.paper.gui

import com.dango.common.models.GameMode
import com.dango.common.models.ServerTemplate
import com.dango.paper.ManagerClient
import com.dango.paper.gui.MainMenuGui.Companion.createItem
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class CreateServerGui(
    private val plugin: JavaPlugin,
    private val guiManager: GuiManager,
    private val managerClient: ManagerClient,
    private val serverName: String,
) : GuiPage("サーバー作成") {
    private var selectedTemplate: ServerTemplate? = null
    private var selectedGameMode: GameMode? = null

    override fun matches(rawTitle: String): Boolean =
        rawTitle == "サーバー作成" || rawTitle == "ゲームモード選択" || rawTitle == "サーバー名入力"

    override fun open(player: Player) {
        // Step 1: Template selection
        openTemplateSelection(player)
    }

    private fun openTemplateSelection(player: Player) {
        val inventory = Bukkit.createInventory(null, 27, Component.text("サーバー作成"))

        inventory.setItem(4, createItem(Material.PAPER, "テンプレートを選択", "サーバーの種類を選んでください"))

        // VANILLA
        val vanilla = ItemStack(Material.GRASS_BLOCK)
        vanilla.editMeta { meta ->
            meta.displayName(Component.text("VANILLA", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false))
            meta.lore(
                listOf(
                    Component
                        .text("標準的なバニラワールド", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                ),
            )
        }
        inventory.setItem(12, vanilla)

        // FLAT
        val flat = ItemStack(Material.DIRT)
        flat.editMeta { meta ->
            meta.displayName(Component.text("FLAT", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false))
            meta.lore(
                listOf(
                    Component.text("フラットワールド", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                ),
            )
        }
        inventory.setItem(14, flat)

        inventory.setItem(22, createItem(Material.BARRIER, "戻る"))

        player.openInventory(inventory)
    }

    private fun openGameModeSelection(player: Player) {
        val inventory = Bukkit.createInventory(null, 27, Component.text("ゲームモード選択"))

        inventory.setItem(4, createItem(Material.PAPER, "ゲームモードを選択"))

        val survival = ItemStack(Material.IRON_SWORD)
        survival.editMeta { meta ->
            meta.displayName(Component.text("SURVIVAL", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(11, survival)

        val adventure = ItemStack(Material.MAP)
        adventure.editMeta { meta ->
            meta.displayName(Component.text("ADVENTURE", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(13, adventure)

        val creative = ItemStack(Material.DIAMOND_BLOCK)
        creative.editMeta { meta ->
            meta.displayName(Component.text("CREATIVE", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false))
        }
        inventory.setItem(15, creative)

        inventory.setItem(22, createItem(Material.BARRIER, "戻る"))

        player.openInventory(inventory)
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val rawTitle =
            net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText()
                .serialize(event.view.title())

        when (rawTitle) {
            "サーバー作成" -> handleTemplateClick(player, event.rawSlot)
            "ゲームモード選択" -> handleGameModeClick(player, event.rawSlot)
        }
    }

    private fun handleTemplateClick(
        player: Player,
        slot: Int,
    ) {
        when (slot) {
            12 -> {
                selectedTemplate = ServerTemplate.VANILLA
                player.closeInventory()
                guiManager.registerPage(player, this)
                openGameModeSelection(player)
            }

            14 -> {
                selectedTemplate = ServerTemplate.FLAT
                player.closeInventory()
                guiManager.registerPage(player, this)
                openGameModeSelection(player)
            }

            22 -> {
                player.closeInventory()
                guiManager.openPage(player, MainMenuGui(plugin, guiManager, managerClient, serverName))
            }
        }
    }

    private fun handleGameModeClick(
        player: Player,
        slot: Int,
    ) {
        when (slot) {
            11 -> {
                selectedGameMode = GameMode.SURVIVAL
                promptName(player)
            }

            13 -> {
                selectedGameMode = GameMode.ADVENTURE
                promptName(player)
            }

            15 -> {
                selectedGameMode = GameMode.CREATIVE
                promptName(player)
            }

            22 -> {
                player.closeInventory()
                guiManager.registerPage(player, this)
                openTemplateSelection(player)
            }
        }
    }

    private fun promptName(player: Player) {
        player.closeInventory()
        SignInputGui(plugin, "サーバー名入力") { p, name ->
            createServer(p, name)
        }.open(player)
    }

    private fun createServer(
        player: Player,
        name: String,
    ) {
        val template = selectedTemplate ?: return
        val gamemode = selectedGameMode ?: return

        val nameRegex = Regex("^[a-zA-Z0-9_-]{1,32}$")
        if (!nameRegex.matches(name)) {
            player.sendMessage(
                Component.text(
                    "サーバー名は英数字、ハイフン(-)、アンダースコア(_)のみ使用できます（最大32文字）。",
                    NamedTextColor.RED,
                ),
            )
            return
        }

        player.sendMessage(Component.text("サーバー '$name' を作成中...", NamedTextColor.YELLOW))

        Bukkit.getScheduler().runTaskAsynchronously(
            plugin,
            Runnable {
                // Check rank limit
                val rankInfo = runBlocking { managerClient.getRank(player.uniqueId.toString()) }
                if (rankInfo != null && rankInfo.currentServers >= rankInfo.maxServers) {
                    player.sendMessage(
                        Component.text(
                            "サーバー上限に達しています (${rankInfo.currentServers}/${rankInfo.maxServers})。/rankup で上限を増やせます。",
                            NamedTextColor.RED,
                        ),
                    )
                    return@Runnable
                }

                val result =
                    runBlocking {
                        managerClient.createServer(
                            name = name,
                            ownerUuid = player.uniqueId.toString(),
                            template = template,
                            gamemode = gamemode,
                        )
                    }
                if (result.server != null) {
                    player.sendMessage(
                        Component.text("サーバー '$name' を作成しました！", NamedTextColor.GREEN),
                    )
                } else {
                    player.sendMessage(
                        Component.text(
                            result.errorMessage ?: "サーバー '$name' の作成に失敗しました。",
                            NamedTextColor.RED,
                        ),
                    )
                }
            },
        )
    }
}
