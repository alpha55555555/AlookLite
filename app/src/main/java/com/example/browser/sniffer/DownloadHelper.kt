package com.example.browser.sniffer

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
import android.widget.Toast
import com.example.browser.db.BrowserDatabase
import com.example.browser.model.DetectedMedia
import com.example.browser.model.DownloadRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

object DownloadHelper {

    private const val TAG = "AlookLite.Download"

    fun downloadMedia(
        context: Context,
        media: DetectedMedia,
        webView: WebView? = null
    ) {
        val url = media.url
        Log.d(TAG, "downloadMedia called: url=$url, mimeType=${media.mimeType}")

        if (url.startsWith("blob:")) {
            downloadBlobUrl(context, media, webView)
        } else if (url.endsWith(".m3u8", ignoreCase = true)) {
            Toast.makeText(context, "M3U8 playlist cannot be downloaded directly.", Toast.LENGTH_LONG).show()
        } else {
            downloadDirectUrl(context, media, webView)
        }
    }

    private fun downloadBlobUrl(context: Context, media: DetectedMedia, webView: WebView?) {
        if (webView == null) {
            Toast.makeText(context, "Cannot download blob URL without WebView", Toast.LENGTH_SHORT).show()
            return
        }

        val fileName = buildFileName(media, webView)
        Log.d(TAG, "Downloading blob URL via JS: ${media.url}")

        val js = """
        (function() {
            try {
                var xhr = new XMLHttpRequest();
                xhr.open('GET', '${media.url}', true);
                xhr.responseType = 'blob';
                xhr.onload = function() {
                    if (xhr.status === 200) {
                        var blob = xhr.response;
                        var url = URL.createObjectURL(blob);
                        var a = document.createElement('a');
                        a.href = url;
                        a.download = '$fileName';
                        document.body.appendChild(a);
                        a.click();
                        document.body.removeChild(a);
                        URL.revokeObjectURL(url);
                        window.AlookBlobResult = 'success:' + blob.size;
                    } else {
                        window.AlookBlobResult = 'error:http_' + xhr.status;
                    }
                };
                xhr.onerror = function() { window.AlookBlobResult = 'error:network'; };
                xhr.send();
                return 'downloading';
            } catch(e) { return 'error:' + e.message; }
        })()
        """.trimIndent()

        webView.evaluateJavascript(js) { result ->
            Log.d(TAG, "Blob download JS result: $result")
        }

        Handler(Looper.getMainLooper()).postDelayed({
            try {
                webView.evaluateJavascript("window.AlookBlobResult") { result ->
                    val cleaned = result?.trim()?.removeSurrounding("\"")
                    Log.d(TAG, "Blob download final result: $cleaned")
                    if (cleaned != null && cleaned.startsWith("success:")) {
                        Toast.makeText(context, "Download started: $fileName", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Blob download failed", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking blob result", e)
            }
        }, 5000)
    }

    /**
     * Build file name: prefer video title from WebView, fall back to URL-based name.
     */
    private fun buildFileName(media: DetectedMedia, webView: WebView?): String {
        val title = if (webView != null) {
            try { webView.title } catch (_: Exception) { null }
        } else null

        val ext = getExtensionFromMime(media.mimeType) ?: getExtensionFromUrl(media.url)
        val baseName = if (!title.isNullOrBlank() && title.length > 1) {
            sanitizeFileName(title)
        } else {
            sanitizeFileName(media.fileName)
        }

        return if (ext != null && !baseName.endsWith(".$ext", ignoreCase = true)) {
            "$baseName.$ext"
        } else {
            baseName.ifEmpty { "download_${System.currentTimeMillis()}" }
        }
    }

    private fun getExtensionFromMime(mimeType: String): String? {
        return when {
            mimeType.contains("mp4") -> "mp4"
            mimeType.contains("webm") -> "webm"
            mimeType.contains("mpegURL") || mimeType.contains("m3u8") -> "m3u8"
            mimeType.contains("flv") -> "flv"
            mimeType.contains("mp2t") || mimeType.contains("octet-stream") -> "ts"
            mimeType.contains("avi") -> "avi"
            mimeType.contains("quicktime") -> "mov"
            mimeType.contains("3gpp") -> "3gp"
            mimeType.contains("mkv") || mimeType.contains("matroska") -> "mkv"
            mimeType.contains("mp3") || mimeType.contains("mpeg") -> "mp3"
            mimeType.contains("aac") -> "aac"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("wav") -> "wav"
            mimeType.contains("flac") -> "flac"
            mimeType.contains("m4a") -> "m4a"
            else -> null
        }
    }

    private fun getExtensionFromUrl(url: String): String? {
        val path = url.substringBefore("?").substringBefore("#")
        val dotIndex = path.lastIndexOf('.')
        if (dotIndex >= 0 && dotIndex < path.length - 1) {
            val ext = path.substring(dotIndex + 1)
            if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) return ext.lowercase()
        }
        return null
    }

    private fun downloadDirectUrl(context: Context, media: DetectedMedia, webView: WebView?) {
        val fileName = buildFileName(media, webView)
        val downloadUrl = media.url

        // Capture referer on main thread (WebView must not be accessed from background)
        val refererUrl = if (webView != null) {
            try { webView.url } catch (_: Exception) { null }
        } else null

        Log.d(TAG, "Using direct HttpURLConnection for: $downloadUrl")
        Log.d(TAG, "File name: $fileName")

        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, "Download started: $fileName", Toast.LENGTH_SHORT).show()
        }

