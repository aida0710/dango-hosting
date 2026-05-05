package com.dango.manager.auth

import java.security.SecureRandom
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

class AuthCodeManager(
    private val codeTtlMinutes: Long = 5,
) {
    data class PendingAuth(
        val playerUuid: String,
        val playerName: String,
        val expiresAt: Instant,
    )

    private val codes = ConcurrentHashMap<String, PendingAuth>()
    private val playerCodes = ConcurrentHashMap<String, String>()
    private val random = SecureRandom()
    private val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateCode(
        playerUuid: String,
        playerName: String,
    ): String {
        // 同じプレイヤーの既存コードを削除
        playerCodes.remove(playerUuid)?.let { codes.remove(it) }

        val code = (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
        val pending =
            PendingAuth(
                playerUuid = playerUuid,
                playerName = playerName,
                expiresAt = Instant.now().plusSeconds(codeTtlMinutes * 60),
            )
        codes[code] = pending
        playerCodes[playerUuid] = code
        return code
    }

    fun verifyCode(code: String): PendingAuth? {
        val pending = codes.remove(code) ?: return null
        playerCodes.remove(pending.playerUuid)
        if (Instant.now().isAfter(pending.expiresAt)) {
            return null
        }
        return pending
    }

    fun cleanup() {
        val now = Instant.now()
        codes.entries.removeIf { (_, v) ->
            if (now.isAfter(v.expiresAt)) {
                playerCodes.remove(v.playerUuid)
                true
            } else {
                false
            }
        }
    }
}
