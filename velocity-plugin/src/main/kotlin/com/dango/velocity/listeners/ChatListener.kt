package com.dango.velocity.listeners

import com.dango.velocity.DangoPlugin
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.player.PlayerChatEvent
import com.velocitypowered.api.proxy.ProxyServer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.slf4j.Logger
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ChatListener(
    @Suppress("unused") private val plugin: DangoPlugin,
    private val server: ProxyServer,
    private val logger: Logger,
) {
    // プレイヤーUUID → 称号のキャッシュ
    private val titleCache = ConcurrentHashMap<UUID, String>()

    fun cacheTitle(
        uuid: UUID,
        title: String?,
    ) {
        if (title != null) {
            titleCache[uuid] = title
        } else {
            titleCache.remove(uuid)
        }
    }

    fun removeTitle(uuid: UUID) {
        titleCache.remove(uuid)
    }

    @Subscribe
    fun onPlayerChat(event: PlayerChatEvent) {
        try {
            val player = event.player
            val message = event.message
            val isLocal = message.startsWith(".")

            // ローカルメッセージの場合は先頭の.を除去
            val displayMessage = if (isLocal) message.removePrefix(".") else message

            // 空メッセージは無視
            if (displayMessage.isBlank()) return

            val serverName =
                player.currentServer
                    .map { it.serverInfo.name }
                    .orElse("???")

            // キャッシュから称号を取得
            val title = titleCache[player.uniqueId]

            // NOTE: event.setResult(denied()) は署名付きチャット（MC 1.19.1+）で
            // "illegal protocol state" エラーを引き起こすため使用しない。
            // バニラチャットの抑制はPaper側の AsyncChatEvent で行う。

            // フォーマット済みメッセージを組み立て
            val prefix =
                if (isLocal) {
                    Component.text("[Local] ", NamedTextColor.GRAY)
                } else {
                    Component.text("[$serverName] ", NamedTextColor.GRAY)
                }

            val builder =
                Component
                    .text()
                    .append(prefix)

            if (!title.isNullOrBlank()) {
                builder.append(Component.text("[$title] ", NamedTextColor.GOLD))
            }

            builder
                .append(Component.text("${player.username}: ", NamedTextColor.WHITE))
                .append(Component.text(displayMessage, NamedTextColor.WHITE))

            val chatComponent = builder.build()

            if (isLocal) {
                // ローカル: 同じサーバーのプレイヤーにのみ配信
                player.currentServer.ifPresent { currentServer ->
                    currentServer.server.playersConnected.forEach { p ->
                        p.sendMessage(chatComponent)
                    }
                }
            } else {
                // グローバル: 全プレイヤーに配信
                server.allPlayers.forEach { p ->
                    p.sendMessage(chatComponent)
                }
            }
        } catch (e: Exception) {
            logger.error("チャット処理中にエラーが発生しました", e)
        }
    }
}
