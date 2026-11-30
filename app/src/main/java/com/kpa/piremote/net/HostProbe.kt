package com.kpa.piremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * 主机存活检测：
 * 1) 优先 ICMP ping（ROM 自带 ping 命令时，等价于手机里 ping 一下电脑）
 * 2) 没有 ping 工具或 ICMP 被拦时，回退 TCP 端口探测
 */
object HostProbe {

    private const val PING_TIMEOUT_SEC = 2

    private var pingPath: String? = null
    private var pingChecked = false

    /** 系统自带 ping 可执行文件（多数现代 ROM 没有，部分有） */
    private fun pingBinary(): String? {
        if (pingChecked) return pingPath
        pingChecked = true
        pingPath = listOf(
            "/system/bin/ping",
            "/system/xbin/ping",
            "/vendor/bin/ping"
        ).firstOrNull { p -> File(p).exists() && File(p).canExecute() }
        return pingPath
    }

    /** 存活检测：先 ping，ping 不可用/不通再 TCP 探测 */
    suspend fun isAlive(host: String, tcpPort: Int, timeoutMs: Int = 2500): Boolean =
        withContext(Dispatchers.IO) {
            if (host.isBlank()) return@withContext false
            val ping = pingBinary()
            if (ping != null) {
                val ok = runCatching {
                    val p = Runtime.getRuntime().exec(
                        arrayOf(ping, "-c", "1", "-W", PING_TIMEOUT_SEC.toString(), host)
                    )
                    try {
                        p.waitFor((PING_TIMEOUT_SEC + 2).toLong(), TimeUnit.SECONDS) && p.exitValue() == 0
                    } finally {
                        p.destroy()
                    }
                }.getOrDefault(false)
                if (ok) return@withContext true
            }
            isReachable(host, tcpPort, timeoutMs)
        }

    /** TCP 端口可达性探测 */
    suspend fun isReachable(host: String, port: Int, timeoutMs: Int = 2500): Boolean =
        withContext(Dispatchers.IO) {
            if (host.isBlank() || port <= 0) return@withContext false
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                }
                true
            }.getOrDefault(false)
        }
}
