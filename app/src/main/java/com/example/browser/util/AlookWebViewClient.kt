package com.example.browser.util

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.Fragment
import com.example.browser.manager.TabManager
import com.example.browser.sniffer.MediaExtractor
import com.example.browser.sniffer.ResourceSniffer

class AlookWebViewClient(
    private val fragment: Fragment
) : WebViewClient() {

    interface WebViewCallbacks {
        fun onPageStarted(url: String)
        fun onPageFinished(url: String)
        fun onProgressChanged(progress: Int)
    }

    private var callbacks: WebViewCallbacks? = null

    fun setCallbacks(cbs: WebViewCallbacks) {
        callbacks = cbs
    }

    fun clearCallbacks() {
        callbacks = null
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()

        // Resolve short links (v.douyin.com, etc.) to final web URL before loading
        if (url.contains("v.douyin.com") || url.contains("v.iesdouyin.com")) {
            Thread {
                try {
                    val finalUrl = resolveRedirect(url)
                    Log.d("AlookLite", "Resolved Douyin short link: $url -> $finalUrl")
                    Handler(Looper.getMainLooper()).post {
                        view.loadUrl(finalUrl)
                    }
                } catch (e: Exception) {
                    Log.e("AlookLite", "Failed to resolve Douyin short link", e)
                    Handler(Looper.getMainLooper()).post {
                        view.loadUrl(url)
                    }
                }
            }.start()
            return true
        }

        // Allow http/https to load in WebView
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return false
        }

        // Block intent:// scheme (used by video sites to open their native apps)
        if (url.startsWith("intent://")) {
            return true
        }

        // Block market:// and other app store schemes
        if (url.startsWith("market://") || url.startsWith("baiduboxapp://")) {
            return true
        }

        // Handle common Chinese app deep link schemes by converting to web URLs
        val scheme = request.url.scheme ?: ""
        when (scheme) {
            "snssdk1128", "snssdk1112", "aweme", "douyin" -> {
                val webUrl = convertDouyinToWebUrl(url)
                if (webUrl != null) {
                    Log.d("AlookLite", "Converting Douyin deep link to web: $webUrl")
                    view.loadUrl(webUrl)
                } else {
                    Log.d("AlookLite", "Blocking Douyin deep link (no video ID): $url")
                }
                return true
            }
            "bilibili" -> {
                val webUrl = convertBilibiliToWebUrl(url)
                if (webUrl != null) {
                    view.loadUrl(webUrl)
                }
                return true
            }
            "weixin", "alipays", "taobao", "tbopen", "tmall", "baiduboxapp" -> {
                return true
            }
        }

        // Allow tel:, mailto:, sms: to open in system apps
        if (url.startsWith("tel:") || url.startsWith("mailto:") || url.startsWith("sms:")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, request.url)
                fragment.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
            }
            return true
        }

        // Block everything else
        return true
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        callbacks?.onPageStarted(url ?: "")
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        val finalUrl = url ?: ""
        val title = view.title ?: UrlUtils.extractDomain(finalUrl)
        TabManager.updateCurrentTab(title = title, url = finalUrl)
        callbacks?.onPageFinished(finalUrl)

        // For Douyin pages, inject JS to prevent app redirect and show web content
        if (finalUrl.contains("douyin.com") || finalUrl.contains("iesdouyin.com")) {
            injectDouyinAntiRedirect(view)
        }

        // Extract media from page DOM after load
        MediaExtractor.extractMediaFromPage(view)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
        super.onReceivedError(view, request, error)
        Log.e("AlookLite", "Web error: ${request.url} -> ${error.description}")
        val url = request.url.toString()
        // If loading a Douyin short link failed, try the web version directly
        if (url.contains("v.douyin.com") || url.contains("douyin.com")) {
            Log.d("AlookLite", "Douyin page error, retrying with web User-Agent injection")
            val js = """
            (function() {
                // Remove any app-open redirects
                var meta = document.querySelector('meta[http-equiv="refresh"]');
                if (meta) meta.remove();
            })()
            """.trimIndent()
            Handler(Looper.getMainLooper()).postDelayed({
                view.evaluateJavascript(js, null)
            }, 500)
        }
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        AlertDialog.Builder(fragment.requireContext())
            .setTitle("Security Warning")
            .setMessage("SSL error for ${error.url ?: "this site"}. Proceed anyway?")
            .setPositiveButton("Proceed") { _, _ -> handler.proceed() }
            .setNegativeButton("Cancel") { _, _ -> handler.cancel() }
            .show()
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
        ResourceSniffer.onRequestIntercepted(request)
        return null
    }

    /**
     * Follow HTTP redirects and return the final URL.
     * Used to resolve short links (e.g., v.douyin.com) to their actual destination.
     */
    private fun resolveRedirect(url: String, maxRedirects: Int = 10): String {
        var currentUrl = url
        for (i in 0 until maxRedirects) {
            val connection = java.net.URL(currentUrl).openConnection() as java.net.HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 12; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            try {
                connection.connect()
                val responseCode = connection.responseCode
                if (responseCode in 300..399) {
                    val location = connection.getHeaderField("Location") ?: break
                    currentUrl = location
                    if (currentUrl.startsWith("/")) {
                        val uri = java.net.URL(url)
                        currentUrl = "${uri.protocol}://${uri.host}$currentUrl"
                    }
                    // If the redirect target is an app scheme, convert to web URL
                    if (currentUrl.startsWith("snssdk") || currentUrl.startsWith("aweme") || currentUrl.startsWith("douyin://")) {
                        val webUrl = convertDouyinToWebUrl(currentUrl)
                        if (webUrl != null) return webUrl
                        break
                    }
                } else {
                    break
                }
            } finally {
                connection.disconnect()
            }
        }
        return currentUrl
    }

    /**
     * Convert Douyin app deep link to web URL.
     * e.g. snssdk1128://video/7123456789012345678 -> https://www.douyin.com/video/7123456789012345678
     */
    private fun convertDouyinToWebUrl(deepLink: String): String? {
        val uri = Uri.parse(deepLink)
        val path = uri.path ?: ""
        // Extract the content ID after /video/ or /note/
        val videoMatch = Regex("/video/(\\d+)").find(path)
        if (videoMatch != null) {
            return "https://www.douyin.com/video/${videoMatch.groupValues[1]}"
        }
        val noteMatch = Regex("/note/(\\d+)").find(path)
        if (noteMatch != null) {
            return "https://www.douyin.com/note/${noteMatch.groupValues[1]}"
        }
        // Cannot extract content ID, return null (block silently instead of redirecting)
        return null
    }

    /**
     * Convert Bilibili app deep link to web URL.
     */
    private fun convertBilibiliToWebUrl(deepLink: String): String? {
        val uri = Uri.parse(deepLink)
        val path = uri.path ?: ""
        val videoMatch = Regex("/video/(BV[a-zA-Z0-9]+)").find(path)
        if (videoMatch != null) {
            return "https://www.bilibili.com/video/${videoMatch.groupValues[1]}"
        }
        val avMatch = Regex("/video/av(\\d+)").find(path)
        if (avMatch != null) {
            return "https://www.bilibili.com/video/av${avMatch.groupValues[1]}"
        }
        return null
    }

    /**
     * Inject JavaScript to prevent Douyin from redirecting to the native app.
     */
    private fun injectDouyinAntiRedirect(webView: WebView) {
        val js = """
        (function() {
            // Override window.location setter to block app scheme redirects
            var originalLocation = window.location;
            try {
                Object.defineProperty(window, 'location', {
                    set: function(url) {
                        if (url && !url.startsWith('snssdk') && !url.startsWith('aweme') && !url.startsWith('intent://')) {
                            originalLocation.href = url;
                        }
                    },
                    get: function() { return originalLocation; }
                });
            } catch(e) {}

            // Remove meta refresh redirects to app
            var metas = document.querySelectorAll('meta[http-equiv="refresh"]');
            metas.forEach(function(m) { m.remove(); });

            // Block calls to open app via custom schemes
            if (window.__wx_environment) delete window.__wx_environment;
        })()
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }
}
