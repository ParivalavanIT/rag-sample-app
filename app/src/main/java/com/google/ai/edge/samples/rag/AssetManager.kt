package com.google.ai.edge.samples.rag

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URL

class AssetManager(private val context: Context) {

    private val filesDir = context.filesDir

    fun getAssetPath(filename: String): String {
        return File(filesDir, filename).absolutePath
    }
    
    fun getAssetFile(filename: String): File {
        return File(filesDir, filename)
    }

    fun isAssetReady(filename: String): Boolean {
        return File(filesDir, filename).exists()
    }

    fun areRequiredModelsReady(): Boolean {
        return AssetConfig.REQUIRED_MODELS.all { isAssetReady(it.filename) }
    }

    fun getMissingModels(): List<AssetDefinition> {
        return AssetConfig.REQUIRED_MODELS.filter { !isAssetReady(it.filename) }
    }

    suspend fun downloadAsset(asset: AssetDefinition): Flow<DownloadStatus> = flow {
        val file = File(filesDir, asset.filename)
        
        try {
            emit(DownloadStatus.Started(asset.filename))
            
            // For demo purposes, if URL contains "your-azure-storage-account", we simulate download
            // UNLESS it's the text file, which we can copy from assets as a fallback for the demo
            if (asset.url.contains("your-azure-storage-account")) {
                 if (asset.filename == "sample_context.txt") {
                     // Fallback: Copy from assets for the sample text if URL is not configured
                     context.assets.open("sample_context.txt").use { input ->
                         FileOutputStream(file).use { output ->
                             input.copyTo(output)
                         }
                     }
                     emit(DownloadStatus.Success(asset.filename))
                     return@flow
                 }
                
                // Simulate download for models since we don't have real URLs yet
                // In a real app, remove this simulation block
                var current: Long = 0
                val total = 100
                while (current < total) {
                    kotlinx.coroutines.delay(50) // Simulate network delay
                    current += 5
                    emit(DownloadStatus.Progress(asset.filename, current.toFloat() / total))
                }
                 // Create dummy files for logic verification
                file.createNewFile()
                emit(DownloadStatus.Success(asset.filename))
                
            } else {
                // Real Download Logic
                val url = URL(asset.url)
                val connection = url.openConnection()
                connection.connect()
                val lengthOfFile = connection.contentLength

                val input = BufferedInputStream(url.openStream(), 8192)
                val output = FileOutputStream(file)

                val data = ByteArray(1024)
                var total: Long = 0
                var count: Int
                
                while (input.read(data).also { count = it } != -1) {
                    total += count.toLong()
                    output.write(data, 0, count)
                    if (lengthOfFile > 0) {
                         emit(DownloadStatus.Progress(asset.filename, total.toFloat() / lengthOfFile))
                    }
                }
                
                output.flush()
                output.close()
                input.close()
                emit(DownloadStatus.Success(asset.filename))
            }

        } catch (e: Exception) {
             emit(DownloadStatus.Error(asset.filename, e.message ?: "Unknown error"))
             if (file.exists()) file.delete()
        }
    }.flowOn(Dispatchers.IO)
    fun deleteAsset(filename: String): Boolean {
        val file = File(filesDir, filename)
        return if (file.exists()) {
            file.delete()
        } else {
            false
        }
    }
}

sealed class DownloadStatus {
    data class Started(val filename: String) : DownloadStatus()
    data class Progress(val filename: String, val progress: Float) : DownloadStatus()
    data class Success(val filename: String) : DownloadStatus()
    data class Error(val filename: String, val message: String) : DownloadStatus()
}
