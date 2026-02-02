package com.google.ai.edge.samples.rag

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.recyclerview.widget.RecyclerView
import com.google.ai.edge.samples.rag.databinding.ItemChatMessageBinding

data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

class ChatAdapter(private val messages: List<ChatMessage>) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    class ChatViewHolder(val binding: ItemChatMessageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val binding = ItemChatMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val message = messages[position]
        holder.binding.messageText.text = message.text

        // Dynamic styling for user vs model
        val constraintLayout = holder.binding.root
        val constraintSet = ConstraintSet()
        constraintSet.clone(constraintLayout)
        
        if (message.isUser) {
            // User: Align Right, Primary Color
            constraintSet.clear(R.id.messageText, ConstraintSet.START)
            constraintSet.connect(R.id.messageText, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
            holder.binding.messageText.setBackgroundResource(R.drawable.bg_chat_bubble_user)
            holder.binding.messageText.setTextColor(holder.itemView.context.getColor(R.color.chat_bubble_user_text))
        } else {
            // Model: Align Left, Secondary Color
            constraintSet.clear(R.id.messageText, ConstraintSet.END)
            constraintSet.connect(R.id.messageText, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
            holder.binding.messageText.setBackgroundResource(R.drawable.bg_chat_bubble_model)
            holder.binding.messageText.setTextColor(holder.itemView.context.getColor(R.color.chat_bubble_model_text))
        }
        
        constraintSet.applyTo(constraintLayout)
    }

    override fun getItemCount() = messages.size
}
