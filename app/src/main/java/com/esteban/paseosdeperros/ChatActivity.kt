package com.esteban.paseosdeperros

import android.content.Context
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ActivityChatBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import de.hdodenhof.circleimageview.CircleImageView

// Actividad que gestiona la pantalla de chat entre dos usuarios dentro del contexto de un paseo.
class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var walkId: String? = null
    private lateinit var chatAdapter: ChatAdapter
    // La lista de mensajes ahora es privada del adaptador, la actividad no necesita conocerla.
    // private val messages = mutableListOf<ChatMessage>()

    // Datos del otro usuario en el chat, recibidos desde la actividad anterior.
    private var otherUserName: String? = null
    private var otherUserEmail: String? = null
    private var otherUserImageUrl: String? = null

    // Constantes para pasar datos a esta actividad de forma segura.
    companion object {
        const val EXTRA_WALK_ID = "extra_walk_id"
        const val EXTRA_OTHER_USER_NAME = "extra_other_user_name"
        const val EXTRA_OTHER_USER_EMAIL = "extra_other_user_email"
        const val EXTRA_OTHER_USER_IMAGE_URL = "extra_other_user_image_url"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        walkId = intent.getStringExtra(EXTRA_WALK_ID)
        otherUserName = intent.getStringExtra(EXTRA_OTHER_USER_NAME)
        otherUserEmail = intent.getStringExtra(EXTRA_OTHER_USER_EMAIL)
        otherUserImageUrl = intent.getStringExtra(EXTRA_OTHER_USER_IMAGE_URL)

        if (walkId == null) {
            Toast.makeText(this, "Error: No se especificó un paseo para el chat.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupToolbar()
        setupRecyclerView()
        setupListeners()
        listenForMessages()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Chat con ${otherUserName ?: "Usuario"}"
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.chat_menu, menu)
        val profileIcon = menu?.findItem(R.id.action_view_profile)?.actionView?.findViewById<CircleImageView>(R.id.profileIcon)
        if (profileIcon != null && !otherUserImageUrl.isNullOrEmpty()) {
            Glide.with(this).load(otherUserImageUrl).into(profileIcon)
        }
        profileIcon?.setOnClickListener { showProfileDialog() }
        return true
    }

    private fun showProfileDialog() {
        AlertDialog.Builder(this)
            .setTitle("Perfil de ${otherUserName ?: "Usuario"}")
            .setMessage("Email: ${otherUserEmail ?: "No disponible"}")
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun setupRecyclerView() {
        // La actividad ya no maneja la lista directamente, se la pasa vacía al adaptador.
        chatAdapter = ChatAdapter(mutableListOf())
        binding.chatRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@ChatActivity).apply { stackFromEnd = true }
            adapter = chatAdapter
        }
    }

    private fun setupListeners() {
        binding.sendButton.setOnClickListener {
            val messageText = binding.messageEditText.text.toString().trim()
            if (messageText.isNotEmpty()) {
                sendMessage(messageText)
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(it.windowToken, 0)
            }
        }
    }

    /**
     * Se suscribe a la subcolección de mensajes para recibir actualizaciones en tiempo real.
     */
    private fun listenForMessages() {
        walkId?.let {
            db.collection("walks").document(it).collection("messages")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) { return@addSnapshotListener }
                    
                    snapshots?.documentChanges?.forEach { change ->
                        if (change.type == DocumentChange.Type.ADDED) {
                            val message = change.document.toObject(ChatMessage::class.java)
                            // SOLUCIÓN LÓGICA: Se utiliza el método del adaptador para una actualización eficiente.
                            // En lugar de modificar la lista aquí y llamar a notifyDataSetChanged(),
                            // se delega la responsabilidad al adaptador, que usará notifyItemInserted().
                            chatAdapter.addMessage(message)
                            // Se hace scroll al último mensaje después de añadirlo.
                            binding.chatRecyclerView.scrollToPosition(chatAdapter.itemCount - 1)
                        }
                    }
                }
        }
    }

    private fun sendMessage(text: String) {
        val currentUserId = auth.currentUser?.uid ?: return
        walkId?.let {
            val messageId = db.collection("walks").document(it).collection("messages").document().id
            val message = ChatMessage(messageId, currentUserId, text, null)
            db.collection("walks").document(it).collection("messages").document(messageId)
                .set(message)
                .addOnSuccessListener { 
                    binding.messageEditText.text.clear() 
                }
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
                true
            }
            R.id.action_view_profile -> {
                showProfileDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}