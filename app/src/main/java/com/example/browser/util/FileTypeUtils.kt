package com.example.browser.util

import com.example.browser.R

object FileTypeUtils {
    fun getFileTypeIcon(mimeType: String): Int {
        return when {
            mimeType.startsWith("video/") || mimeType.contains("mpegURL") || mimeType.contains("m3u8")
                -> R.drawable.ic_video
            mimeType.startsWith("audio/") -> R.drawable.ic_audio
            else -> R.drawable.ic_public
        }
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 0 -> "Unknown"
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
            else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
