package com.google.ai.edge.samples.rag

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.ai.edge.samples.rag.databinding.FragmentCatalogueBinding
import kotlinx.coroutines.launch

class CatalogueFragment : Fragment() {

    private var _binding: FragmentCatalogueBinding? = null
    private val binding get() = _binding!!
    private lateinit var assetManager: AssetManager
    private lateinit var adapter: CatalogueAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        assetManager = AssetManager(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCatalogueBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        adapter = CatalogueAdapter()
        binding.catalogueListView.adapter = adapter
    }
    
    inner class CatalogueAdapter : BaseAdapter() {
        private val dataList = AssetConfig.DATA_CATALOGUE
        
        override fun getCount(): Int = dataList.size
        override fun getItem(position: Int): Any = dataList[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(parent?.context)
                .inflate(R.layout.item_catalogue_data, parent, false)
            
            val item = dataList[position]
            val nameText = view.findViewById<TextView>(R.id.dataNameText)
            val statusText = view.findViewById<TextView>(R.id.dataStatusText)
            
            nameText.text = item.name
            
            val isDownloaded = assetManager.isAssetReady(item.filename)
            statusText.text = if (isDownloaded) "Downloaded" else "Available"
            statusText.setTextColor(if (isDownloaded) context!!.getColor(R.color.primary) else context!!.getColor(R.color.ey_link_blue))

            view.setOnClickListener {
                showDetailsDialog(item, isDownloaded)
            }
            
            return view
        }
    }

    private fun showDetailsDialog(item: DataAssetDefinition, isDownloaded: Boolean) {
        val builder = AlertDialog.Builder(requireContext(), R.style.Theme_RagSample_Dialog)
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_data_details, null)
        builder.setView(dialogView)
        
        val nameText = dialogView.findViewById<TextView>(R.id.detailName)
        val descText = dialogView.findViewById<TextView>(R.id.detailDescription)
        val accessText = dialogView.findViewById<TextView>(R.id.detailAccess)
        val actionButton = dialogView.findViewById<Button>(R.id.detailActionButton)
        val chatButton = dialogView.findViewById<Button>(R.id.chatWithDocButton)
        
        nameText.text = item.name
        descText.text = item.description
        accessText.text = "Access: ${item.accessLevel.label}"
        
        if (isDownloaded) {
            actionButton.text = "Delete"
            actionButton.setBackgroundColor(requireContext().getColor(android.R.color.holo_red_light))
            chatButton.visibility = View.VISIBLE
        } else {
            actionButton.text = "Download"
            actionButton.setBackgroundColor(requireContext().getColor(R.color.primary))
            chatButton.visibility = View.GONE
        }

        val dialog = builder.create()
        
        chatButton.setOnClickListener {
            dialog.dismiss()
            SelectionManager.set(item.filename)
            // Navigate to Chat
            // Since we are in MainActvity tabs, we can use the bottom nav action or findNavController
            // Assuming Chat is R.id.chatFragment
            // We need to switch tab.
            val navController = androidx.navigation.Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
            navController.navigate(R.id.chatFragment)
        }

        actionButton.setOnClickListener {
            if (isDownloaded) {
                if (assetManager.deleteAsset(item.filename)) {
                    Toast.makeText(context, "Deleted ${item.name}", Toast.LENGTH_SHORT).show()
                    adapter.notifyDataSetChanged()
                    dialog.dismiss()
                } else {
                    Toast.makeText(context, "Failed to delete", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Starting download...", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                
                lifecycleScope.launch {
                    assetManager.downloadAsset(item).collect { status ->
                         when(status) {
                             is DownloadStatus.Success -> {
                                 Toast.makeText(context, "Downloaded ${item.name}", Toast.LENGTH_SHORT).show()
                                 adapter.notifyDataSetChanged()
                             }
                             is DownloadStatus.Error -> {
                                 Toast.makeText(context, "Error: ${status.message}", Toast.LENGTH_SHORT).show()
                             }
                             else -> {} 
                         }
                    }
                }
            }
        }
        
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
