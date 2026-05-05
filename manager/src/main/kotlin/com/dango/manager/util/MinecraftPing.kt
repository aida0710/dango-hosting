@file:Suppress("MatchingDeclarationName")

package com.dango.manager.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

@Serializable
data class MinecraftPingResult(
    val onlinePlayers: Int,
    val maxPlayers: Int,
)

private val json = Json { ignoreUnknownKeys = true }

fun pingMinecraftServer(
    host: String,
    port: Int,
    timeoutMs: Int = 3000,
): MinecraftPingResult? {
    return try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            socket.soTimeout = timeoutMs

            val output = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())

            // ハンドシェイクパケット: パケットID 0x00
            val handshake = ByteArrayOutputStream()
            val handshakeData = DataOutputStream(handshake)
            writeVarInt(handshakeData, 0x00) // パケットID
            writeVarInt(handshakeData, 767) // プロトコルバージョン (1.21.4)
            writeVarInt(handshakeData, host.length)
            handshakeData.writeBytes(host)
            handshakeData.writeShort(port)
            writeVarInt(handshakeData, 1) // 次の状態: ステータス

            val handshakeBytes = handshake.toByteArray()
            writeVarInt(output, handshakeBytes.size)
            output.write(handshakeBytes)

            // ステータスリクエストパケット: パケットID 0x00、フィールドなし
            writeVarInt(output, 1) // 長さ
            writeVarInt(output, 0x00) // パケットID
            output.flush()

            // レスポンスを読み取り
            readVarInt(input) // パケット長
            readVarInt(input) // パケットID (0x00)
            val jsonLength = readVarInt(input)
            val jsonBytes = ByteArray(jsonLength)
            input.readFully(jsonBytes)

            val responseJson = String(jsonBytes, Charsets.UTF_8)
            val element = json.parseToJsonElement(responseJson)
            val players = element.jsonObject["players"]?.jsonObject ?: return null

            MinecraftPingResult(
                onlinePlayers = players["online"]?.jsonPrimitive?.int ?: 0,
                maxPlayers = players["max"]?.jsonPrimitive?.int ?: 0,
            )
        }
    } catch (_: Exception) {
        null
    }
}

private fun writeVarInt(
    output: DataOutputStream,
    value: Int,
) {
    var v = value
    while (true) {
        if (v and 0x7F.inv() == 0) {
            output.writeByte(v)
            return
        }
        output.writeByte((v and 0x7F) or 0x80)
        v = v ushr 7
    }
}

private fun readVarInt(input: DataInputStream): Int {
    var result = 0
    var shift = 0
    while (true) {
        val b = input.readByte().toInt()
        result = result or ((b and 0x7F) shl shift)
        if (b and 0x80 == 0) return result
        shift += 7
        if (shift >= 32) throw IllegalStateException("VarInt too big")
    }
}
