package com.kpa.piremote.net

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.kpa.piremote.config.AppConfig
import com.kpa.piremote.config.SshAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class SshResult(
    val success: Boolean,
    val message: String,
    val exitCode: Int? = null
)

/**
 * SSH 远程执行（com.github.mwiede:jsch，支持 ed25519 / rsa-sha2）。
 *
 * 注意：挂起命令（systemctl suspend）执行后主机通常会立刻断网，
 * 导致 SSH 通道非正常断开 —— 这种情况视为“命令已送达”，给出友好提示而不是报错。
 */
object SshSuspend {

    suspend fun exec(
        cfg: AppConfig,
        command: String,
        connectTimeoutMs: Int = 8000,
        execTimeoutMs: Int = 5000
    ): SshResult = withContext(Dispatchers.IO) {
        val host = cfg.effectiveSshHost
        val user = cfg.sshUser.trim()
        if (host.isBlank() || user.isBlank()) {
            return@withContext SshResult(false, "SSH 主机或用户名未配置")
        }
        if (command.isBlank()) {
            return@withContext SshResult(false, "挂起命令为空")
        }

        var session: Session? = null
        var channel: ChannelExec? = null
        try {
            val jsch = JSch()
            if (cfg.sshAuth == SshAuth.PRIVATE_KEY) {
                val keyText = cfg.sshPrivateKey.trim()
                require(keyText.isNotBlank()) { "请粘贴私钥内容" }
                val keyBytes = keyText.toByteArray()
                // OpenSSH 私钥可无独立公钥，prv/pub 传同一份即可
                jsch.addIdentity("pi_remote_key", keyBytes, keyBytes, cfg.sshKeyPassphrase.toByteArray())
            }

            session = jsch.getSession(user, host, cfg.sshPort)
            if (cfg.sshAuth == SshAuth.PASSWORD) {
                session.setPassword(cfg.sshPassword) // 必须在 connect 前设置
            }
            session.setConfig("StrictHostKeyChecking", "no")
            session.setConfig("UserKnownHostsFile", "/dev/null")
            session.setConfig("server_alive_interval", "5")
            session.connect(connectTimeoutMs)

            channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            // 命令用到 sudo 时，把 SSH 密码管道写入 stdin（sudo -S），
            // 避免密码出现在命令行/进程列表
            if (command.trim().startsWith("sudo")) {
                val inStream = java.io.ByteArrayInputStream((cfg.sshPassword + "\n").toByteArray())
                channel.setInputStream(inStream)
            }
            val errStream = ByteArrayOutputStream()
            channel.setErrStream(errStream)
            channel.connect(connectTimeoutMs)

            // 命令发出后轮询等待退出；主机挂起会直接断连（通道关闭）
            val deadline = System.currentTimeMillis() + execTimeoutMs
            while (System.currentTimeMillis() < deadline && !channel.isClosed) {
                Thread.sleep(50)
            }
            val exit = if (channel.isClosed) channel.exitStatus else -1
            val errText = errStream.toString().trim()

            SshResult(
                success = true,
                message = when {
                    exit == 0 -> "命令已执行，主机可能正在挂起"
                    errText.isNotBlank() -> "命令返回异常（exit=$exit）：$errText"
                    else -> "命令已送达，未取到退出码（exit=$exit），主机可能已挂起"
                },
                exitCode = exit
            )
        } catch (e: JSchException) {
            if (channel != null) {
                // 命令已送出后通道断开 = 主机挂起的表现
                SshResult(true, "命令已送达，连接随即断开（主机可能正在挂起）：${e.message}")
            } else {
                SshResult(false, "SSH 连接失败：${e.message}")
            }
        } catch (e: IllegalArgumentException) {
            SshResult(false, e.message ?: "参数错误")
        } catch (e: Exception) {
            SshResult(false, "SSH 执行异常：${e.message}")
        } finally {
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
        }
    }

    /** 一键测试连接：echo OK && hostname */
    suspend fun testConnection(cfg: AppConfig): SshResult =
        exec(cfg, "echo OK && hostname", connectTimeoutMs = 8000, execTimeoutMs = 10000)
}
