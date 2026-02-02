package com.google.ai.edge.samples.rag

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.ai.edge.samples.rag.databinding.FragmentDownloadBinding
import kotlinx.coroutines.launch

class DownloadFragment : Fragment() {

    private var _binding: FragmentDownloadBinding? = null
    private val binding get() = _binding!!
    private lateinit var assetManager: AssetManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        assetManager = AssetManager(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Check file status
        updateStatus()

        binding.actionButton.setOnClickListener {
            if (binding.actionButton.text == "Continue") {
                findNavController().navigate(R.id.action_download_to_chat)
            } else {
                startDownloads()
            }
        }
    }

    private fun updateStatus() {
        if (assetManager.areRequiredModelsReady()) {
            binding.statusText.text = "All required models are ready!"
            binding.overallProgressBar.progress = 100
            binding.actionButton.text = "Continue"
            binding.actionButton.isEnabled = true
        } else {
            val missing = assetManager.getMissingModels().size
            val total = AssetConfig.REQUIRED_MODELS.size
            binding.statusText.text = "$missing / $total models missing."
            binding.actionButton.text = "Download Models"
        }
    }

    private fun startDownloads() {
        binding.actionButton.isEnabled = false
        val missingAssets = assetManager.getMissingModels()
        val totalAssets = missingAssets.size
        var completedAssets = 0
        
        if (missingAssets.isEmpty()) {
            updateStatus()
            return
        }

        lifecycleScope.launch {
            missingAssets.forEach { asset ->
                assetManager.downloadAsset(asset).collect { status ->
                    when (status) {
                        is DownloadStatus.Started -> {
                           binding.statusText.text = "Downloading ${asset.filename}..."
                        }
                        is DownloadStatus.Progress -> {
                            // Simple logic: just show progress of current file
                            // In a real app we might want aggregated progress
                            val percent = (status.progress * 100).toInt()
                            binding.overallProgressBar.progress = percent
                        }
                        is DownloadStatus.Success -> {
                            completedAssets++
                            if (completedAssets == totalAssets) {
                                updateStatus() // Will set button to Continue
                            }
                        }
                        is DownloadStatus.Error -> {
                            Toast.makeText(context, "Error: ${status.message}", Toast.LENGTH_SHORT).show()
                            binding.actionButton.isEnabled = true
                            binding.statusText.text = "Download failed."
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
