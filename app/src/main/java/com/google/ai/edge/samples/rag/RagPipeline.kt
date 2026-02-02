package com.google.ai.edge.samples.rag

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.ai.edge.localagents.rag.chains.ChainConfig
import com.google.ai.edge.localagents.rag.chains.RetrievalAndInferenceChain
import com.google.ai.edge.localagents.rag.memory.DefaultSemanticTextMemory
import com.google.ai.edge.localagents.rag.memory.SqliteVectorStore
import com.google.ai.edge.localagents.rag.models.AsyncProgressListener
import com.google.ai.edge.localagents.rag.models.Embedder
import com.google.ai.edge.localagents.rag.models.GemmaEmbeddingModel
import com.google.ai.edge.localagents.rag.models.GeminiEmbedder
import com.google.ai.edge.localagents.rag.models.LanguageModelResponse
import com.google.ai.edge.localagents.rag.models.MediaPipeLlmBackend
import com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions
import com.google.ai.edge.localagents.rag.models.LanguageModelRequest
import com.google.ai.edge.localagents.rag.prompt.PromptBuilder
import com.google.ai.edge.localagents.rag.retrieval.RetrievalConfig
import com.google.ai.edge.localagents.rag.retrieval.RetrievalConfig.TaskType
import com.google.ai.edge.localagents.rag.retrieval.RetrievalRequest
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.guava.await

