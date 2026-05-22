package com.example.browser.manager

import android.os.Bundle
import com.example.browser.model.Tab
import java.util.UUID

object TabManager {
    private val tabs = mutableListOf<Tab>()
    var currentTabId: String? = null
        private set

    var onTabCountChanged: ((Int) -> Unit)? = null

    init {
        createNewTab()
    }

    fun createNewTab(url: String = "", title: String = "New tab"): Tab {
        val tab = Tab(
            id = UUID.randomUUID().toString(),
            title = title,
            url = url
        )
        tabs.add(tab)
        currentTabId = tab.id
        onTabCountChanged?.invoke(tabs.size)
        return tab
    }

    fun getCurrentTab(): Tab? {
        return tabs.find { it.id == currentTabId }
    }

    fun getTab(tabId: String): Tab? {
        return tabs.find { it.id == tabId }
    }

    fun getAllTabs(): List<Tab> = tabs.toList()

    fun switchToTab(tabId: String): Tab? {
        val tab = getTab(tabId) ?: return null
        currentTabId = tabId
        tab.lastAccessedTime = System.currentTimeMillis()
        return tab
    }

    fun saveCurrentTabState(state: Bundle?) {
        getCurrentTab()?.let { tab ->
            tab.webViewState = state
        }
    }

    fun consumeCurrentTabState(): Bundle? {
        val tab = getCurrentTab() ?: return null
        val state = tab.webViewState
        tab.webViewState = null
        return state
    }

    fun closeTab(tabId: String): Tab? {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index == -1) return null
        val removed = tabs.removeAt(index)
        if (currentTabId == tabId) {
            currentTabId = if (tabs.isNotEmpty()) {
                tabs[index.coerceAtMost(tabs.size - 1)].id
            } else {
                createNewTab().id
            }
        }
        onTabCountChanged?.invoke(tabs.size)
        return removed
    }

    fun tabCount(): Int = tabs.size

    fun updateCurrentTab(title: String? = null, url: String? = null) {
        getCurrentTab()?.let { tab ->
            title?.let { tab.title = it }
            url?.let { tab.url = it }
        }
    }
}
