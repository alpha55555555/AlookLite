package com.example.browser.util

import android.content.Context
import android.content.SharedPreferences
import com.example.browser.R
import org.json.JSONArray
import org.json.JSONObject

object QuickLinks {
    data class QuickLink(val name: String, val url: String, val iconRes: Int)

    val defaults = listOf(
        QuickLink("Google", "https://www.google.com", R.drawable.ic_search),
        QuickLink("YouTube", "https://www.youtube.com", R.drawable.ic_public),
        QuickLink("GitHub", "https://github.com", R.drawable.ic_public),
        QuickLink("Wikipedia", "https://www.wikipedia.org", R.drawable.ic_public),
        QuickLink("Reddit", "https://www.reddit.com", R.drawable.ic_public),
        QuickLink("Bing", "https://www.bing.com", R.drawable.ic_search),
        QuickLink("Baidu", "https://www.baidu.com", R.drawable.ic_search),
        QuickLink("Twitter", "https://www.x.com", R.drawable.ic_public)
    )

    private const val PREFS_NAME = "quick_links"
    private const val KEY_LINKS = "user_links"

    // In-memory cache to guarantee immediate availability
    private val cachedLinks = mutableListOf<QuickLink>()
    private var cacheLoaded = false

    fun getUserLinks(context: Context): List<QuickLink> {
        if (!cacheLoaded) {
            loadFromPrefs(context)
        }
        return cachedLinks.toList()
    }

    fun addUserLink(context: Context, name: String, url: String) {
        if (!cacheLoaded) {
            loadFromPrefs(context)
        }
        // Avoid duplicates
        if (cachedLinks.any { it.url == url }) return
        val link = QuickLink(name, url, R.drawable.ic_public)
        cachedLinks.add(link)
        saveToPrefs(context)
    }

    fun removeUserLink(context: Context, url: String) {
        if (!cacheLoaded) {
            loadFromPrefs(context)
        }
        cachedLinks.removeAll { it.url == url }
        saveToPrefs(context)
    }

    private fun loadFromPrefs(context: Context) {
        cachedLinks.clear()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_LINKS, "[]") ?: "[]"
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            cachedLinks.add(QuickLink(obj.getString("name"), obj.getString("url"), R.drawable.ic_public))
        }
        cacheLoaded = true
    }

    private fun saveToPrefs(context: Context) {
        val arr = JSONArray()
        for (link in cachedLinks) {
            arr.put(JSONObject().apply {
                put("name", link.name)
                put("url", link.url)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LINKS, arr.toString())
            .commit()
    }
}
