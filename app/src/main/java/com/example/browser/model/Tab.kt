package com.example.browser.model

import android.os.Bundle
import java.util.UUID

data class Tab(
    val id: String = UUID.randomUUID().toString(),
    var title: String = "New tab",
    var url: String = "",
    var faviconUrl: String? = null,
    var webViewState: Bundle? = null,
    var lastAccessedTime: Long = System.currentTimeMillis()
)
