package com.example.browser

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.example.browser.adapter.TabAdapter
import com.example.browser.databinding.FragmentTabsBinding
import com.example.browser.manager.TabManager
import com.example.browser.model.Tab

class TabsFragment : Fragment() {
    private var _binding: FragmentTabsBinding? = null
    private val binding get() = _binding!!

    private val adapter = TabAdapter(
        onTabClick = { tab -> navigateToTab(tab) },
        onTabClose = { tab -> closeTab(tab) }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTabsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tabsRecycler.layoutManager = GridLayoutManager(context, 2)
        binding.tabsRecycler.adapter = adapter

        refreshTabs()

        binding.btnDone.setOnClickListener {
            navigateToTab(TabManager.getCurrentTab() ?: return@setOnClickListener)
        }

        binding.btnTabsRefresh.setOnClickListener {
            refreshTabs()
        }

        binding.fabAddTab.setOnClickListener {
            TabManager.createNewTab()
            findNavController().navigate(R.id.action_tabs_to_home)
        }

        binding.tabsCount.text = "${TabManager.tabCount()} tabs"
    }

    private fun navigateToTab(tab: Tab) {
        TabManager.switchToTab(tab.id)
        findNavController().navigate(
            R.id.action_tabs_to_webView,
            Bundle().apply { putString("tabId", tab.id) }
        )
    }

    private fun closeTab(tab: Tab) {
        TabManager.closeTab(tab.id)
        refreshTabs()
        binding.tabsCount.text = "${TabManager.tabCount()} tabs"
    }

    private fun refreshTabs() {
        adapter.submitList(TabManager.getAllTabs())
    }

    override fun onResume() {
        super.onResume()
        refreshTabs()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
