package com.dango.paper.listeners

import io.papermc.paper.event.player.AsyncChatEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/**
 * バニラのチャット表示を抑制する。
 * チャットのフォーマットと配信はVelocity側のChatListenerが担当する。
 */
class ChatListener : Listener {
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onChat(event: AsyncChatEvent) {
        event.isCancelled = true
    }
}
