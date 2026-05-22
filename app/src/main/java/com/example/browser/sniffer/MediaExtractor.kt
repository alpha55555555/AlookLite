package com.example.browser.sniffer

import android.webkit.WebView
import org.json.JSONArray

object MediaExtractor {

    private const val EXTRACT_MEDIA_JS = """
    (function() {
        var results = [];
        document.querySelectorAll('video').forEach(function(v) {
            if (v.src) results.push({url: v.src, type: 'video/mp4'});
            if (v.currentSrc) results.push({url: v.currentSrc, type: 'video/mp4'});
            v.querySelectorAll('source').forEach(function(s) {
                if (s.src) results.push({url: s.src, type: s.type || 'video/mp4'});
            });
        });
        document.querySelectorAll('audio').forEach(function(a) {
            if (a.src) results.push({url: a.src, type: 'audio/mpeg'});
            if (a.currentSrc) results.push({url: a.currentSrc, type: 'audio/mpeg'});
            a.querySelectorAll('source').forEach(function(s) {
                if (s.src) results.push({url: s.src, type: s.type || 'audio/mpeg'});
            });
        });
        document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]').forEach(function(m) {
            if (m.content) results.push({url: m.content, type: 'video/mp4'});
        });
        return JSON.stringify(results);
    })()
    """

    fun extractMediaFromPage(webView: WebView) {
        webView.evaluateJavascript(EXTRACT_MEDIA_JS) { result ->
            try {
                val cleaned = result?.trim()?.removeSurrounding("\"")
                    ?.replace("\\\"", "\"")?.replace("\\\\", "\\")
                if (cleaned.isNullOrBlank() || cleaned == "null") return@evaluateJavascript
                val jsonArray = JSONArray(cleaned)
                val urls = mutableListOf<Pair<String, String>>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val url = obj.getString("url")
                    val type = obj.optString("type", "video/*")
                    if (url.isNotBlank()) {
                        urls.add(url to type)
                    }
                }
                ResourceSniffer.addFromJsExtraction(urls)
            } catch (_: Exception) {
                // JSON parsing failed, ignore
            }
        }
    }
}
