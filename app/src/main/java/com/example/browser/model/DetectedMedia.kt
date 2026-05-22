package com.example.browser.model

data class DetectedMedia(
    val url: String,
    val mimeType: String,
    val fileSize: Long = -1L,
    val fileName: String = url.substringAfterLast("/").substringBefore("?"),
    val timestamp: Long = System.currentTimeMillis()
)
