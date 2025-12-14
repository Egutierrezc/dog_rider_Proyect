package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ActivityInicioPaseadorBinding
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// Pantalla principal para el rol "Paseador". Muestra una lista de paseos disponibles en tiempo real.
class InicioPaseadorActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityInicioPaseadorBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var walksAdapter: WalkHistoryAdapter
    private lateinit var drawerLayout: DrawerLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityInicioPaseadorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        setupDrawer()
        setupRecyclerView()
        loadAvailableWalks()
        loadNavHeaderData()
        setupBackButtonHandler()
    }

    // Configura el panel de navegación lateral (Drawer), la Toolbar y su ícono.
    private fun setupDrawer() {
        drawerLayout = binding.drawerLayout
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "Paseos Disponibles"
        val toggle = ActionBarDrawerToggle(this, drawerLayout, binding.toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close)
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        binding.navView.setNavigationItemSelectedListener(this)

        // Oculta ítems del menú que no son para el rol de Paseador.
        binding.navView.menu.findItem(R.id.nav_my_pets).isVisible = false
    }

    // Gestiona la navegación cuando se pulsa un ítem del menú lateral.
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_profile -> {
                startActivity(Intent(this, ProfileActivity::class.java))
            }
            R.id.nav_walk_history -> {
                startActivity(Intent(this, WalkHistoryActivity::class.java))
            }
            R.id.nav_wallet -> {
                startActivity(Intent(this, WalletActivity::class.java))
            }
            R.id.nav_logout -> {
                auth.signOut()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    // Configura la lista (RecyclerView) y define la acción al pulsar en un paseo o en el botón de chat.
    private fun setupRecyclerView() {
        walksAdapter = WalkHistoryAdapter(emptyList(),
            onWalkClicked = { walk ->
                // Al pulsar en un paseo, se abre la pantalla de detalles.
                val intent = Intent(this, DetallePaseoActivity::class.java)
                intent.putExtra(DetallePaseoActivity.EXTRA_WALK_ID, walk.id)
                startActivity(intent)
            },
            onChatClicked = { walk ->
                // Al pulsar en el chat, se obtienen los datos del otro usuario y se abre la conversación.
                openChatForWalk(walk)
            }
        )
        binding.availableWalksRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@InicioPaseadorActivity)
            adapter = walksAdapter
        }
    }
    
    // Obtiene los datos del otro participante del paseo y abre la pantalla de chat.
    private fun openChatForWalk(walk: Paseo) {
        val currentUserId = auth.currentUser?.uid ?: return
        // Determina quién es el otro usuario en la conversación (el dueño, en este caso).
        val otherUserId = if (currentUserId == walk.ownerId) walk.walkerId else walk.ownerId

        if (otherUserId != null) {
            db.collection("users").document(otherUserId).get().addOnSuccessListener { userDoc ->
                val intent = Intent(this, ChatActivity::class.java).apply {
                    putExtra(ChatActivity.EXTRA_WALK_ID, walk.id)
                    putExtra(ChatActivity.EXTRA_OTHER_USER_NAME, userDoc.getString("name"))
                    putExtra(ChatActivity.EXTRA_OTHER_USER_EMAIL, userDoc.getString("email"))
                    putExtra(ChatActivity.EXTRA_OTHER_USER_IMAGE_URL, userDoc.getString("profileImageUrl"))
                }
                startActivity(intent)
            }
        }
    }

    // Se suscribe a la colección de paseos para recibir actualizaciones en tiempo real.
    private fun loadAvailableWalks() {
        db.collection("walks")
            .whereEqualTo("status", "Solicitado") // Filtra solo los paseos que están esperando un paseador.
            .orderBy("creationTimestamp", Query.Direction.DESCENDING) // Muestra los más recientes primero.
            .addSnapshotListener { snapshots, error -> // Usa addSnapshotListener para una lista reactiva.
                if (error != null) {
                    Toast.makeText(this, "Error al cargar paseos: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                val walks = snapshots?.toObjects(Paseo::class.java) ?: emptyList()
                walksAdapter.updateWalks(walks)
                binding.emptyView.isVisible = walks.isEmpty() // Muestra un mensaje si no hay paseos.
            }
    }

    // Carga los datos del paseador (nombre, email, foto) en la cabecera del panel lateral.
    private fun loadNavHeaderData(){
        val user = auth.currentUser ?: return
        val headerView = binding.navView.getHeaderView(0)
        val navUsername = headerView.findViewById<TextView>(R.id.nav_user_name)
        val navUserEmail = headerView.findViewById<TextView>(R.id.nav_user_email)
        val navProfileImage = headerView.findViewById<ImageView>(R.id.nav_profile_image)

        db.collection("users").document(user.uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    navUsername.text = document.getString("name")
                    navUserEmail.text = document.getString("email")
                    val imageUrl = document.getString("profileImageUrl")
                    if (!imageUrl.isNullOrEmpty()) {
                        Glide.with(this).load(imageUrl).into(navProfileImage)
                    }
                }
            }
    }

    // Controla el comportamiento del botón "atrás" del dispositivo.
    private fun setupBackButtonHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Si el panel lateral está abierto, lo cierra. Si no, cierra la actividad.
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    finish()
                }
            }
        })
    }
}