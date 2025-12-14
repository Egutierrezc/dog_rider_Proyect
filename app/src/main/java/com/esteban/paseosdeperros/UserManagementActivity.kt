package com.esteban.paseosdeperros

import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.esteban.paseosdeperros.databinding.ActivityUserManagementBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions

/**
 * Actividad para que el administrador vea y gestione todos los usuarios de la plataforma.
 * La funcionalidad principal es la eliminación segura de usuarios a través de una Cloud Function.
 */
class UserManagementActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserManagementBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var functions: FirebaseFunctions
    private lateinit var userAdapter: UserManagementAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserManagementBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        db = FirebaseFirestore.getInstance()
        // Se especifica la región para asegurar que la llamada llegue al lugar correcto.
        functions = FirebaseFunctions.getInstance("us-central1") 

        setupRecyclerView()
        loadAllUsers()
    }

    private fun setupRecyclerView() {
        userAdapter = UserManagementAdapter(mutableListOf()) { user ->
            showDeleteConfirmationDialog(user)
        }
        binding.usersRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@UserManagementActivity)
            adapter = userAdapter
        }
    }

    private fun loadAllUsers() {
        db.collection("users").get()
            .addOnSuccessListener { documents ->
                val users = documents.toObjects(Paseador::class.java)
                userAdapter.updateUserList(users)
                binding.emptyUsersView.isVisible = users.isEmpty()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al cargar usuarios: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showDeleteConfirmationDialog(user: Paseador) {
        AlertDialog.Builder(this)
            .setTitle("Confirmar Eliminación Completa")
            .setMessage("¿Estás seguro de que quieres eliminar a ${user.name} ${user.lastName}? Esta acción es irreversible y borrará al usuario de Authentication y Firestore.")
            .setPositiveButton("Eliminar") { _, _ -> deleteUser(user.uid) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /**
     * SOLUCIÓN LÓGICA: Llama a la Cloud Function "deleteUser" para realizar un borrado seguro y completo.
     * En lugar de borrar desde el cliente (lo cual es inseguro), se delega la responsabilidad al backend.
     * La función en la nube se encarga de borrar al usuario de Authentication y de Firestore.
     */
    private fun deleteUser(uidToDelete: String) {
        binding.progressBar.isVisible = true
        val data = hashMapOf("uid" to uidToDelete)

        functions
            .getHttpsCallable("deleteUser")
            .call(data)
            .addOnSuccessListener { 
                binding.progressBar.isVisible = false
                Toast.makeText(this, "Usuario eliminado correctamente.", Toast.LENGTH_SHORT).show()
                loadAllUsers() // Recarga la lista para reflejar la eliminación.
            }
            .addOnFailureListener { e ->
                binding.progressBar.isVisible = false
                Toast.makeText(this, "Error al eliminar usuario: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}