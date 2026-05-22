package com.example.browser.sniffer

import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import com.example.browser.model.DetectedMedia
import com.example.browser.util.UrlUtils
import java.util.Collections

object ResourceSniffer {

    private val detectedMedia = Collections.synchronizedList(mutableListOf<DetectedMedia>())

    var onMediaDetected: ((List<DetectedMedia>) -> Unit)? = null

    var detectedCount: Int = 0
        private set

    private val VIDEO_EXTENSIONS = listOf(
        ".mp4", ".webm", ".mkv", ".m3u8", ".flv", ".ts",
        ".avi", ".mov", ".wmv", ".3gp", ".f4v"
    )

    private val AUDIO_EXTENSIONS = listOf(
        ".mp3", ".aac", ".ogg", ".wav", ".flac", ".m4a", ".wma", ".opus"
    )

    private val NON_MEDIA_EXTENSIONS = listOf(
        ".js", ".css", ".woff", ".woff2", ".ttf", ".png",
        ".jpg", ".jpeg", ".gif", ".svg", ".ico", ".html", ".htm",
        ".json", ".xml", ".woff1", ".eot", ".map", ".php"
    )

    // CDN domains commonly hosting video content
    private val VIDEO_CDN_HOSTS = listOf(
        ".cdn.", "cdn.", "cdn-", "video", "media", "stream",
        "vod", "playback", ".cloudfront.net", ".akamaihd.net",
        ".akamaized.net", "googlevideo.com", ".c.youtube.com",
        "vimeo.com", "dailymotion.com", ".m3u8"
    )

    fun clear() {
        detectedMedia.clear()
        detectedCount = 0
        Handler(Looper.getMainLooper()).post {
            onMediaDetected?.invoke(emptyList())
        }
    }

    fun getDetectedMedia(): List<DetectedMedia> {
        return detectedMedia.distinctBy { it.url }
    }

    fun onRequestIntercepted(request: WebResourceRequest) {
        val url = request.url.toString()

        if (url.startsWith("data:") || url.startsWith("blob:") || url.length < 20) return
        if (isNonMediaResource(url)) return

        // Check URL extension (match at end of path only, not in middle of string)
        val path = url.substringBefore("?").substringBefore("#")
        val lowerPath = path.lowercase()

        for (ext in VIDEO_EXTENSIONS) {
            if (lowerPath.endsWith(ext)) {
                addDetectedMedia(url, inferMimeType(ext))
                return
            }
        }

        for (ext in AUDIO_EXTENSIONS) {
            if (lowerPath.endsWith(ext)) {
                addDetectedMedia(url, inferMimeType(ext))
                return
            }
        }

        // Check MIME type from request headers
        val accept = request.requestHeaders["Accept"]
            ?: request.requestHeaders["accept"]
        if (accept != null) {
            if (accept.contains("video/", ignoreCase = true) ||
                accept.contains("audio/", ignoreCase = true) ||
                accept.contains("mpegURL", ignoreCase = true) ||
                accept.contains("dash+xml", ignoreCase = true) ||
                accept.contains("octet-stream", ignoreCase = true)
            ) {
                // Only add if URL looks like a media file (has extension or CDN host)
                if (hasMediaExtension(lowerPath) || isCdnUrl(url)) {
                    addDetectedMedia(url, accept.split(",").first().trim())
                    return
                }
            }
        }
    }

    fun addFromJsExtraction(urls: List<Pair<String, String>>) {
        urls.forEach { (url, mimeType) ->
            addDetectedMedia(url, mimeType)
        }
    }

    private fun addDetectedMedia(url: String, mimeType: String) {
        if (detectedMedia.none { it.url == url }) {
            val media = DetectedMedia(
                url = url,
                mimeType = mimeType,
                fileName = UrlUtils.extractFileName(url)
            )
            detectedMedia.add(media)
            detectedCount = detectedMedia.size
            Handler(Looper.getMainLooper()).post {
                onMediaDetected?.invoke(getDetectedMedia())
            }
        }
    }

    private fun isNonMediaResource(url: String): Boolean {
        val path = url.substringBefore("?").substringBefore("#").lowercase()
        return NON_MEDIA_EXTENSIONS.any { path.endsWith(it) }
    }

    private fun hasMediaExtension(lowerPath: String): Boolean {
        return VIDEO_EXTENSIONS.any { lowerPath.endsWith(it) } ||
            AUDIO_EXTENSIONS.any { lowerPath.endsWith(it) }
    }

    private fun isCdnUrl(url: String): Boolean {
        val lowerUrl = url.lowercase()
        return VIDEO_CDN_HOSTS.any { lowerUrl.contains(it) }
    }

    private fun inferMimeType(extension: String): String {
        return when (extension.lowercase()) {
            ".mp4" -> "video/mp4"
            ".webm" -> "video/webm"
            ".m3u8" -> "application/x-mpegURL"
            ".flv" -> "video/x-flv"
            ".ts" -> "video/mp2t"
            ".avi" -> "video/x-msvideo"
            ".mov" -> "video/quicktime"
            ".3gp" -> "video/3gpp"
            ".wmv" -> "video/x-ms-wmv"
            ".mkv" -> "video/x-matroska"
            ".f4v" -> "video/mp4"
            ".mp3" -> "audio/mpeg"
            ".aac" -> "audio/aac"
            ".m4a" -> "audio/mp4"
            ".ogg" -> "audio/ogg"
            ".wav" -> "audio/wav"
            ".flac" -> "audio/flac"
            ".wma" -> "audio/x-ms-wma"
            ".opus" -> "audio/opus"
            else -> "video/*"
        }
    }
}
