package com.kpa.piremote

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.kpa.piremote.config.AppConfigRepository
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PiRemoteApp : Application() {

    lateinit var configRepo: AppConfigRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configRepo = AppConfigRepository(this)
        installCrashReporter()
    }

    /**
     * 全局崩溃捕获：
     * 1. 完整堆栈写入应用目录 pi_remote_crash.log
     * 2. 同步 POST 到局域网控制机 http://<主机>:18321/crash（2.5s 超时），便于远程诊断
     * 3. 按系统默认行为结束进程
     */
    private fun installCrashReporter() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            val trace = e.stackTraceToString()

            try {
                val f = File(filesDir, "pi_remote_crash.log")
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                f.appendText("\n=== $ts thread=${thread.name} ===\n$trace\n")
            } catch (_: Exception) {
            }

            try {
                val host = try {
                    configRepo.current().host
                } catch (_: Exception) {
                    ""
                }.ifBlank { "192.168.2.13" }
                postCrash("http://$host:18321/crash", "thread=${thread.name}\n$trace")
            } catch (_: Exception) {
            }

            try {
                Handler(Looper.getMainLooper()).post {
                    try {
                        Toast.makeText(this, "PiRemote 崩溃，详情已上报到控制机", Toast.LENGTH_LONG)
                            .show()
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }

            defaultHandler?.uncaughtException(thread, e)
        }
    }

    private fun postCrash(url: String, body: String) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 2500
        conn.readTimeout = 2500
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
        conn.doOutput = true
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }
}