        CoroutineScope(Dispatchers.IO).launch {
            var connection: HttpURLConnection? = null
            var downloadRecord: DownloadRecord? = null
            try {
                val dao = BrowserDatabase.getDatabase(context).downloadRecordDao()
                val record = DownloadRecord(
                    url = downloadUrl,
                    fileName = fileName,
                    mimeType = media.mimeType,
                    fileSize = -1L,
                    downloadManagerId = -1,
                    status = DownloadRecord.STATUS_RUNNING,
                    progress = 0
                )
                dao.insert(record)
                downloadRecord = record

                val conn = URL(downloadUrl).openConnection() as HttpURLConnection
                connection = conn
                conn.requestMethod = "GET"
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 12; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")

                val cookies = CookieManager.getInstance().getCookie(downloadUrl)
                if (!cookies.isNullOrEmpty()) {
                    conn.setRequestProperty("Cookie", cookies)
                    Log.d(TAG, "Added cookies for direct download")
                }

                if (!refererUrl.isNullOrBlank()) {
                    conn.setRequestProperty("Referer", refererUrl)
                    Log.d(TAG, "Added referer: $refererUrl")
                }

                conn.connect()
                val responseCode = conn.responseCode
                Log.d(TAG, "Direct download response code: $responseCode")

                if (responseCode != 200) {
                    throw Exception("HTTP $responseCode")
                }

                val contentLength = conn.contentLength.toLong()
                Log.d(TAG, "Content length: $contentLength")

                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val alookDir = File(downloadsDir, "AlookLite")
                if (!alookDir.exists()) alookDir.mkdirs()
                val outputFile = File(alookDir, fileName)

                conn.inputStream.use { input ->
                    FileOutputStream(outputFile).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var totalRead = 0L
                        var lastProgressUpdate = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalRead += bytesRead

                            val now = System.currentTimeMillis()
                            if (now - lastProgressUpdate > 500 && contentLength > 0) {
                                val progress = ((totalRead * 100) / contentLength).toInt()
                                try {
                                    dao.updateProgress(record.id, DownloadRecord.STATUS_RUNNING, progress)
                                } catch (_: Exception) {}
                                lastProgressUpdate = now
                            }
                        }
                    }
                }

                val fileSize = outputFile.length()
                Log.d(TAG, "Download complete: ${outputFile.absolutePath}, size=$fileSize")
                try {
                    dao.updateCompleted(
                        record.id,
                        DownloadRecord.STATUS_COMPLETED,
                        outputFile.absolutePath,
                        System.currentTimeMillis(),
                        fileSize
                    )
                } catch (_: Exception) {}

                MediaScannerConnection.scanFile(context, arrayOf(outputFile.absolutePath), arrayOf(media.mimeType), null)

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "Download complete: $fileName", Toast.LENGTH_SHORT).show()
                }

            } catch (e: Exception) {
                Log.e(TAG, "Direct download failed: ${e.message}", e)
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
                if (downloadRecord != null) {
                    try {
                        val dao = BrowserDatabase.getDatabase(context).downloadRecordDao()
                        dao.updateProgress(downloadRecord.id, DownloadRecord.STATUS_FAILED, 0)
                    } catch (_: Exception) {}
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun sanitizeFileName(name: String): String {
        val sanitized = ILLEGAL_CHARS.matcher(name).replaceAll("_").trim()
        return sanitized.ifEmpty { "download_${System.currentTimeMillis()}" }
    }

    private val ILLEGAL_CHARS = Pattern.compile("[\\\\/:*?\"<>|]")
}
