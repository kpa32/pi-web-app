package com.kpa.piremote.ui

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult

/**
 * WebView 引擎封装：
 * - 完整 JS / DOM Storage / 数据库 / 混合内容（支持内网 http 与 WebSocket）
 * - onShowFileChooser：系统文件选择器上传
 * - DownloadListener：系统 DownloadManager 下载
 */
class WebEngine(activity: Activity) {

    val webView: WebView

    var onPageReady: (() -> Unit)? = null
    var onPageError: ((String) -> Unit)? = null
    var onProgress: ((Int) -> Unit)? = null

    init {
        webView = WebView(activity).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewport = true
                loadWithOverviewMode = true
                cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = false
                builtInZoomControls = false
            }
            isNestedScrollingEnabled = true

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    onProgress?.invoke(100)
                    onPageReady?.invoke()
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    // 只看主框架错误（子资源失败不代表主机离线）
                    if (request?.isForMainFrame == true) {
                        onProgress?.invoke(0)
                        onPageError?.invoke(error?.description?.toString() ?: "unknown error")
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    onProgress?.invoke(newProgress)
                }

                override fun onShowFileChooser(
                    view: WebView?,
                    callback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (callback == null) return false
                    FileChooserRouter.pending = callback
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_MULTIPLE_CHOICE)
                        type = "*/*"
                    }
                    val launched = FileChooserRouter.launcher?.launch(intent) ?: false
                    if (!launched) {
                        FileChooserRouter.pending?.onReceiveValue(arrayOf())
                        FileChooserRouter.pending = null
                    }
                    return true
                }

                override fun onCancelShowFileChooser() {
                    FileChooserRouter.pending?.onReceiveValue(arrayOf())
                    FileChooserRouter.pending = null
                }
            }

            downloadListener =
                { url, userAgent, contentDisposition, _, _ ->
                    enqueueDownload(url, userAgent, contentDisposition)
                }
        }
    }

    fun load(url: String) {
        webView.loadUrl(url)
    }

    fun reload() {
        webView.reload()
    }

    fun goBack(): Boolean = if (webView.canGoBack()) {
        webView.goBack(); true
    } else false

    fun goForward(): Boolean = if (webView.canGoForward()) {
        webView.goForward(); true
    } else false

    fun canGoBack(): Boolean = webView.canGoBack()

    fun canGoForward(): Boolean = webView.canGoForward()

    fun destroy() {
        webView.destroy()
    }

    // ── 下载 ─────────────────────────────────────────────────────
    private fun enqueueDownload(url: String, userAgent: String, contentDisposition: String) {
        try {
            val dm = activity.getSystemService(Activity.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url))
            if (userAgent.isNotBlank()) request.addRequestHeader("User-Agent", userAgent)
            val fileName = extractFileName(contentDisposition, url)
            request.setTitle(fileName)
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            } else {
                @Suppress("DEPRECATION")
                request.setDestinationInExternalStorageDir(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    fileName
                )
            }
            dm.enqueue(request)
        } catch (_: Exception) {
            // 下载失败不干扰主流程
        }
    }

    private fun extractFileName(contentDisposition: String, url: String): String {
        val fromHeader = Regex("filename\\*?=(?:UTF-8''|\"?)([^\";]+)", RegexOption.IGNORE_CASE)
            .find(contentDisposition)?.groupValues?.get(1)
        val raw = fromHeader ?: URLUtil.guessFileName(url, contentDisposition, null)
        val name = raw.trim { it == '"' }.substringAfterLast('/').trim()
        return name.ifBlank { "download" }
    }
}

/** 文件选择器桥：WebView 回调 ↔ ActivityResultLauncher */
object FileChooserRouter {

    /** 由 Compose 层注入（rememberLauncherForActivityResult 创建后） */
    var launcher: ((Intent) -> Boolean)? = null

    var pending: ValueCallback<Array<Uri>>? = null

    fun handleResult(result: ActivityResult) {
        val callback = pending ?: return
        pending = null
        val uris = mutableListOf<Uri>()
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) uris += clip.getItemAt(i).uri
            } else {
                data.data?.let { uris += it }
            }
        }
        callback.onReceiveValue(uris.toTypedArray())
    }

    fun cancel() {
        pending?.onReceiveValue(arrayOf())
        pending = null
    }
}
