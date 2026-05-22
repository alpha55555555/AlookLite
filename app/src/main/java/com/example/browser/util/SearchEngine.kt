package com.example.browser.util

enum class SearchEngine(val engineName: String, val queryUrl: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    BING("Bing", "https://www.bing.com/search?q="),
    BAIDU("Baidu", "https://www.baidu.com/s?wd=");

    companion object {
        var current: SearchEngine = GOOGLE
    }
}
