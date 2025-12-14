package com.esteban.paseosdeperros

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.esteban.paseosdeperros.databinding.ItemChatMessageReceivedBinding
import com.esteban.paseosdeperros.databinding.ItemChatMessageSentBinding
import com.google.firebase.auth.FirebaseAuth

/**
 * Adaptador para el RecyclerView de la pantalla de Chat.
 * Su principal característica es que maneja dos tipos de vistas (ViewTypes) diferentes:
 * una para los mensajes enviados por el usuario actual y otra para los mensajes recibidos.
 */
class ChatAdapter(
    private val messages: MutableList<ChatMessage>
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    // Se obtiene el ID del usuario actual una sola vez para comparaciones eficientes.
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // Constantes para identificar los dos tipos de vistas que este adaptador puede crear.
    companion object {
        private const val VIEW_TYPE_SENT = 1
        private const val VIEW_TYPE_RECEIVED = 2
    }

    /**
     * La función clave de este adaptador. Es llamada para cada mensaje en la lista.
     * Compara el senderId del mensaje con el del usuario actual y devuelve el tipo de vista correspondiente.
     */
    override fun getItemViewType(position: Int): Int {
        return if (messages[position].senderId == currentUserId) {
            VIEW_TYPE_SENT
        } else {
            VIEW_TYPE_RECEIVED
        }
    }

    /**
     * Se llama cuando el RecyclerView necesita una nueva vista.
     * Basado en el viewType determinado por getItemViewType, infla el layout correcto
     * (item_chat_message_sent o item_chat_message_received) y crea el ViewHolder apropiado.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_SENT) {
            val binding = ItemChatMessageSentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            SentMessageViewHolder(binding)
        } else {
            val binding = ItemChatMessageReceivedBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            ReceivedMessageViewHolder(binding)
        }
    }

    /**
     * Vincula los datos de un mensaje con la vista correspondiente.
     * Realiza un "cast" (conversión) del holder genérico a su tipo específico (Sent o Received)
     * para poder llamar a su método bind().
     */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = messages[position]
        if (holder.itemViewType == VIEW_TYPE_SENT) {
            (holder as SentMessageViewHolder).bind(message)
        } else {
            (holder as ReceivedMessageViewHolder).bind(message)
        }
    }

    override fun getItemCount() = messages.size

    /**
     * Añade un nuevo mensaje a la lista y notifica al adaptador de forma eficiente
     * que solo se ha insertado un nuevo ítem al final.
     */
    fun addMessage(message: ChatMessage) {
        messages.add(message)
        notifyItemInserted(messages.size - 1)
    }

    /**
     * ViewHolder para los mensajes enviados. Controla la vista 'item_chat_message_sent.xml'.
     */
    inner class SentMessageViewHolder(private val binding: ItemChatMessageSentBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(message: ChatMessage) {
            binding.messageTextView.text = message.text
        }
    }

    /**
     * ViewHolder para los mensajes recibidos. Controla la vista 'item_chat_message_received.xml'.
     */
    inner class ReceivedMessageViewHolder(private val binding: ItemChatMessageReceivedBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(message: ChatMessage) {
            binding.messageTextView.text = message.text
        }
    }
}