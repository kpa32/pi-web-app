package com.kpa.piremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** 局域网 MAC 唤醒（Wake-on-LAN，Magic Packet） */
object WakeOnLan {

    /** 清洗 MAC：支持 AA:BB:CC:DD:EE:FF / AA-BB-... / AABBCCDDEEFF */
    fun normalizeMac(raw: String): ByteArray? {
        val hex = raw.trim().filter { it.isLetterOrDigit() }.lowercase()
        if (hex.length != 12) return null
        return ByteArray(6) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    fun isValidMac(raw: String): Boolean = normalizeMac(raw) != null

    /**
     * 发送 Magic Packet：6 字节 0xFF + 16 次重复的 6 字节 MAC。
     * 默认连续发 [count] 次（间隔 [intervalMs] ms），提高局域网丢包下的成功率。
     */
    suspend fun send(
        mac: String,
        broadcastIp: String,
        port: Int,
        count: Int = 3,
        intervalMs: Long = 150
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(normalizeMac(mac) != null) { "MAC 地址格式不正确：$mac" }
            val macBytes = requireNotNull(normalizeMac(mac))
            val packet = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) packet[i] = 0xFF.toByte()
            for (r in 0 until 16) System.arraycopy(macBytes, 0, packet, 6 + r * 6, 6)
            val addr = InetAddress.getByName(broadcastIp)
            DatagramSocket().use { socket ->
                socket.soTimeout = 3000
                socket.broadcast = true
                val dp = DatagramPacket(packet, packet.size, addr, port)
                for (i in 1..count) {
                    socket.send(dp)
                    if (i < count) delay(intervalMs)
                }
            }
        }
    }
}
