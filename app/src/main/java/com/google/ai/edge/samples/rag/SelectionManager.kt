package com.google.ai.edge.samples.rag

object SelectionManager {
    var selectedFile: String? = null

    fun set(filename: String) {
        selectedFile = filename
    }

    fun clear() {
        selectedFile = null
    }
    
    fun isSelected(filename: String): Boolean = selectedFile == filename
}
