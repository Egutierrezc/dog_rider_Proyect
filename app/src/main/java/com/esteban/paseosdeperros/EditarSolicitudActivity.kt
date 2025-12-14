package com.esteban.paseosdeperros

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.esteban.paseosdeperros.databinding.ActivityEditarSolicitudBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

/**
 * Actividad que permite a un paseador cuya solicitud fue rechazada
 * subir un nuevo documento de identidad para una nueva revisión.
 */
class EditarSolicitudActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditarSolicitudBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var storage: FirebaseStorage
    private var imageUri: Uri? = null

    // Launcher que gestiona el resultado del selector de archivos (la galería de imágenes).
    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            imageUri = it.data?.data
            binding.documentPreviewImageView.setImageURI(imageUri)
            binding.documentPreviewImageView.visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditarSolicitudBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        binding.uploadNewDocumentButton.setOnClickListener { selectImage() }
        binding.resubmitButton.setOnClickListener { resubmitApplication() }
    }

    private fun selectImage() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        selectImageLauncher.launch(intent)
    }

    /**
     * Orquesta el proceso para reenviar la solicitud.
     */
    private fun resubmitApplication() {
        if (imageUri == null) {
            Toast.makeText(this, "Por favor, selecciona una nueva imagen del documento", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE
        binding.resubmitButton.isEnabled = false

        // 1. Sube la nueva imagen a Firebase Storage, sobrescribiendo la anterior.
        uploadNewDocument()
    }

    private fun uploadNewDocument() {
        val userId = auth.currentUser?.uid ?: return
        val storageRef = storage.reference.child("id_documents/$userId")

        storageRef.putFile(imageUri!!)
            .addOnSuccessListener {
                // 2. Si la subida es exitosa, obtiene la nueva URL de descarga.
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    // 3. Actualiza el documento del usuario con la nueva URL y cambia el estado a "Pendiente".
                    updateUserDocument(uri.toString())
                }
            }
            .addOnFailureListener { e -> handleResubmitError(e.message) }
    }

    private fun updateUserDocument(newDocumentUrl: String) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId)
            .update(mapOf(
                "idDocumentUrl" to newDocumentUrl,
                "estadoVerificacion" to "Pendiente"
            ))
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Solicitud reenviada con éxito. Será revisada nuevamente.", Toast.LENGTH_LONG).show()
                // 4. Redirige de vuelta a la pantalla de estado de verificación.
                val intent = Intent(this, EstadoVerificacionActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .addOnFailureListener { e -> handleResubmitError(e.message) }
    }

    private fun handleResubmitError(message: String?) {
        binding.progressBar.visibility = View.GONE
        binding.resubmitButton.isEnabled = true
        Toast.makeText(this, "Error al reenviar la solicitud: $message", Toast.LENGTH_SHORT).show()
    }
    
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}