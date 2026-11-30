package com.kpa.piremote.config

import android.net.Uri

/** 顶部 / 挖孔屏显示模式 */
enum class CutoutMode(val label: String) {
    /** 沉浸真全屏 + 顶部挖孔安全留白（默认推荐） */
    IMMERSIVE_SAFE("沉浸真全屏 + 挖孔安全留白"),

    /** 彻底无遮挡穿透全屏（网页自行适配 safe-area 时使用） */
    FULL_BLEED("彻底无遮挡穿透全屏"),

    /** 无地址栏 + 保留透明状态栏（方便看时间电量） */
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

data class AppConfig(
    // ── 网页 ──────────────────────────────────────────────
    val webUrl: String = "http://192.168.2.13:30141",
    val cutoutMode: CutoutMode = CutoutMode.IMMERSIVE_SAFE,
    val keepScreenOn: Boolean = false,
    val pillSizeDp: Int = 46,
    // ── WoL ───────────────────────────────────────────────
    val wolEnabled: Boolean = true,
    val wolMac: String = "",
    /** 广播地址；留空 = 自动按 Web 主机同网段 .255 推算 */
    val wolBroadcast: String = "",
    val wolPort: Int = 9,
    /** 唤醒后自动轮询等待上线 */
    val wolAutoWait: Boolean = true,
    // ── SSH ───────────────────────────────────────────────
    val sshHostFollowWeb: Boolean = true,
    val sshHost: String = "192.168.2.13",
    val sshPort: Int = 22,
    val sshUser: String = "",
    val sshAuth: SshAuth = SshAuth.PASSWORD,
    val sshPassword: String = "",
    val sshPrivateKey: String = "",
    val sshKeyPassphrase: String = "",
    val suspendCommand: String = "systemctl suspend"
) {
    /** 生效的 Web 主机 */
    val webHost: String? = runCatching { Uri.parse(webUrl.trim()).host }.getOrNull()

    /** 生效的 Web 端口（-1 表示无效） */
    val webPort: Int = runCatching { Uri.parse(webUrl.trim()).port }.getOrNull() ?: -1

    /** 生效的 WoL 广播地址 */
    val effectiveWolBroadcast: String
        get() {
            val manual = wolBroadcast.trim()
            if (manual.isNotBlank()) return manual
            val host = webHost ?: return ""
            return host.substringBeforeLast('.').ifBlank { host } + ".255"
        }

    /** 生效的 SSH 主机 */
    val effectiveSshHost: String =
        if (sshHostFollowWeb) (webHost ?: sshHost.trim()) else sshHost.trim()

    val sshConfigured: Boolean =
        sshUser.isNotBlank() &&
            (sshAuth == SshAuth.PASSWORD || sshPrivateKey.isNotBlank())
}