/** The RAG pipeline for LLM generation. */
class RagPipeline(
    private val application: Application,
    private val modelPath: String,
    private val tokenizerPath: String,
    private val embeddingModelPath: String
) {
  private val mediaPipeLanguageModelOptions: LlmInferenceOptions =
    LlmInferenceOptions.builder()
      .setModelPath(modelPath)
      .setPreferredBackend(LlmInference.Backend.CPU)
      .setMaxTokens(2048)
      .build()
    
  private val mediaPipeLanguageModelSessionOptions: LlmInferenceSession.LlmInferenceSessionOptions =
    LlmInferenceSession.LlmInferenceSessionOptions.builder()
      .setTemperature(0.7f)
      .setTopP(0.9f)
      .setTopK(40)
      .build()
      
  private val mediaPipeLanguageModel: MediaPipeLlmBackend =
    MediaPipeLlmBackend(
      application.applicationContext, mediaPipeLanguageModelOptions,
      mediaPipeLanguageModelSessionOptions
    )

  private val embedder: Embedder<String> = if (COMPUTE_EMBEDDINGS_LOCALLY) {
    GemmaEmbeddingModel(embeddingModelPath, tokenizerPath, false)
  } else {
    GeminiEmbedder(GEMINI_EMBEDDING_MODEL, GEMINI_API_KEY)
  }

  private val isInitializing = AtomicBoolean(false)
  private val isInitialized = AtomicBoolean(false)
  private var initializationFuture: com.google.common.util.concurrent.ListenableFuture<Boolean>? = null

  // Change DB name to force a clean refresh of embeddings with the new separator
  private val vectorStoreDbPath = application.getDatabasePath("rag_vector_store_v4.db").absolutePath
  
  private val config = ChainConfig.create(
    mediaPipeLanguageModel, PromptBuilder(PROMPT_TEMPLATE),
    DefaultSemanticTextMemory(SqliteVectorStore(768, vectorStoreDbPath), embedder)
  )
  private val retrievalAndInferenceChain = RetrievalAndInferenceChain(config)

  fun initialize(): com.google.common.util.concurrent.ListenableFuture<Boolean> {
    if (isInitialized.get() || isInitializing.get()) {
        return initializationFuture!!
    }
    
    isInitializing.set(true)
    Log.d(TAG, "RagPipeline: Starting initialization (CPU mode)...")
    validateModelFiles()
    
    val future = mediaPipeLanguageModel.initialize()
    initializationFuture = future
    
    Futures.addCallback(
      future,
      object : FutureCallback<Boolean> {
        override fun onSuccess(result: Boolean) {
          Log.d(TAG, "RagPipeline: Engine initialized successfully (Result: $result)")
          isInitialized.set(result)
          isInitializing.set(false)
        }
        override fun onFailure(t: Throwable) {
          Log.e(TAG, "RagPipeline: Engine initialization FAILED", t)
          isInitializing.set(false)
        }
      },
      Executors.newSingleThreadExecutor(),
    )
    return future
  }

  private fun validateModelFiles() {
    val files = mapOf("LLM" to modelPath, "Tokenizer" to tokenizerPath, "Embedding" to embeddingModelPath)
    files.forEach { (name, path) ->
        val f = File(path)
        if (f.exists()) {
            Log.d(TAG, "VALIDATION: $name found at $path (Size: ${f.length() / 1024} KB)")
        } else {
            Log.e(TAG, "VALIDATION ERROR: $name NOT FOUND at $path")
        }
    }
  }

  fun memorizeChunks(context: Context, file: File) {
    Log.d(TAG, "RagPipeline: Memorizing chunks from ${file.name}")
    val reader = BufferedReader(InputStreamReader(java.io.FileInputStream(file)))
    val sb = StringBuilder()
    val largeChunks = mutableListOf<String>()
    generateSequence { reader.readLine() }
      .forEach { line ->
        if (line.startsWith(CHUNK_SEPARATOR)) {
          if (sb.isNotEmpty()) largeChunks.add(sb.toString())
          sb.clear()
          sb.append(line.removePrefix(CHUNK_SEPARATOR).trim())
        } else {
          sb.append(" ")
          sb.append(line)
        }
      }
    if (sb.isNotEmpty()) largeChunks.add(sb.toString())
    reader.close()

    val texts = mutableListOf<String>()
    largeChunks.forEach { largeChunk ->
        val words = largeChunk.split(Regex("\\s+")).filter { it.isNotBlank() }
        val CHUNK_SIZE = 120
        val CHUNK_OVERLAP = 25
        if (words.size <= CHUNK_SIZE) {
            texts.add(words.joinToString(" "))
        } else {
            val subChunks = words.windowed(CHUNK_SIZE, CHUNK_SIZE - CHUNK_OVERLAP, partialWindows = true)
                .map { it.joinToString(" ") }
            texts.addAll(subChunks)
        }
    }
    if (texts.isNotEmpty()) {
      if (config.semanticMemory.isPresent) {
          Log.d(TAG, "RagPipeline: Recording ${texts.size} items to memory...")
          val future = config.semanticMemory.get().recordBatchedMemoryItems(ImmutableList.copyOf(texts))
          future?.get()
          Log.d(TAG, "RagPipeline: Memorization complete")
      } else {
          Log.e(TAG, "RagPipeline: Semantic Memory NOT AVAILABLE")
      }
    }
  }

  suspend fun generateResponse(
    prompt: String,
    callback: AsyncProgressListener<LanguageModelResponse>?,
  ): String =
    coroutineScope {
      Log.d(TAG, "RagPipeline: generateResponse called")
      try {
        val future = if (initializationFuture == null) initialize() else initializationFuture!!
        val ready = future.await()
        if (!ready) return@coroutineScope "Error: AI engine failed to initialize. Check your model files."
      } catch (e: Exception) {
        Log.e(TAG, "RagPipeline: Initialization await failed", e)
        return@coroutineScope "Error: Initializing AI engine failed: ${e.message}"
      }

      val retrievalRequest = RetrievalRequest.create(
          prompt,
          RetrievalConfig.create(5, 0.35f, TaskType.RETRIEVAL_QUERY)
      )
      
      try {
        Log.d(TAG, "RagPipeline: Invoking RAG chain...")
        // Explicitly check retrieval if possible, but at least we'll log the final chain result
        val result = retrievalAndInferenceChain.invoke(retrievalRequest, callback).await()
        
        Log.d(TAG, "RagPipeline: Chain invocation successful.")
        // Note: We can't easily see the "Internal" prompt without custom PromptBuilder, 
        // but the logs in the chain should show retrieval items if we check MediaPipe logs.
        
        return@coroutineScope if (result.text.isBlank()) {
            "I'm sorry, I couldn't find relevant information in the uploaded context."
        } else {
            result.text
        }
      } catch (e: Exception) {
        Log.e(TAG, "RagPipeline: Generation failed", e)
        "Error: ${e.message}"
      }
    }

  companion object {
    private const val TAG = "RagPipeline"
    private const val COMPUTE_EMBEDDINGS_LOCALLY = true
    private const val CHUNK_SEPARATOR = "<chunk_splitter>"
    private const val GEMINI_EMBEDDING_MODEL = "models/text-embedding-004"
    private const val GEMINI_API_KEY = "..."

    private const val PROMPT_TEMPLATE: String = """You are an assistant for question-answering tasks.
Your knowledge is strictly limited to the following information:
---
{0}
---
Use the information above to answer the following question: "{1}"

Follow these rules:
- If the user's query is a greeting (like "Hi", "Hello", etc.), respond with a friendly greeting and ask how you can help. Do not use the information above.
- Be concise, professional, and factual.
- If the answer is not in the provided information, say "I don't have that information in the provided context."
- Do not use any external knowledge.
"""
  }
}
