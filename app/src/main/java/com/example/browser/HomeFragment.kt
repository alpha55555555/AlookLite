package com.example.browser

import android.content.ClipboardManager
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.util.TypedValue
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.browser.databinding.FragmentHomeBinding
import com.example.browser.db.BrowserDatabase
import com.example.browser.manager.TabManager
import com.example.browser.util.QuickLinks
import com.example.browser.util.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupSearchBar()
        setupBottomNav()
    }

    override fun onResume() {
        super.onResume()
        refreshQuickLinks()
    }

    private fun refreshQuickLinks() {
        // 默认链接
        val grid = binding.quickLinksGrid
        grid.removeAllViews()
        for (link in QuickLinks.defaults) {
            grid.addView(createQuickLinkItem(link))
        }
        // 用户添加的链接：QuickLinks + Room 主页书签
        val userGrid = binding.userLinksGrid
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = BrowserDatabase.getDatabase(requireContext()).homeLinkDao()
            val homeLinks = dao.getAllHomeLinks()
            val userLinks = QuickLinks.getUserLinks(requireContext())
            val homeLinkMap = homeLinks.associateBy { it.url }

            launch(Dispatchers.Main) {
                userGrid.removeAllViews()
                val allLinks = mutableListOf<QuickLinks.QuickLink>()
                // QuickLinks 用户链接（兼容旧数据）
                for (link in userLinks) {
                    if (allLinks.none { it.url == link.url }) {
                        allLinks.add(link)
                    }
                }
                // Room 主页书签
                for (link in homeLinks) {
                    if (allLinks.none { it.url == link.url }) {
                        allLinks.add(QuickLinks.QuickLink(link.title, link.url, R.drawable.ic_public))
                    }
                }
                if (allLinks.isNotEmpty()) {
                    val columns = 2
                    for (chunk in allLinks.chunked(columns)) {
                        val rowLayout = LinearLayout(requireContext()).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                        }
                        for (ql in chunk) {
                            val item = createHomeBookmarkCard(ql) {
                                showDeleteHomeLinkDialog(ql.url, homeLinkMap[ql.url]?.id)
                            }
                            rowLayout.addView(item)
                        }
                        // 填充剩余空间，防止单列撑满
                        while (rowLayout.childCount < columns) {
                            rowLayout.addView(LinearLayout(requireContext()).apply {
                                layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
                            })
                        }
                        userGrid.addView(rowLayout)
                    }
                    userGrid.visibility = View.VISIBLE
                    binding.sectionTitleBookmarks.visibility = View.VISIBLE
                } else {
                    userGrid.visibility = View.GONE
                    binding.sectionTitleBookmarks.visibility = View.GONE
                }
            }
        }
    }

    private fun showDeleteHomeLinkDialog(url: String, homeLinkId: String?) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除书签")
            .setMessage("确定要删除此书签吗？")
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch(Dispatchers.IO) {
                    // 从 Room 删除
                    homeLinkId?.let {
                        BrowserDatabase.getDatabase(requireContext()).homeLinkDao().deleteById(it)
                    }
                    // 从 QuickLinks 删除（兼容旧数据）
                    QuickLinks.removeUserLink(requireContext(), url)
                }
                Toast.makeText(context, "已删除", Toast.LENGTH_SHORT).show()
                refreshQuickLinks()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun setupSearchBar() {
        binding.searchInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                // 如果有文本则全选
                if (binding.searchInput.text.isNotEmpty()) {
                    binding.searchInput.selectAll()
                }
                // 读取剪贴板，若有内容则显示粘贴选项
                checkClipboardAndShowPaste()
            }
        }
        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                navigateToUrl(binding.searchInput.text.toString().trim())
                true
            } else {
                false
            }
        }
    }

    private fun checkClipboardAndShowPaste() {
        try {
            val clipboard = requireContext().getSystemService(ClipboardManager::class.java)
            if (clipboard.hasPrimaryClip()) {
                val clip = clipboard.primaryClip
                if (clip != null && clip.getItemCount() > 0) {
                    val text = clip.getItemAt(0).text?.toString()
                    if (!text.isNullOrBlank() && text != binding.searchInput.text.toString()) {
                        val styledContext = ContextThemeWrapper(requireContext(), R.style.Theme_ModernMobileBrowser)
                        val popup = android.widget.PopupMenu(styledContext, binding.searchInput)
                        popup.menu.add("粘贴")
                        popup.setOnMenuItemClickListener {
                            binding.searchInput.setText(text)
                            binding.searchInput.setSelection(text.length)
                            true
                        }
                        popup.show()
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun navigateToUrl(input: String) {
        if (input.isBlank()) return
        val url = UrlUtils.processInput(input)
        val tab = TabManager.getCurrentTab()
        tab?.let {
            it.url = url
            it.title = input
        }
        val tabId = tab?.id ?: return
        findNavController().navigate(
            R.id.action_home_to_webView,
            Bundle().apply { putString("tabId", tabId) }
        )
    }

    private fun createQuickLinkItem(link: QuickLinks.QuickLink): LinearLayout {
        val context = requireContext()
        val density = context.resources.displayMetrics.density
        val padding = (12 * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(0, padding, 0, padding)
            isClickable = true
            isFocusable = true
            val outValue = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            background = context.getDrawable(outValue.resourceId)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            setOnClickListener {
                val tab = TabManager.getCurrentTab()
                tab?.let {
                    it.url = link.url
                    it.title = link.name
                }
                val tabId = tab?.id ?: return@setOnClickListener
                findNavController().navigate(
                    R.id.action_home_to_webView,
                    Bundle().apply { putString("tabId", tabId) }
                )
            }
        }

        val iconSize = (40 * density).toInt()
        val icon = ImageView(context).apply {
            setImageResource(link.iconRes)
            setImageTintList(context.resources.getColorStateList(com.example.browser.R.color.on_surface_variant, null))
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
        }

        val nameSize = (11 * density).toInt()
        val name = TextView(context).apply {
            text = link.name
            setTextColor(context.resources.getColor(com.example.browser.R.color.on_surface_variant, null))
            textSize = 11f
            setPadding(0, (6 * density).toInt(), 0, 0)
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        container.addView(icon)
        container.addView(name)
        return container
    }

    private fun createHomeBookmarkCard(
        link: QuickLinks.QuickLink,
        onDelete: () -> Unit
    ): MaterialCardView {
        val context = requireContext()
        val density = context.resources.displayMetrics.density
        val cardPadding = (8 * density).toInt()
        val margin = (3 * density).toInt()

        val card = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(margin, margin, margin, margin)
            }
            setCardBackgroundColor(context.getColor(com.example.browser.R.color.surface_container))
            radius = 12 * density
            strokeWidth = 0
            cardElevation = 0f
            maxCardElevation = 0f
            isClickable = true
            isFocusable = true

            setOnClickListener {
                val tab = TabManager.getCurrentTab()
                tab?.let {
                    it.url = link.url
                    it.title = link.name
                }
                val tabId = tab?.id ?: return@setOnClickListener
                findNavController().navigate(
                    R.id.action_home_to_webView,
                    Bundle().apply { putString("tabId", tabId) }
                )
            }
            setOnLongClickListener {
                onDelete()
                true
            }
        }

        val innerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(cardPadding, cardPadding, cardPadding, cardPadding)
        }

        // Top row: favicon + title
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val faviconSize = (14 * density).toInt()
        val favicon = ImageView(context).apply {
            setImageResource(link.iconRes)
            setImageTintList(context.resources.getColorStateList(com.example.browser.R.color.on_surface_variant, null))
            layoutParams = LinearLayout.LayoutParams(faviconSize, faviconSize)
        }

        val title = TextView(context).apply {
            text = link.name
            textSize = 12f
            setTextColor(context.getColor(com.example.browser.R.color.on_surface))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = (4 * density).toInt()
            }
        }

        topRow.addView(favicon)
        topRow.addView(title)

        // URL
        val url = TextView(context).apply {
            text = link.url
            textSize = 9f
            setTextColor(context.getColor(com.example.browser.R.color.on_surface_variant))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (2 * density).toInt()
            }
        }

        innerLayout.addView(topRow)
        innerLayout.addView(url)
        card.addView(innerLayout)

        return card
    }

    private fun setupBottomNav() {
        binding.homeBottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_forward -> true
                R.id.nav_home -> true
                R.id.nav_tabs -> {
                    findNavController().navigate(R.id.action_home_to_tabs)
                    true
                }
                R.id.nav_more -> {
                    showMoreOptionsDialog()
                    true
                }
                else -> false
            }
        }
    }

    private fun showMoreOptionsDialog() {
        val options = arrayOf("书签", "添加书签", "历史记录", "视频嗅探", "下载管理")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("更多功能")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> findNavController().navigate(R.id.action_home_to_bookmarks)
                    1 -> Toast.makeText(context, "请先打开网页", Toast.LENGTH_SHORT).show()
                    2 -> findNavController().navigate(R.id.action_home_to_history)
                    3 -> Toast.makeText(context, "请先打开网页", Toast.LENGTH_SHORT).show()
                    4 -> findNavController().navigate(R.id.action_home_to_downloads)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
