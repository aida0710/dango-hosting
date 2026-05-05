package com.dango.paper.gui

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.inventory.InventoryView
import java.util.UUID
import kotlin.test.Test

class GuiManagerTest {
    private val guiManager = GuiManager()
    private val playerUuid = UUID.randomUUID()

    private fun mockPlayer(): Player =
        mockk<Player> {
            every { uniqueId } returns playerUuid
        }

    private fun mockCloseEvent(
        player: Player,
        title: String,
    ): InventoryCloseEvent {
        val view =
            mockk<InventoryView> {
                every { title() } returns Component.text(title)
            }
        return mockk<InventoryCloseEvent> {
            every { this@mockk.player } returns player
            every { this@mockk.view } returns view
        }
    }

    private fun mockClickEvent(
        player: Player,
        title: String,
    ): InventoryClickEvent {
        val view =
            mockk<InventoryView> {
                every { title() } returns Component.text(title)
            }
        return mockk<InventoryClickEvent>(relaxed = true) {
            every { whoClicked } returns player
            every { this@mockk.view } returns view
        }
    }

    private fun stubPage(title: String): GuiPage =
        mockk<GuiPage>(relaxed = true) {
            every { this@mockk.title } returns title
            every { matches(title) } returns true
            every { matches(any()) } answers {
                firstArg<String>() == title
            }
        }

    @Test
    fun `ページ遷移時に古いインベントリのcloseイベントでplayerPagesから削除されない`() {
        val player = mockPlayer()
        val oldPage = stubPage("古いページ")
        val newPage = stubPage("新しいページ")

        // 古いページを登録
        guiManager.openPage(player, oldPage)

        // ページ遷移: 新しいページを開く
        guiManager.openPage(player, newPage)

        // 古いインベントリのcloseイベントが発火（ページ遷移時に起きる）
        val closeEvent = mockCloseEvent(player, "古いページ")
        guiManager.onInventoryClose(closeEvent)

        // 新しいページでのクリックがキャンセルされることを検証
        val clickEvent = mockClickEvent(player, "新しいページ")
        guiManager.onInventoryClick(clickEvent)

        verify { clickEvent.isCancelled = true }
        verify { newPage.onClick(clickEvent) }
    }

    @Test
    fun `同じタイトルのGUIへの遷移時もcloseイベントでplayerPagesから削除されない`() {
        val player = mockPlayer()
        val oldPage = stubPage("マイルストーン")
        val newPage = stubPage("マイルストーン")

        guiManager.openPage(player, oldPage)

        // 同じタイトルの新ページへ遷移
        guiManager.openPage(player, newPage)

        // 古いインベントリのcloseイベント
        val closeEvent = mockCloseEvent(player, "マイルストーン")
        guiManager.onInventoryClose(closeEvent)

        // 新しいページでのクリックがキャンセルされることを検証
        val clickEvent = mockClickEvent(player, "マイルストーン")
        guiManager.onInventoryClick(clickEvent)

        verify { clickEvent.isCancelled = true }
        verify { newPage.onClick(clickEvent) }
    }

    @Test
    fun `通常のGUIクローズではplayerPagesから正しく削除される`() {
        val player = mockPlayer()
        val page = stubPage("テストGUI")

        guiManager.openPage(player, page)

        // 通常のクローズ（ページ遷移ではない）
        val closeEvent = mockCloseEvent(player, "テストGUI")
        guiManager.onInventoryClose(closeEvent)

        // クローズ後のクリックはキャンセルされない（playerPagesにいない）
        val clickEvent = mockClickEvent(player, "テストGUI")
        guiManager.onInventoryClick(clickEvent)

        verify(exactly = 0) { clickEvent.isCancelled = true }
        verify { page.onClose(player) }
    }
}
