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
import com.example.browser.adapter.HistoryAdapter
import com.example.browser.db.BrowserDatabase
import com.example.browser.databinding.FragmentHistoryBinding
import com.example.browser.manager.TabManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HistoryFragment : Fragment() {
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = HistoryAdapter(
            onHistoryClick = { history ->
                val tab = TabManager.createNewTab(url = history.url, title = history.title)
                findNavController().navigate(
                    R.id.action_history_to_webView,
                    Bundle().apply { putString("tabId", tab.id) }
                )
            },
            onHistoryDelete = { history ->
                lifecycleScope.launch(Dispatchers.IO) {
                    BrowserDatabase.getDatabase(requireContext()).historyDao().deleteById(history.id)
                }
            }
        )

        binding.historyRecycler.layoutManager = LinearLayoutManager(context)
        binding.historyRecycler.adapter = adapter

        val dao = BrowserDatabase.getDatabase(requireContext()).historyDao()
        dao.getAllHistory().observe(viewLifecycleOwner) { history ->
            adapter.submitList(history)
        }

        binding.historySearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim() ?: ""
                if (query.isBlank()) {
                    dao.getAllHistory().observe(viewLifecycleOwner) { adapter.submitList(it) }
                } else {
                    dao.searchHistory(query).observe(viewLifecycleOwner) { adapter.submitList(it) }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnHistoryBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnClearHistory.setOnClickListener {
            lifecycleScope.launch(Dispatchers.IO) {
                BrowserDatabase.getDatabase(requireContext()).historyDao().deleteAll()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
