package com.example.browser.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.browser.databinding.ItemTabBinding
import com.example.browser.model.Tab

class TabAdapter(
    private val onTabClick: (Tab) -> Unit,
    private val onTabClose: (Tab) -> Unit
) : ListAdapter<Tab, TabAdapter.TabViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TabViewHolder {
        val binding = ItemTabBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TabViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TabViewHolder(
        private val binding: ItemTabBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(tab: Tab) {
            binding.tabTitle.text = tab.title
            binding.tabUrl.text = tab.url
            binding.root.setOnClickListener { onTabClick(tab) }
            binding.tabClose.setOnClickListener { onTabClose(tab) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<Tab>() {
        override fun areItemsTheSame(a: Tab, b: Tab) = a.id == b.id
        override fun areContentsTheSame(a: Tab, b: Tab) = a.title == b.title && a.url == b.url
    }
}
