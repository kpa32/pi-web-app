package com.kpa.piremote.config

import com.kpa.piremote.net.WakeOnLan

/** 顶部 / 挖孔屏显示模式 */
enum class CutoutMode(val label: String) {
    /** 沉浸真全屏 + 顶部挖孔安全留白（默认推荐） */
    IMMERSIVE_SAFE("沉浸真全屏 + 挖孔安全留白"),

    /** 彻底无遮挡穿透全屏 */
    FULL_BLEED("彻底无遮挡穿透全屏"),

    /** 保留透明状态栏（方便看时间电量） */
    KEEP_STATUS_BAR("保留透明状态栏");

    companion object {
        fun fromName(name: String?): CutoutMode =
            entries.firstOrNull { it.name == name } ?: IMMERSIVE_SAFE
    }
}

/** SSH 认证方式 */
enum class SshAuth(val label: String) {
    PASSWORD("密码"),
    PRIVATE_KEY("OpenSSH 私钥")
}

/**
 * 应用配置：纯「远程电源控制」定位
 * - 主机：被控制电脑的内网 IP + 在线探测端口
 * - WoL：局域网唤醒
 * - SSH：远程挂起
 */
data class AppConfig(
    // ── 主机 ─────────────────────────────────────────
    /** 被控制电脑的内网 IP */
    val hostIp: String = "192.168.2.13",
    /** 在线探测端口（默认 SSH 端口 22；TCP 连通 = 主机在线） */
    val probePort: Int = 22,

    val cutoutMode: CutoutMode = CutoutMode.IMMERSIVE_SAFE,
    val keepScreenOn: Boolean = false,

    // ── WoL 唤醒 ──────────────────────────────────────
    val wolMac: String = "F0:2F:74:DA:28:5C",
    /** 广播地址；留空 = 自动按主机 IP 同网段 .255 推算 */
    val wolBroadcast: String = "",
    val wolPort: Int = 9,
    /** 唤醒后自动轮询等待上线（45 秒） */
    val wolAutoWait: Boolean = true,

    // ── SSH 挂起 ──────────────────────────────────────
    /** SSH 主机；留空 = 跟随 hostIp */
    val sshHost: String = "",
    val sshPort: Int = 22,
    val sshUser: String = "kpa",
    val sshAuth: SshAuth = SshAuth.PASSWORD,
    val sshPassword: String = "aa123123",
    val sshPrivateKey: String = "",
    val sshKeyPassphrase: String = "",
    /** 挂起命令（sudo -S 从 stdin 读密码，由 App 自动管道注入） */
    val suspendCommand: String = "sudo -S systemctl suspend"
) {
    /** 主机 IP（去空格） */
    val host: String get() = hostIp.trim()

    /** 生效的 WoL 广播地址 */
    val effectiveWolBroadcast: String
        get() {
            val manual = wolBroadcast.trim()
            if (manual.isNotBlank()) return manual
            val h = host
            if (h.isBlank()) return ""
            return h.substringBeforeLast('.').ifBlank { h } + ".255"
        }

    /** 生效的 SSH 主机 */
    val effectiveSshHost: String get() = sshHost.trim().ifBlank { host }

    val wolConfigured: Boolean get() =
        WakeOnLan.isValidMac(wolMac) && effectiveWolBroadcast.isNotBlank()

    val sshConfigured: Boolean get() =
        sshUser.isNotBlank() &&
            (sshAuth == SshAuth.PASSWORD && sshPassword.isNotBlank() ||
                sshAuth == SshAuth.PRIVATE_KEY && sshPrivateKey.isNotBlank())

    val probeConfigured: Boolean get() =
        host.isNotBlank() && probePort in 1..65535
}
