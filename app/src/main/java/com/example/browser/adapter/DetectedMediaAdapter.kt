package com.example.browser.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.browser.databinding.ItemDetectedMediaBinding
import com.example.browser.model.DetectedMedia

class DetectedMediaAdapter(
    private val onDownloadClick: (DetectedMedia) -> Unit
) : ListAdapter<DetectedMedia, DetectedMediaAdapter.MediaViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val binding = ItemDetectedMediaBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return MediaViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class MediaViewHolder(
        private val binding: ItemDetectedMediaBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(media: DetectedMedia) {
            binding.mediaFileName.text = media.fileName
            binding.mediaMimeType.text = media.mimeType
            val displayUrl = if (media.url.length > 60) {
                media.url.substring(0, 30) + "..." + media.url.substring(media.url.length - 25)
            } else {
                media.url
            }
            binding.mediaUrl.text = displayUrl
            binding.mediaDownloadBtn.setOnClickListener { onDownloadClick(media) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<DetectedMedia>() {
        override fun areItemsTheSame(a: DetectedMedia, b: DetectedMedia) = a.url == b.url
        override fun areContentsTheSame(a: DetectedMedia, b: DetectedMedia) = a == b
    }
}
