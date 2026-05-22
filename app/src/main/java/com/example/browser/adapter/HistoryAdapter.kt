package com.example.browser.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.browser.databinding.ItemHistoryBinding
import com.example.browser.model.History

class HistoryAdapter(
    private val onHistoryClick: (History) -> Unit,
    private val onHistoryDelete: (History) -> Unit
) : ListAdapter<History, HistoryAdapter.HistoryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class HistoryViewHolder(
        private val binding: ItemHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(history: History) {
            binding.historyTitle.text = history.title
            binding.historyUrl.text = history.url
            binding.root.setOnClickListener { onHistoryClick(history) }
            binding.historyDelete.setOnClickListener { onHistoryDelete(history) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<History>() {
        override fun areItemsTheSame(a: History, b: History) = a.id == b.id
        override fun areContentsTheSame(a: History, b: History) = a.title == b.title && a.url == b.url
    }
}
