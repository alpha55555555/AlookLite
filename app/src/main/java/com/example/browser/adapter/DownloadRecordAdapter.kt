package com.example.browser.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.browser.databinding.ItemDownloadBinding
import com.example.browser.model.DownloadRecord
import com.example.browser.util.FileTypeUtils

class DownloadRecordAdapter(
    private val onOpenClick: (DownloadRecord) -> Unit,
    private val onDeleteClick: (DownloadRecord) -> Unit,
    private val onSelectionChanged: (() -> Unit)? = null
) : ListAdapter<DownloadRecord, DownloadRecordAdapter.ViewHolder>(DiffCallback) {

    var isSelectionMode = false
    val selectedIds = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDownloadBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun getSelectedRecords(): List<DownloadRecord> {
        return currentList.filter { it.id in selectedIds }
    }

    fun clearSelection() {
        selectedIds.clear()
        isSelectionMode = false
        notifyDataSetChanged()
    }

    inner class ViewHolder(
        private val binding: ItemDownloadBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(record: DownloadRecord) {
            binding.downloadFileName.text = record.fileName
            binding.downloadIcon.setImageResource(FileTypeUtils.getFileTypeIcon(record.mimeType))
            binding.downloadCheckbox.visibility = if (isSelectionMode) android.view.View.VISIBLE else android.view.View.GONE
            binding.downloadCheckbox.isChecked = record.id in selectedIds
            binding.downloadAction.visibility = if (isSelectionMode) android.view.View.GONE else android.view.View.VISIBLE

            when (record.status) {
                DownloadRecord.STATUS_RUNNING -> {
                    binding.downloadStatus.text = "Downloading... ${record.progress}%"
                    binding.downloadProgress.visibility = android.view.View.VISIBLE
                    binding.downloadProgress.progress = record.progress
                }
                DownloadRecord.STATUS_COMPLETED -> {
                    val sizeText = if (record.fileSize > 0) {
                        "Completed  " + FileTypeUtils.formatFileSize(record.fileSize)
                    } else {
                        "Completed"
                    }
                    binding.downloadStatus.text = sizeText
                    binding.downloadProgress.visibility = android.view.View.GONE
                }
                DownloadRecord.STATUS_FAILED -> {
                    binding.downloadStatus.text = "Failed"
                    binding.downloadProgress.visibility = android.view.View.GONE
                }
                DownloadRecord.STATUS_PAUSED -> {
                    binding.downloadStatus.text = "Paused"
                    binding.downloadProgress.visibility = android.view.View.GONE
                }
                else -> {
                    binding.downloadStatus.text = "Pending"
                    binding.downloadProgress.visibility = android.view.View.GONE
                }
            }

            binding.root.setOnClickListener {
                if (isSelectionMode) {
                    if (record.id in selectedIds) {
                        selectedIds.remove(record.id)
                        binding.downloadCheckbox.isChecked = false
                    } else {
                        selectedIds.add(record.id)
                        binding.downloadCheckbox.isChecked = true
                    }
                    onSelectionChanged?.invoke()
                } else {
                    onOpenClick(record)
                }
            }

            binding.root.setOnLongClickListener {
                if (!isSelectionMode) {
                    isSelectionMode = true
                    selectedIds.add(record.id)
                    notifyDataSetChanged()
                    onSelectionChanged?.invoke()
                    true
                } else {
                    false
                }
            }

            binding.downloadAction.setOnClickListener {
                if (record.status == DownloadRecord.STATUS_COMPLETED) {
                    onOpenClick(record)
                } else {
                    onDeleteClick(record)
                }
            }

            if (!isSelectionMode) {
                binding.downloadAction.setImageResource(
                    if (record.status == DownloadRecord.STATUS_COMPLETED) {
                        com.example.browser.R.drawable.ic_public
                    } else {
                        com.example.browser.R.drawable.ic_delete
                    }
                )
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<DownloadRecord>() {
        override fun areItemsTheSame(a: DownloadRecord, b: DownloadRecord) = a.id == b.id
        override fun areContentsTheSame(a: DownloadRecord, b: DownloadRecord) =
            a.fileName == b.fileName && a.status == b.status && a.progress == b.progress && a.fileSize == b.fileSize
    }
}
