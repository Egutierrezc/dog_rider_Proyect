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
import com.esteban.paseosdeperros.databinding.ActivityRegistroPaseadorBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

/**
 * Actividad que gestiona el formulario de registro para nuevos usuarios de tipo "Paseador".
 * Este flujo es más complejo que el del dueño, ya que requiere la subida de un documento de identidad.
 */
class RegistroPaseadorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistroPaseadorBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var storage: FirebaseStorage
    // Almacena la URI local del archivo de imagen seleccionado por el usuario.
    private var imageUri: Uri? = null

    // Launcher moderno que gestiona el resultado del selector de archivos (la galería de imágenes).
    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val data = it.data
            if (data != null) {
                imageUri = data.data
                // Si el usuario selecciona una imagen, se guarda su URI y se muestra una vista previa.
                binding.documentPreviewImageView.setImageURI(imageUri)
                binding.documentPreviewImageView.visibility = View.VISIBLE
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegistroPaseadorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Registro para Paseadores"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        binding.uploadDocumentButton.setOnClickListener { selectImage() }
        binding.createAccountButton.setOnClickListener { registerUser() }
    }

    // Abre la galería del dispositivo para que el usuario seleccione una imagen.
    private fun selectImage() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        selectImageLauncher.launch(intent)
    }

    /**
     * Orquesta el proceso completo de registro del paseador en varios pasos.
     */
    private fun registerUser() {
        val name = binding.nameEditText.text.toString().trim()
        val lastName = binding.lastNameEditText.text.toString().trim()
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        // 1. Validación de campos: se asegura que todos los datos y la imagen estén presentes.
        if (name.isEmpty() || lastName.isEmpty() || email.isEmpty() || password.isEmpty() || imageUri == null) {
            Toast.makeText(this, "Por favor, complete todos los campos y suba el documento", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        // 2. Creación en Firebase Authentication: se crea la cuenta con email y contraseña.
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // 3. Si la autenticación es exitosa, se procede a subir el documento a Storage.
                    uploadDocumentAndSaveUser(name, lastName, email)
                } else {
                    handleRegistrationError(task.exception?.message)
                }
            }
    }
    
    /**
     * Sube la imagen del documento a Firebase Storage.
     */
    private fun uploadDocumentAndSaveUser(name: String, lastName: String, email: String) {
        val user = auth.currentUser!!
        // Se crea una referencia en Storage usando el UID del usuario para asegurar un nombre de archivo único.
        val storageRef = storage.reference.child("id_documents/${user.uid}")
        storageRef.putFile(imageUri!!)
            .addOnSuccessListener { 
                // 4. Si la subida tiene éxito, se obtiene la URL pública de descarga del archivo.
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    // 5. Con la URL del documento en mano, se procede a guardar el perfil completo en Firestore.
                    saveUserInFirestore(name, lastName, email, uri.toString())
                }
            }
            .addOnFailureListener { e -> handleRegistrationError(e.message) }
    }

    /**
     * Guarda la información completa del perfil del paseador en la colección "users" de Firestore.
     */
    private fun saveUserInFirestore(name: String, lastName: String, email: String, documentUrl: String) {
        val user = auth.currentUser!!
        val userMap = hashMapOf(
            "uid" to user.uid,
            "name" to name,
            "lastName" to lastName,
            "email" to email,
            "role" to "Paseador",
            "idDocumentUrl" to documentUrl,
            "estadoVerificacion" to "Pendiente" // El estado inicial de todo paseador es "Pendiente" de revisión.
        )

        db.collection("users").document(user.uid)
            .set(userMap)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "¡Cuenta de paseador creada! Su cuenta será revisada.", Toast.LENGTH_LONG).show()
                // 6. Se cierra la sesión para forzar un inicio de sesión manual.
                auth.signOut()
                finish() // Se vuelve a la pantalla de Login.
            }
            .addOnFailureListener { e -> handleRegistrationError(e.message) }
    }

    /**
     * Centraliza el manejo de errores para todo el flujo de registro.
     */
    private fun handleRegistrationError(message: String?) {
        binding.progressBar.visibility = View.GONE
        Toast.makeText(this, "Error en el registro: $message", Toast.LENGTH_SHORT).show()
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