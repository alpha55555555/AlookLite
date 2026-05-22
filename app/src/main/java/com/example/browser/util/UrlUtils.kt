package com.example.browser.util

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.net.URLEncoder

object UrlUtils {
    private val URL_PATTERN = Regex(
        "^(https?://|www\\.)[\\w\\-]+(\\.[\\w\\-]+)+.*$",
        RegexOption.IGNORE_CASE
    )

    private val DOMAIN_PATTERN = Regex(
        "^[\\w\\-]+(\\.[\\w\\-]+)+.*$",
        RegexOption.IGNORE_CASE
    )

    fun isUrl(input: String): Boolean {
        val trimmed = input.trim()
        // Must not contain spaces or Chinese characters to be treated as a URL
        if (trimmed.contains(" ")) return false
        return URL_PATTERN.matches(trimmed) || DOMAIN_PATTERN.matches(trimmed)
    }

    fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun toSearchQuery(input: String): String {
        return SearchEngine.current.queryUrl + URLEncoder.encode(input.trim(), "UTF-8")
    }

    fun processInput(input: String): String {
        val trimmed = input.trim()
        // First, try to extract a URL from mixed content (e.g., Douyin share messages)
        val extracted = extractUrl(trimmed)
        if (extracted != null) return normalizeUrl(extracted)
        // Then, check if the entire input is a URL
        if (isUrl(trimmed)) return normalizeUrl(trimmed)
        // Otherwise, treat as a search query
        return toSearchQuery(input)
    }

    /**
     * Extract the first HTTP(S) URL from a text that may contain mixed content,
     * such as a Douyin share message: "复制打开抖音... https://v.douyin.com/xxx/ T@..."
     */
    fun extractUrl(text: String): String? {
        val pattern = Regex("https?://[\\w\\-]+(\\.[\\w\\-]+)[\\S]*")
        val match = pattern.find(text)
        return match?.value?.trimEnd('.', ',', '，', '！', '!', '？', '?', '。', '\n', ' ')
    }

    fun extractDomain(url: String): String {
        return try {
            val uri = URI(url)
            uri.host ?: url
        } catch (e: URISyntaxException) {
            url
        }
    }

    fun extractFileName(url: String): String {
        val path = url.substringBefore("?").substringAfterLast("/")
        return URLDecoder.decode(path.ifEmpty { "download" }, "UTF-8")
    }
}
