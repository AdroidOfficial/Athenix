package com.example.athenix_apps.ui.riwayat

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentRiwayatBinding
import com.example.athenix_apps.data.HistoryEntity
import com.example.athenix_apps.data.HistoryItem
import com.example.athenix_apps.ui.adapter.HistoryAdapter
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class RiwayatFragment : Fragment() {

    private var _binding: FragmentRiwayatBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    private val historyAdapter = HistoryAdapter { item: HistoryItem ->
        openPdf(item)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRiwayatBinding.inflate(inflater, container, false)
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar
        binding.toolbar.title = getString(R.string.riwayat_title)
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        // RecyclerView
        binding.rvRiwayat.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRiwayat.adapter = historyAdapter

        // Swipe to delete
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                recyclerView: androidx.recyclerview.widget.RecyclerView,
                viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                target: androidx.recyclerview.widget.RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val item = historyAdapter.currentList[position]
                deleteWithUndo(item, position)
            }
        }).attachToRecyclerView(binding.rvRiwayat)

        // Observe history (LiveData)
        viewModel.history.observe(viewLifecycleOwner) { items ->
            updateHistoryUi(items)
        }
    }

    private fun updateHistoryUi(items: List<HistoryItem>) {
        if (items.isEmpty()) {
            binding.rvRiwayat.visibility = View.GONE
            
            val emptyView = binding.root.findViewById<View>(R.id.emptyState)
            emptyView.visibility = View.VISIBLE
            
            val emptyTitle = emptyView.findViewById<android.widget.TextView>(R.id.emptyTitle)
            val emptyMessage = emptyView.findViewById<android.widget.TextView>(R.id.emptyMessage)
            val emptyActionButton = emptyView.findViewById<com.google.android.material.button.MaterialButton>(R.id.emptyActionButton)
            
            emptyTitle.text = getString(R.string.riwayat_empty_title)
            emptyMessage.text = getString(R.string.riwayat_empty_message)
            emptyActionButton.apply {
                text = getString(R.string.riwayat_empty_action)
                visibility = View.VISIBLE
                setOnClickListener {
                    findNavController().navigate(R.id.action_riwayatFragment_to_pilihGambarFragment)
                }
            }
        } else {
            val emptyView = binding.root.findViewById<View>(R.id.emptyState)
            emptyView.visibility = View.GONE
            binding.rvRiwayat.visibility = View.VISIBLE
            historyAdapter.submitList(items)
        }
    }

    private fun openPdf(item: HistoryItem) {
        val uri = Uri.parse(item.pdfUri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            com.google.android.material.snackbar.Snackbar.make(
                binding.root,
                R.string.hasil_no_pdf_app,
                com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    private fun deleteWithUndo(item: HistoryItem, position: Int) {
        val entity = HistoryEntity(
            id = item.id,
            originalFileName = item.originalFileName,
            accessedAt = item.accessedAt,
            pdfFileName = item.pdfFileName,
            pdfUri = item.pdfUri,
            thumbnailPath = item.thumbnailPath
        )
        viewModel.deleteFromHistory(entity)

        Snackbar.make(binding.root, R.string.riwayat_deleted, Snackbar.LENGTH_LONG)
            .setAction(R.string.riwayat_delete_undo) {
                viewModel.insertToHistory(entity)
            }
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_riwayat, menu)
        
        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem.actionView as SearchView
        searchView.queryHint = getString(R.string.riwayat_search_hint)
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                viewModel.setSearchQuery(query)
                return true
            }
            override fun onQueryTextChange(newText: String): Boolean {
                viewModel.setSearchQuery(newText)
                return true
            }
        })
        
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}