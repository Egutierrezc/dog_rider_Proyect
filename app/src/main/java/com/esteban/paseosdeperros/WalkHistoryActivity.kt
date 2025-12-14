package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.esteban.paseosdeperros.databinding.ActivityWalkHistoryBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// Actividad que muestra el historial de paseos para el usuario actual, ya sea Dueño o Paseador.
class WalkHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWalkHistoryBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var walksAdapter: WalkHistoryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWalkHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Historial de Paseos"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        setupRecyclerView()
        // Inicia el proceso de carga, que primero determina el rol del usuario.
        loadUserRoleAndWalks()
    }

    // Configura el RecyclerView y la acción al pulsar sobre un elemento del historial.
    private fun setupRecyclerView() {
        walksAdapter = WalkHistoryAdapter(emptyList(),
            onWalkClicked = { walk ->
                val intent = Intent(this, DetallePaseoActivity::class.java)
                intent.putExtra(DetallePaseoActivity.EXTRA_WALK_ID, walk.id)
                startActivity(intent)
            },
            // La acción de chat no es necesaria en esta pantalla.
            onChatClicked = { /* No-op */ }
        )
        binding.walkHistoryRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@WalkHistoryActivity)
            adapter = walksAdapter
        }
    }

    // Paso 1: Obtiene el rol del usuario actual desde su documento en Firestore.
    private fun loadUserRoleAndWalks() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                val role = document.getString("role")
                // Paso 2: Con el rol obtenido, carga los paseos correspondientes.
                loadWalksForUser(userId, role)
            }
            .addOnFailureListener { 
                Toast.makeText(this, "Error al cargar el rol del usuario", Toast.LENGTH_SHORT).show()
            }
    }

    // Paso 3: Carga los paseos desde Firestore, usando el campo correcto para el filtro según el rol.
    private fun loadWalksForUser(userId: String, role: String?) {
        if (role == null) {
            Toast.makeText(this, "No se pudo determinar el rol del usuario.", Toast.LENGTH_SHORT).show()
            return
        }

        // Determina qué campo de ID usar en la consulta: 'ownerId' para Dueños, 'walkerId' para Paseadores.
        val fieldToQuery = if (role == "Dueño") "ownerId" else "walkerId"

        db.collection("walks")
            .whereEqualTo(fieldToQuery, userId)
            .orderBy("creationTimestamp", Query.Direction.DESCENDING) // Muestra los más recientes primero.
            .get()
            .addOnSuccessListener { documents ->
                val walks = documents.toObjects(Paseo::class.java)
                walksAdapter.updateWalks(walks)
                binding.emptyHistoryView.isVisible = walks.isEmpty()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al cargar el historial: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Gestiona el clic en el botón de retroceso de la barra de acción.
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}