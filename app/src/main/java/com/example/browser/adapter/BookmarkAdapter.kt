package com.example.browser.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.browser.databinding.ItemBookmarkBinding
import com.example.browser.model.Bookmark

class BookmarkAdapter(
    private val onBookmarkClick: (Bookmark) -> Unit,
    private val onBookmarkDelete: (Bookmark) -> Unit
) : ListAdapter<Bookmark, BookmarkAdapter.BookmarkViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookmarkViewHolder {
        val binding = ItemBookmarkBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookmarkViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookmarkViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class BookmarkViewHolder(
        private val binding: ItemBookmarkBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(bookmark: Bookmark) {
            binding.bookmarkTitle.text = bookmark.title
            binding.bookmarkUrl.text = bookmark.url
            binding.root.setOnClickListener { onBookmarkClick(bookmark) }
            binding.bookmarkDelete.setOnClickListener { onBookmarkDelete(bookmark) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<Bookmark>() {
        override fun areItemsTheSame(a: Bookmark, b: Bookmark) = a.id == b.id
        override fun areContentsTheSame(a: Bookmark, b: Bookmark) = a.title == b.title && a.url == b.url
    }
}
