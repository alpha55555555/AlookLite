package com.example.browser.util

import android.webkit.WebChromeClient
import android.webkit.WebView

class AlookWebChromeClient(
    private val onProgress: (Int) -> Unit,
    private val onTitleChanged: (String) -> Unit
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onProgress(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        title?.let { onTitleChanged(it) }
    }
}
