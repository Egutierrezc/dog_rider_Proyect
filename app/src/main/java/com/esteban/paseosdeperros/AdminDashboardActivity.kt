package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ActivityAdminDashboardBinding
import com.esteban.paseosdeperros.databinding.DialogImageViewerBinding
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Actividad principal para el administrador, donde se gestionan las solicitudes de los paseadores.
class AdminDashboardActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityAdminDashboardBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var paseadorAdapter: VerificacionPaseadorAdapter
    private val paseadorList = mutableListOf<Paseador>()
    private var currentFilter = "Pendiente"

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupDrawer()
        setupRecyclerView()
        setupClickListeners()
        loadWalkersByStatus(currentFilter)
        loadNavHeaderData()
        setupBackButtonHandler() // SOLUCIÓN: Se llama al nuevo manejador.
    }

    private fun setupDrawer() {
        drawerLayout = binding.drawerLayout
        setSupportActionBar(binding.toolbar)

        toggle = ActionBarDrawerToggle(this, drawerLayout, binding.toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close)
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        binding.navView.setNavigationItemSelectedListener(this)
    }

    private fun loadNavHeaderData() {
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
        
        headerView.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
            drawerLayout.closeDrawer(GravityCompat.START)
        }
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_admin_wallet -> {
                startActivity(Intent(this, AdminWalletActivity::class.java))
            }
            R.id.nav_admin_logout -> {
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

    @Suppress("DEPRECATION")
    private fun setupClickListeners() {
        binding.filterChipGroup.setOnCheckedChangeListener { _, checkedId ->
            currentFilter = when (checkedId) {
                R.id.chipAprobados -> "Verificado"
                R.id.chipRechazados -> "Rechazado"
                else -> "Pendiente"
            }
            loadWalkersByStatus(currentFilter)
        }

        binding.manageUsersButton.setOnClickListener { 
            startActivity(Intent(this, UserManagementActivity::class.java))
        }
    }

    private fun setupRecyclerView() {
        paseadorAdapter = VerificacionPaseadorAdapter(paseadorList,
            onApprove = { paseador -> updateWalkerStatus(paseador, "Verificado") },
            onReject = { paseador -> updateWalkerStatus(paseador, "Rechazado") },
            onViewDocument = { paseador -> viewDocument(paseador) }
        )
        binding.adminRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@AdminDashboardActivity)
            adapter = paseadorAdapter
        }
    }

    private fun loadWalkersByStatus(status: String) {
        binding.emptyView.isVisible = false
        binding.adminRecyclerView.isVisible = true

        db.collection("users")
            .whereEqualTo("role", "Paseador")
            .whereEqualTo("estadoVerificacion", status)
            .get()
            .addOnSuccessListener { documents ->
                val paseadores = documents.toObjects(Paseador::class.java)
                paseadorList.clear()
                paseadorList.addAll(paseadores)
                paseadorAdapter.notifyDataSetChanged()
                binding.emptyView.isVisible = paseadores.isEmpty()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al cargar paseadores: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.emptyView.isVisible = true
            }
    }

    private fun updateWalkerStatus(paseador: Paseador, newStatus: String) {
        db.collection("users").document(paseador.uid)
            .update("estadoVerificacion", newStatus)
            .addOnSuccessListener {
                Toast.makeText(this, "Paseador ${newStatus.lowercase()}", Toast.LENGTH_SHORT).show()
                loadWalkersByStatus(currentFilter)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al actualizar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun viewDocument(paseador: Paseador) {
        if (paseador.idDocumentUrl.isNotEmpty()) {
            val dialogBinding = DialogImageViewerBinding.inflate(LayoutInflater.from(this))
            Glide.with(this).load(paseador.idDocumentUrl).into(dialogBinding.documentImageView)
            AlertDialog.Builder(this)
                .setTitle("Documento de ${paseador.name}")
                .setView(dialogBinding.root)
                .setPositiveButton("Cerrar") { dialog, _ -> dialog.dismiss() }
                .create()
                .show()
        } else {
            Toast.makeText(this, "No se encontró una URL para el documento", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (toggle.onOptionsItemSelected(item)) {
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    /**
     * SOLUCIÓN: Se implementa la forma moderna de manejar el botón "atrás".
     * Se registra un callback que primero verifica si el panel lateral está abierto.
     * Si lo está, lo cierra. Si no, permite que el sistema maneje el evento (cerrar la app).
     */
    private fun setupBackButtonHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    // Si no se llama a super.onBackPressed() aquí, se debe deshabilitar el callback
                    // para evitar un bucle infinito, pero para este caso, simplemente no se hace nada más.
                    // Para cerrar la actividad, se podría llamar a finish().
                    // Como el comportamiento por defecto es lo que queremos, no se necesita más código.
                    if (isEnabled) {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }
}