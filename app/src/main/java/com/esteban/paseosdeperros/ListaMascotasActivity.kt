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
import com.esteban.paseosdeperros.databinding.ActivityListaMascotasBinding
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Pantalla principal para el rol "Dueño". Muestra la lista de sus mascotas registradas.
class ListaMascotasActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityListaMascotasBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var petAdapter: MascotaAdapter
    private lateinit var drawerLayout: DrawerLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListaMascotasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        setupDrawer()
        setupRecyclerView()
        setupClickListeners()
        loadNavHeaderData()
        setupBackButtonHandler()
    }

    // Configura el panel de navegación lateral (Drawer) y la Toolbar.
    private fun setupDrawer() {
        drawerLayout = binding.drawerLayout
        setSupportActionBar(binding.toolbar)
        val toggle = ActionBarDrawerToggle(this, drawerLayout, binding.toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close)
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()
        binding.navView.setNavigationItemSelectedListener(this)

        // Oculta ítems del menú que no son relevantes para el rol de Dueño.
        binding.navView.menu.findItem(R.id.nav_wallet).isVisible = false
    }

    // Se llama cada vez que la actividad vuelve a estar en primer plano.
    // Es el lugar ideal para recargar la lista de mascotas, asegurando que siempre esté actualizada.
    override fun onResume() {
        super.onResume()
        loadPets()
    }
    
    // Asigna las acciones a los botones flotantes (FABs) de la pantalla.
    private fun setupClickListeners() {
        // Botón para añadir una nueva mascota.
        binding.addPetFab.setOnClickListener {
            startActivity(Intent(this, AnadirMascotaActivity::class.java))
        }
        // Botón para iniciar el flujo de solicitud de un nuevo paseo.
        binding.requestWalkButton.setOnClickListener {
            startActivity(Intent(this, SolicitarPaseoActivity::class.java))
        }
    }

    // Gestiona la navegación del menú lateral.
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_my_pets -> drawerLayout.closeDrawer(GravityCompat.START) // Ya estamos aquí, solo cierra el panel.
            R.id.nav_profile -> startActivity(Intent(this, ProfileActivity::class.java))
            R.id.nav_walk_history -> startActivity(Intent(this, WalkHistoryActivity::class.java))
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

    // Configura la lista (RecyclerView) y define las acciones para editar o eliminar una mascota.
    private fun setupRecyclerView() {
        petAdapter = MascotaAdapter(mutableListOf(),
            onEdit = { mascota ->
                val intent = Intent(this, EditarMascotaActivity::class.java)
                intent.putExtra(EditarMascotaActivity.EXTRA_PET_ID, mascota.id)
                startActivity(intent)
            },
            onDelete = { mascota ->
                deletePet(mascota)
            }
        )
        binding.petsRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@ListaMascotasActivity)
            adapter = petAdapter
        }
    }

    // Obtiene la lista de mascotas del usuario actual desde su subcolección en Firestore.
    private fun loadPets() {
        val currentUser = auth.currentUser ?: return
        db.collection("users").document(currentUser.uid).collection("pets")
            .get()
            .addOnSuccessListener { documents ->
                val mascotas = documents.toObjects(Mascota::class.java)
                petAdapter.updatePets(mascotas)

                // Gestiona la visibilidad de los elementos de la UI dependiendo de si la lista está vacía o no.
                binding.emptyView.isVisible = mascotas.isEmpty()
                binding.petsRecyclerView.isVisible = mascotas.isNotEmpty()
                binding.requestWalkButton.isVisible = mascotas.isNotEmpty() // El botón de solicitar paseo solo aparece si hay mascotas.
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al cargar las mascotas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Elimina el documento de una mascota específica de la subcolección del usuario.
    private fun deletePet(mascota: Mascota) {
        val currentUser = auth.currentUser ?: return
        db.collection("users").document(currentUser.uid).collection("pets").document(mascota.id)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Mascota eliminada", Toast.LENGTH_SHORT).show()
                loadPets() // Recarga la lista para reflejar la eliminación.
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al eliminar la mascota: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Carga los datos del usuario (nombre, email, foto) en la cabecera del panel lateral.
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