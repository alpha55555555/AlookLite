package com.example.browser

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.browser.adapter.BookmarkAdapter
import com.example.browser.db.BrowserDatabase
import com.example.browser.databinding.FragmentBookmarksBinding
import com.example.browser.manager.TabManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BookmarksFragment : Fragment() {
    private var _binding: FragmentBookmarksBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: BookmarkAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookmarksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = BookmarkAdapter(
            onBookmarkClick = { bookmark ->
                val tab = TabManager.createNewTab(url = bookmark.url, title = bookmark.title)
                findNavController().navigate(
                    R.id.action_bookmarks_to_webView,
                    Bundle().apply { putString("tabId", tab.id) }
                )
            },
            onBookmarkDelete = { bookmark ->
                lifecycleScope.launch(Dispatchers.IO) {
                    val dao = BrowserDatabase.getDatabase(requireContext()).bookmarkDao()
                    dao.deleteById(bookmark.id)
                }
            }
        )

        binding.bookmarksRecycler.layoutManager = LinearLayoutManager(context)
        binding.bookmarksRecycler.adapter = adapter

        // Observe bookmarks
        val dao = BrowserDatabase.getDatabase(requireContext()).bookmarkDao()
        dao.getAllBookmarks().observe(viewLifecycleOwner) { bookmarks ->
            adapter.submitList(bookmarks)
        }

        // Search
        binding.bookmarkSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim() ?: ""
                if (query.isBlank()) {
                    dao.getAllBookmarks().observe(viewLifecycleOwner) { adapter.submitList(it) }
                } else {
                    dao.searchBookmarks(query).observe(viewLifecycleOwner) { adapter.submitList(it) }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnBookmarksBack.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
