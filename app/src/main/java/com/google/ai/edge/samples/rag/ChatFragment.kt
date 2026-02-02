package com.google.ai.edge.samples.rag

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.appcompat.app.AlertDialog
import com.google.ai.edge.samples.rag.databinding.FragmentChatBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.guava.await

class ChatFragment : Fragment() {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!

    private val messages = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter
    private lateinit var ragPipeline: RagPipeline
    private lateinit var assetManager: AssetManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        assetManager = AssetManager(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ChatAdapter(messages)
        val layoutManager = LinearLayoutManager(context)
        layoutManager.stackFromEnd = true
        binding.chatRecyclerView.layoutManager = layoutManager
        binding.chatRecyclerView.adapter = adapter

        updateSelectorText()
        binding.modelSelector.setOnClickListener {
            showDocumentSelectionDialog()
        }

        initializePipeline()

        binding.sendButton.setOnClickListener {
            val text = binding.messagetInput.text.toString()
            if (text.isNotBlank()) {
                sendMessage(text)
                binding.messagetInput.text?.clear()
            }
        }
    }

    private fun updateSelectorText() {
        val selectedFile = SelectionManager.selectedFile
        binding.modelSelector.text = if (selectedFile != null) AssetConfig.DATA_CATALOGUE.find { it.filename == selectedFile }?.name ?: "Default Context" else "Default Context"
    }

    private fun showDocumentSelectionDialog() {
        val downloadedAssets = AssetConfig.DATA_CATALOGUE.filter { assetManager.isAssetReady(it.filename) }
        val assetNames = downloadedAssets.map { it.name }.toTypedArray()
        val checkedItem = downloadedAssets.indexOfFirst { SelectionManager.isSelected(it.filename) }

        AlertDialog.Builder(requireContext())
            .setTitle("Select Context Document")
            .setSingleChoiceItems(assetNames, checkedItem) { dialog, which ->
                val asset = downloadedAssets[which]
                SelectionManager.set(asset.filename)
                updateSelectorText()
                initializePipeline()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private var isMemoryLoaded = false

    private fun initializePipeline() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                if (!::ragPipeline.isInitialized) {
                    withContext(Dispatchers.Main) {
                        if (isAdded) Toast.makeText(requireContext(), "Initializing AI Engine...", Toast.LENGTH_SHORT).show()
                    }
                    ragPipeline = RagPipeline(
                        requireActivity().application,
                        modelPath = assetManager.getAssetPath(AssetConfig.GEMMA_MODEL_FILENAME),
                        tokenizerPath = assetManager.getAssetPath(AssetConfig.TOKENIZER_FILENAME),
                        embeddingModelPath = assetManager.getAssetPath(AssetConfig.EMBEDDING_MODEL_FILENAME)
                    )
                }

                val ready = ragPipeline.initialize().await()

                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        if (ready) Toast.makeText(requireContext(), "AI Engine Ready", Toast.LENGTH_SHORT).show()
                        else Toast.makeText(requireContext(), "AI Engine Error Check Files", Toast.LENGTH_LONG).show()
                    }
                }

                if (ready) {
                    isMemoryLoaded = false // Force reload
                    auditAppFiles() // Check files before memorizing

                    val selectedFile = SelectionManager.selectedFile
                    if (selectedFile != null) {
                        val file = assetManager.getAssetFile(selectedFile)
                        if (file.exists()) {
                            ragPipeline.memorizeChunks(requireContext(), file)
                            isMemoryLoaded = true
                        }
                    } else {
                        // Load default - ALWAYS FORCE REFRESH to catch user edits
                        val defaultFile = assetManager.getAssetFile(AssetConfig.KNOWLEDGE_BASE_FILENAME)
                        requireContext().assets.open(AssetConfig.KNOWLEDGE_BASE_FILENAME).use { input ->
                            java.io.FileOutputStream(defaultFile).use { output -> input.copyTo(output) }
                        }
                        if (defaultFile.exists()) {
                            ragPipeline.memorizeChunks(requireContext(), defaultFile)
                            isMemoryLoaded = true
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (isAdded) Toast.makeText(requireContext(), "Init Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun auditAppFiles() {
        try {
            val filesDir = requireContext().filesDir
            Log.d("FILE_AUDIT", "--- Application Files Directory Contents ---")
            filesDir.listFiles()?.forEach { file ->
                Log.d("FILE_AUDIT", "File: ${file.name} (Size: ${file.length()} bytes)")
            }
            Log.d("FILE_AUDIT", "---------------------------------------------")
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun sendMessage(text: String) {
        addMessage(text, true) // User message

        // Add placeholder bubble for AI response
        val aiMessageIndex = messages.size
        addMessage("...", false)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val fullResponse = ragPipeline.generateResponse(text) { partial, _ ->
                    // Streaming callback
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
                        if (isAdded && partial.text.isNotEmpty()) {
                            messages[aiMessageIndex] = ChatMessage(partial.text, false)
                            adapter.notifyItemChanged(aiMessageIndex)
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        messages[aiMessageIndex] = ChatMessage(fullResponse, false)
                        adapter.notifyItemChanged(aiMessageIndex)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        messages[aiMessageIndex] = ChatMessage("Error: ${e.message}", false)
                        adapter.notifyItemChanged(aiMessageIndex)
                    }
                }
            }
        }
    }

    private fun addMessage(text: String, isUser: Boolean) {
        messages.add(ChatMessage(text, isUser))
        adapter.notifyItemInserted(messages.size - 1)
        binding.chatRecyclerView.scrollToPosition(messages.size - 1)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
