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

    private fun load(): AppConfig {
        // 配置版本变化时重置为新版默认值（用户已预配置的主机/MAC/SSH）
        if (prefs.getInt(KEY_VERSION, 0) != PREFS_VERSION) {
            prefs.edit().clear().putInt(KEY_VERSION, PREFS_VERSION).apply()
        }
        val d = AppConfig()
        return AppConfig(
            hostIp = prefs.getString(KEY_HOST_IP, d.hostIp) ?: d.hostIp,
            probePort = prefs.getInt(KEY_PROBE_PORT, d.probePort),
            cutoutMode = CutoutMode.fromName(prefs.getString(KEY_CUTOUT_MODE, null)),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            wolMac = prefs.getString(KEY_WOL_MAC, d.wolMac) ?: d.wolMac,
            wolBroadcast = prefs.getString(KEY_WOL_BROADCAST, "") ?: "",
            wolPort = prefs.getInt(KEY_WOL_PORT, 9),
            wolAutoWait = prefs.getBoolean(KEY_WOL_AUTOWAIT, true),
            sshHost = prefs.getString(KEY_SSH_HOST, "") ?: "",
            sshPort = prefs.getInt(KEY_SSH_PORT, 22),
            sshUser = prefs.getString(KEY_SSH_USER, d.sshUser) ?: d.sshUser,
            sshAuth = if (prefs.getString(KEY_SSH_AUTH, null) == SshAuth.PRIVATE_KEY.name)
                SshAuth.PRIVATE_KEY else SshAuth.PASSWORD,
            sshPassword = prefs.getString(KEY_SSH_PASSWORD, d.sshPassword) ?: d.sshPassword,
            sshPrivateKey = prefs.getString(KEY_SSH_KEY, "") ?: "",
            sshKeyPassphrase = prefs.getString(KEY_SSH_KEY_PASS, "") ?: "",
            suspendCommand = prefs.getString(KEY_SSH_CMD, d.suspendCommand) ?: d.suspendCommand
        )
    }

    private fun save(c: AppConfig) {
        prefs.edit()
            .putString(KEY_HOST_IP, c.hostIp)
            .putInt(KEY_PROBE_PORT, c.probePort)
            .putString(KEY_CUTOUT_MODE, c.cutoutMode.name)
            .putBoolean(KEY_KEEP_SCREEN_ON, c.keepScreenOn)
            .putString(KEY_WOL_MAC, c.wolMac)
            .putString(KEY_WOL_BROADCAST, c.wolBroadcast)
            .putInt(KEY_WOL_PORT, c.wolPort)
            .putBoolean(KEY_WOL_AUTOWAIT, c.wolAutoWait)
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
        private const val PREFS_VERSION = 2
        private const val KEY_VERSION = "prefs_version"
        private const val PREFS_NAME = "pi_remote_prefs"
        private const val KEY_HOST_IP = "host_ip"
        private const val KEY_PROBE_PORT = "probe_port"
        private const val KEY_CUTOUT_MODE = "cutout_mode"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_WOL_MAC = "wol_mac"
        private const val KEY_WOL_BROADCAST = "wol_broadcast"
        private const val KEY_WOL_PORT = "wol_port"
        private const val KEY_WOL_AUTOWAIT = "wol_autowait"
        private const val KEY_SSH_HOST = "ssh_host"
        private const val KEY_SSH_PORT = "ssh_port"
        private const val KEY_SSH_USER = "ssh_user"
        private const val KEY_SSH_AUTH = "ssh_auth"
        private const val KEY_SSH_PASSWORD = "ssh_password"
        private const val KEY_SSH_KEY = "ssh_key"
        private const val KEY_SSH_KEY_PASS = "ssh_key_pass"
        private const val KEY_SSH_CMD = "ssh_cmd"
    }
}
