package com.example.browser

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.browser.adapter.DownloadRecordAdapter
import com.example.browser.db.BrowserDatabase
import com.example.browser.databinding.FragmentDownloadsBinding
import com.example.browser.model.DownloadRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DownloadsFragment : Fragment() {
    private var _binding: FragmentDownloadsBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: DownloadRecordAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = DownloadRecordAdapter(
            onOpenClick = { record -> openFile(record) },
            onDeleteClick = { record ->
                lifecycleScope.launch(Dispatchers.IO) {
                    BrowserDatabase.getDatabase(requireContext()).downloadRecordDao().deleteById(record.id)
                }
            },
            onSelectionChanged = { updateSelectionUI() }
        )

        binding.downloadsRecycler.layoutManager = LinearLayoutManager(context)
        binding.downloadsRecycler.adapter = adapter

        BrowserDatabase.getDatabase(requireContext()).downloadRecordDao()
            .getAllDownloads().observe(viewLifecycleOwner) { downloads ->
                adapter.submitList(downloads)
                if (downloads.isEmpty()) {
                    binding.downloadsEmpty.visibility = View.VISIBLE
                    binding.downloadsRecycler.visibility = View.GONE
                } else {
                    binding.downloadsEmpty.visibility = View.GONE
                    binding.downloadsRecycler.visibility = View.VISIBLE
                }
                updateSelectionUI()
            }

        binding.btnDownloadsBack.setOnClickListener {
            if (adapter.isSelectionMode) {
                adapter.clearSelection()
            } else {
                findNavController().popBackStack()
            }
        }

        binding.btnClearAll.setOnClickListener {
            lifecycleScope.launch(Dispatchers.IO) {
                BrowserDatabase.getDatabase(requireContext()).downloadRecordDao().deleteAll()
            }
        }

        binding.fabDeleteSelected.setOnClickListener {
            deleteSelected()
        }
    }

    private fun updateSelectionUI() {
        val count = adapter.selectedIds.size
        if (adapter.isSelectionMode && count > 0) {
            binding.fabDeleteSelected.visibility = View.VISIBLE
            binding.downloadsTitle.text = "$count selected"
        } else {
            binding.fabDeleteSelected.visibility = View.GONE
            binding.downloadsTitle.text = "Downloads"
        }
    }

    private fun deleteSelected() {
        val idsToDelete = adapter.selectedIds.toList()
        if (idsToDelete.isEmpty()) return
        // Clear selection UI first
        adapter.isSelectionMode = false
        adapter.selectedIds.clear()
        updateSelectionUI()
        // Then delete from DB on IO thread; LiveData will auto-update the list
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = BrowserDatabase.getDatabase(requireContext()).downloadRecordDao()
            idsToDelete.forEach { dao.deleteById(it) }
        }
    }

    private fun openFile(record: DownloadRecord) {
        if (record.localUri.isNullOrBlank()) {
            Toast.makeText(context, "File not available", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val file = java.io.File(record.localUri)
            if (!file.exists()) {
                Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
                return
            }
            val uri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, record.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "No app to open this file", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
