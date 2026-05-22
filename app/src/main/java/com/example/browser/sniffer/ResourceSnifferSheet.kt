package com.example.browser.sniffer

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.browser.WebViewFragment
import com.example.browser.adapter.DetectedMediaAdapter
import com.example.browser.databinding.BottomSheetResourceSnifferBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class ResourceSnifferSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetResourceSnifferBinding? = null
    private val binding get() = _binding!!

    private val adapter = DetectedMediaAdapter { media ->
        val webView = (parentFragment as? WebViewFragment)?.webView
        Log.d("AlookLite.Download", "Download button clicked: url=${media.url}, hasWebView=${webView != null}")
        DownloadHelper.downloadMedia(requireContext(), media, webView)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetResourceSnifferBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.snifferRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.snifferRecycler.adapter = adapter
        updateMediaList(ResourceSniffer.getDetectedMedia())

        ResourceSniffer.onMediaDetected = { mediaList ->
            if (isAdded) {
                updateMediaList(mediaList)
            }
        }
    }

    private fun updateMediaList(mediaList: List<com.example.browser.model.DetectedMedia>) {
        if (_binding == null) return
        binding.snifferCount.text = "${mediaList.size} resource(s) found"
        if (mediaList.isEmpty()) {
            binding.snifferRecycler.visibility = View.GONE
            binding.snifferEmpty.visibility = View.VISIBLE
        } else {
            binding.snifferRecycler.visibility = View.VISIBLE
            binding.snifferEmpty.visibility = View.GONE
        }
        adapter.submitList(mediaList)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ResourceSniffer.onMediaDetected = null
        _binding = null
    }
}
