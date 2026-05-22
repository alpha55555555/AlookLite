package com.example.browser

import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.example.browser.databinding.FragmentWebViewBinding
import com.example.browser.db.BrowserDatabase
import com.example.browser.manager.TabManager
import com.example.browser.model.Bookmark
import com.example.browser.model.History
import com.example.browser.sniffer.DownloadHelper
import com.example.browser.sniffer.ResourceSniffer
import com.example.browser.sniffer.ResourceSnifferSheet
import com.example.browser.util.AlookWebChromeClient
import com.example.browser.util.AlookWebViewClient
import com.example.browser.util.QuickLinks
import com.example.browser.util.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WebViewFragment : Fragment(), AlookWebViewClient.WebViewCallbacks {

    private var _binding: FragmentWebViewBinding? = null
    private val binding get() = _binding!!

    private val args: WebViewFragmentArgs by navArgs()
    internal var webView: WebView? = null
    private var webViewClient: AlookWebViewClient? = null
    private var chromeClient: AlookWebChromeClient? = null
    private var isBookmarked = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWebViewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val tabId = args.tabId
        val tab = TabManager.switchToTab(tabId)
        if (tab == null) {
            findNavController().popBackStack()
            return
        }

        setupSwipeRefresh()
        setupWebView(tab)
        setupUrlBar()
        setupRefreshButton()
        setupBottomNav()
        setupFloatingDownloadButton()
        setupBackPressed()

        if (tab.url.isNotBlank()) {
            binding.urlBar.setText(tab.url)
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(com.example.browser.R.color.accent, com.example.browser.R.color.primary)
        binding.swipeRefresh.setOnRefreshListener {
            webView?.reload()
        }
    }

    private fun setupWebView(tab: com.example.browser.model.Tab) {
        val wv = WebView(requireContext())
        webView = wv

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            // Use a standard mobile User-Agent so sites like Douyin serve web pages
            userAgentString = "Mozilla/5.0 (Linux; Android 12; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }

        webViewClient = AlookWebViewClient(this).also {
            it.setCallbacks(this)
            wv.webViewClient = it
        }

        chromeClient = AlookWebChromeClient(
            onProgress = { progress ->
                if (progress < 100) {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.progressBar.progress = progress
                } else {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefresh.isRefreshing = false
                }
            },
            onTitleChanged = { title ->
                // Title update is handled in onPageFinished via TabManager
            }
        ).also {
            wv.webChromeClient = it
        }

        binding.webViewContainer.addView(wv, 0)

        // Handle download requests from the page (including JS-triggered blob downloads)
        wv.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            val fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimetype)
            DownloadHelper.downloadMedia(requireContext(),
                com.example.browser.model.DetectedMedia(
                    url = url,
                    mimeType = mimetype,
                    fileName = fileName
                ), wv
            )
        }

        // Restore state or load URL
        val savedState = tab.webViewState
        if (savedState != null) {
            wv.restoreState(savedState)
        } else if (tab.url.isNotBlank()) {
            wv.loadUrl(tab.url)
        }

        ResourceSniffer.clear()
        setupSnifferBadge()
    }

    private fun setupUrlBar() {
        binding.urlBar.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.urlBar.post {
                    binding.urlBar.selectAll()
                }
                checkClipboardAndShowPaste()
            }
        }
        binding.urlBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                val input = binding.urlBar.text.toString().trim()
                if (input.isNotBlank()) {
                    val url = UrlUtils.processInput(input)
                    TabManager.updateCurrentTab(url = url)
                    loadUrl(url)
                }
                true
            } else {
                false
            }
        }
    }

    private fun setupRefreshButton() {
        binding.btnRefresh.setOnClickListener {
            webView?.reload()
        }
    }

    private fun checkClipboardAndShowPaste() {
        try {
            val clipboard = requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            if (clipboard.hasPrimaryClip()) {
                val clip = clipboard.primaryClip
                if (clip != null && clip.getItemCount() > 0) {
                    val text = clip.getItemAt(0).text?.toString()
                    if (!text.isNullOrBlank()) {
                        val styledContext = ContextThemeWrapper(requireContext(), R.style.Theme_ModernMobileBrowser)
                        val popup = android.widget.PopupMenu(styledContext, binding.urlBar)
                        popup.menu.add("Paste")
                        popup.setOnMenuItemClickListener {
                            binding.urlBar.setText(text)
                            true
                        }
                        popup.show()
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun setupBottomNav() {
        binding.webviewBottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_back -> {
                    webView?.let { if (it.canGoBack()) it.goBack() }
                    true
                }
                R.id.nav_forward -> {
                    webView?.let { if (it.canGoForward()) it.goForward() }
                    true
                }
                R.id.nav_home -> {
                    saveWebViewState()
                    findNavController().popBackStack(R.id.homeFragment, false)
                    true
                }
                R.id.nav_tabs -> {
                    saveWebViewState()
                    findNavController().navigate(R.id.action_webView_to_tabs)
                    true
                }
                R.id.nav_more -> {
                    showMoreMenu()
                    true
                }
                else -> false
            }
        }
    }

    private fun showMoreMenu() {
        saveWebViewState()
        val options = arrayOf("书签", "添加书签", "历史记录", "视频嗅探", "下载管理")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("更多功能")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> findNavController().navigate(R.id.action_webView_to_bookmarks)
                    1 -> showAddBookmarkDialog()
                    2 -> findNavController().navigate(R.id.action_webView_to_history)
                    3 -> {
                        val sheet = ResourceSnifferSheet()
                        sheet.show(childFragmentManager, "ResourceSnifferSheet")
                    }
                    4 -> findNavController().navigate(R.id.action_webView_to_downloads)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showAddBookmarkDialog() {
        val tab = TabManager.getCurrentTab() ?: return
        if (tab.url.isBlank()) return
        val subOptions = arrayOf("添加到主页", "添加到书签")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("添加书签")
            .setItems(subOptions) { _, which ->
                when (which) {
                    0 -> {
                        QuickLinks.addUserLink(requireContext(), tab.title.ifBlank { tab.url }, tab.url)
                        lifecycleScope.launch(Dispatchers.IO) {
                            val dao = BrowserDatabase.getDatabase(requireContext()).homeLinkDao()
                            if (dao.getHomeLinkByUrl(tab.url) == null) {
                                dao.insert(com.example.browser.model.HomeLink(title = tab.title.ifBlank { tab.url }, url = tab.url))
                            }
                        }
                        Toast.makeText(context, "已添加到主页", Toast.LENGTH_SHORT).show()
                    }
                    1 -> toggleBookmark()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private var isFabDragging = false

    private fun setupFloatingDownloadButton() {
        binding.fabDownload.setOnClickListener {
            if (!isFabDragging) {
                downloadFirstDetectedVideo()
            }
        }
        makeFabDraggable()
    }

    private fun makeFabDraggable() {
        val container = binding.fabDownloadContainer
        val params = container.layoutParams as android.view.ViewGroup.MarginLayoutParams
        var lastX = 0f
        var lastY = 0f
        var startX = 0
        var startY = 0

        container.setOnTouchListener { _, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    startX = params.leftMargin
                    startY = params.topMargin
                    isFabDragging = false
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                        isFabDragging = true
                        container.elevation = 8f
                    }
                    if (isFabDragging) {
                        val coordinator = container.parent as android.view.View
                        val parentWidth = coordinator.width - container.width
                        val parentHeight = coordinator.height - container.height
                        var newX = (startX + dx).toInt()
                        var newY = (startY + dy).toInt()
                        newX = newX.coerceIn(0, parentWidth)
                        newY = newY.coerceIn(0, parentHeight)
                        params.leftMargin = newX
                        params.topMargin = newY
                        container.requestLayout()
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    container.elevation = 4f
                    // Post to allow click event to check isFabDragging before reset
                    container.post { isFabDragging = false }
                    true
                }
                else -> false
            }
        }
    }

    private fun setupSnifferBadge() {
        ResourceSniffer.onMediaDetected = { mediaList ->
            if (_binding != null) {
                val count = mediaList.size
                binding.fabDownloadContainer.visibility = if (count > 0) View.VISIBLE else View.GONE
            }
        }
    }

    private fun downloadFirstDetectedVideo() {
        val mediaList = com.example.browser.sniffer.ResourceSniffer.getDetectedMedia()
        val video = mediaList.firstOrNull { it.mimeType.startsWith("video/") }
            ?: mediaList.firstOrNull()
        if (video != null) {
            DownloadHelper.downloadMedia(requireContext(), video, webView)
        }
    }

    private fun setupBackPressed() {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView?.canGoBack() == true) {
                    webView?.goBack()
                } else {
                    findNavController().popBackStack()
                }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)
    }

    private fun loadUrl(url: String) {
        binding.swipeRefresh.isRefreshing = true
        ResourceSniffer.clear()
        // Resolve short links (v.douyin.com, etc.) before loading to avoid app scheme redirects
        if (url.contains("v.douyin.com") || url.contains("v.iesdouyin.com")) {
            Thread {
                try {
                    val finalUrl = resolveRedirect(url)
                    android.util.Log.d("AlookLite", "Resolved: $url -> $finalUrl")
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        webView?.loadUrl(finalUrl)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("AlookLite", "Resolve failed", e)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        webView?.loadUrl(url)
                    }
                }
            }.start()
        } else {
            webView?.loadUrl(url)
        }
    }

    private fun resolveRedirect(url: String, maxRedirects: Int = 10): String {
        var currentUrl = url
        for (i in 0 until maxRedirects) {
            val connection = java.net.URL(currentUrl).openConnection() as java.net.HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 12; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            try {
                connection.connect()
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: break
                    currentUrl = location
                    if (currentUrl.startsWith("/")) {
                        val uri = java.net.URL(url)
                        currentUrl = "${uri.protocol}://${uri.host}$currentUrl"
                    }
                    // If redirect goes to app scheme, convert to web URL
                    if (currentUrl.startsWith("snssdk") || currentUrl.startsWith("aweme") || currentUrl.startsWith("douyin://")) {
                        val path = currentUrl.substringAfter("://")
                        val videoMatch = Regex("/video/(\\d+)").find(path)
                        if (videoMatch != null) {
                            return "https://www.douyin.com/video/${videoMatch.groupValues[1]}"
                        }
                        return "https://www.douyin.com"
                    }
                } else {
                    break
                }
            } finally {
                connection.disconnect()
            }
        }
        return currentUrl
    }

    private fun toggleBookmark() {
        val tab = TabManager.getCurrentTab() ?: return
        if (tab.url.isBlank()) return

        lifecycleScope.launch(Dispatchers.IO) {
            val dao = BrowserDatabase.getDatabase(requireContext()).bookmarkDao()
            if (isBookmarked) {
                val existing = dao.getBookmarkByUrl(tab.url)
                existing?.let { dao.delete(it) }
                launch(Dispatchers.Main) {
                    isBookmarked = false
                    Toast.makeText(context, "Bookmark removed", Toast.LENGTH_SHORT).show()
                }
            } else {
                dao.insert(Bookmark(title = tab.title, url = tab.url))
                launch(Dispatchers.Main) {
                    isBookmarked = true
                    Toast.makeText(context, "Bookmark added", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // --- WebViewCallbacks ---

    override fun onPageStarted(url: String) {
        binding.progressBar.visibility = View.VISIBLE
        binding.progressBar.progress = 0
        binding.urlBar.setText(url)
        binding.swipeRefresh.isRefreshing = true
    }

    override fun onPageFinished(url: String) {
        binding.progressBar.visibility = View.GONE
        binding.swipeRefresh.isRefreshing = false
        if (url.isNotBlank()) {
            binding.urlBar.setText(url)
        }
        checkBookmarkStatus(url)
        recordHistory(url)
    }

    private fun recordHistory(url: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("chrome:")) return
        val tab = TabManager.getCurrentTab() ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            BrowserDatabase.getDatabase(requireContext()).historyDao().insert(
                History(title = tab.title.ifBlank { url }, url = url)
            )
        }
    }

    override fun onProgressChanged(progress: Int) {
        if (progress < 100) {
            binding.progressBar.visibility = View.VISIBLE
            binding.progressBar.progress = progress
        } else {
            binding.progressBar.visibility = View.GONE
        }
    }

    private fun checkBookmarkStatus(url: String) {
        if (url.isBlank()) return
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = BrowserDatabase.getDatabase(requireContext()).bookmarkDao()
            val bookmarked = dao.isBookmarked(url)
            launch(Dispatchers.Main) {
                isBookmarked = bookmarked
            }
        }
    }

    private fun saveWebViewState() {
        webView?.let { wv ->
            val state = Bundle()
            wv.saveState(state)
            TabManager.saveCurrentTabState(state)
        }
    }

    override fun onPause() {
        saveWebViewState()
        webView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onDestroyView() {
        ResourceSniffer.onMediaDetected = null
        webViewClient?.clearCallbacks()
        webViewClient = null
        chromeClient = null
        binding.webViewContainer.removeAllViews()
        webView?.destroy()
        webView = null
        _binding = null
        super.onDestroyView()
    }
}
