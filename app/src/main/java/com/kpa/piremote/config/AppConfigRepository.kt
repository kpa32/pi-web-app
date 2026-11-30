package com.kpa.piremote.config

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** SharedPreferences 封装：所有配置以 StateFlow 暴露，UI 直接 collectAsState */
class AppConfigRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(load())
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    fun current(): AppConfig = _config.value

    fun update(transform: (AppConfig) -> AppConfig) {
        val next = transform(_config.value)
        save(next)
        _config.value = next
    }

    // ── 悬浮球停靠位置（UI 状态，同库存储）──────────────────────
    var pillEdgeRight: Boolean
        get() = prefs.getBoolean(KEY_PILL_EDGE_RIGHT, true)
        set(value) {
            if (prefs.getBoolean(KEY_PILL_EDGE_RIGHT, true) != value) {
                prefs.edit().putBoolean(KEY_PILL_EDGE_RIGHT, value).apply()
            }
        }

    var pillYFrac: Float
        get() = prefs.getFloat(KEY_PILL_Y_FRAC, 0.38f)
        set(value) {
            if (Math.abs(prefs.getFloat(KEY_PILL_Y_FRAC, 0.38f) - value) > 0.01f) {
                prefs.edit().putFloat(KEY_PILL_Y_FRAC, value).apply()
            }
        }

    private fun load(): AppConfig {
        val d = AppConfig()
        return AppConfig(
            webUrl = prefs.getString(KEY_WEB_URL, d.webUrl) ?: d.webUrl,
            cutoutMode = CutoutMode.fromName(prefs.getString(KEY_CUTOUT_MODE, null)),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            pillSizeDp = prefs.getInt(KEY_PILL_SIZE, d.pillSizeDp),
            wolEnabled = prefs.getBoolean(KEY_WOL_ENABLED, true),
            wolMac = prefs.getString(KEY_WOL_MAC, "") ?: "",
            wolBroadcast = prefs.getString(KEY_WOL_BROADCAST, "") ?: "",
            wolPort = prefs.getInt(KEY_WOL_PORT, 9),
            wolAutoWait = prefs.getBoolean(KEY_WOL_AUTOWAIT, true),
            sshHostFollowWeb = prefs.getBoolean(KEY_SSH_FOLLOW_WEB, true),
            sshHost = prefs.getString(KEY_SSH_HOST, "192.168.2.13") ?: "192.168.2.13",
            sshPort = prefs.getInt(KEY_SSH_PORT, 22),
            sshUser = prefs.getString(KEY_SSH_USER, "") ?: "",
            sshAuth = if (prefs.getString(KEY_SSH_AUTH, null) == SshAuth.PRIVATE_KEY.name)
                SshAuth.PRIVATE_KEY else SshAuth.PASSWORD,
            sshPassword = prefs.getString(KEY_SSH_PASSWORD, "") ?: "",
            sshPrivateKey = prefs.getString(KEY_SSH_KEY, "") ?: "",
            sshKeyPassphrase = prefs.getString(KEY_SSH_KEY_PASS, "") ?: "",
            suspendCommand = prefs.getString(KEY_SSH_CMD, d.suspendCommand) ?: d.suspendCommand
        )
    }

    private fun save(c: AppConfig) {
        prefs.edit()
            .putString(KEY_WEB_URL, c.webUrl)
            .putString(KEY_CUTOUT_MODE, c.cutoutMode.name)
            .putBoolean(KEY_KEEP_SCREEN_ON, c.keepScreenOn)
            .putInt(KEY_PILL_SIZE, c.pillSizeDp)
            .putBoolean(KEY_WOL_ENABLED, c.wolEnabled)
            .putString(KEY_WOL_MAC, c.wolMac)
            .putString(KEY_WOL_BROADCAST, c.wolBroadcast)
            .putInt(KEY_WOL_PORT, c.wolPort)
            .putBoolean(KEY_WOL_AUTOWAIT, c.wolAutoWait)
            .putBoolean(KEY_SSH_FOLLOW_WEB, c.sshHostFollowWeb)
            .putString(KEY_SSH_HOST, c.sshHost)
            .putInt(KEY_SSH_PORT, c.sshPort)
            .putString(KEY_SSH_USER, c.sshUser)
            .putString(KEY_SSH_AUTH, c.sshAuth.name)
            .putString(KEY_SSH_PASSWORD, c.sshPassword)
            .putString(KEY_SSH_KEY, c.sshPrivateKey)
            .putString(KEY_SSH_KEY_PASS, c.sshKeyPassphrase)
            .putString(KEY_SSH_CMD, c.suspendCommand)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pi_remote_prefs"
        private const val KEY_WEB_URL = "web_url"
        private const val KEY_CUTOUT_MODE = "cutout_mode"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_PILL_SIZE = "pill_size_dp"
        private const val KEY_WOL_ENABLED = "wol_enabled"
        private const val KEY_WOL_MAC = "wol_mac"
        private const val KEY_WOL_BROADCAST = "wol_broadcast"
        private const val KEY_WOL_PORT = "wol_port"
        private const val KEY_WOL_AUTOWAIT = "wol_autowait"
        private const val KEY_SSH_FOLLOW_WEB = "ssh_follow_web"
        private const val KEY_SSH_HOST = "ssh_host"
        private const val KEY_SSH_PORT = "ssh_port"
        private const val KEY_SSH_USER = "ssh_user"
        private const val KEY_SSH_AUTH = "ssh_auth"
        private const val KEY_SSH_PASSWORD = "ssh_password"
        private const val KEY_SSH_KEY = "ssh_key"
        private const val KEY_SSH_KEY_PASS = "ssh_key_pass"
        private const val KEY_SSH_CMD = "ssh_cmd"
        private const val KEY_PILL_EDGE_RIGHT = "pill_edge_right"
        private const val KEY_PILL_Y_FRAC = "pill_y_frac"
    }
}
