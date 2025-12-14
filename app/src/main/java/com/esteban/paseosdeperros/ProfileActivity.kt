package com.esteban.paseosdeperros

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ActivityProfileBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

// Actividad donde los usuarios (de cualquier rol) pueden ver y actualizar su información de perfil.
class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var storage: FirebaseStorage
    // Almacena la URI local de la nueva imagen de perfil que el usuario ha seleccionado.
    private var imageUri: Uri? = null

    // Launcher que gestiona el resultado de la selección de imagen de la galería.
    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val data = it.data
            if (data != null) {
                imageUri = data.data
                // Muestra la nueva imagen inmediatamente en la UI.
                binding.profileImageView.setImageURI(imageUri)
                // Inicia automáticamente la subida a Firebase Storage.
                uploadImageToFirebase()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Mi Perfil"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        loadUserProfile()

        // Asigna los listeners para las acciones de la pantalla.
        binding.profileImageView.setOnClickListener { selectImage() }
        binding.saveProfileButton.setOnClickListener { saveUserProfile() }
    }

    // Abre la galería del dispositivo para que el usuario elija una nueva foto de perfil.
    private fun selectImage() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        selectImageLauncher.launch(intent)
    }

    // Carga los datos del usuario actual desde Firestore y los muestra en los campos correspondientes.
    private fun loadUserProfile() {
        val user = auth.currentUser ?: return

        db.collection("users").document(user.uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    binding.nameEditText.setText(document.getString("name"))
                    binding.lastNameEditText.setText(document.getString("lastName"))
                    binding.emailEditText.setText(document.getString("email"))

                    val imageUrl = document.getString("profileImageUrl")
                    if (!imageUrl.isNullOrEmpty()) {
                        // Usa la librería Glide para cargar la imagen de perfil desde la URL de Firebase Storage.
                        Glide.with(this).load(imageUrl).into(binding.profileImageView)
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al cargar el perfil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Inicia el proceso de subir la imagen seleccionada a Firebase Storage.
    private fun uploadImageToFirebase() {
        val user = auth.currentUser ?: return
        if (imageUri == null) return

        // La imagen se guarda en una carpeta "profile_images" con el UID del usuario como nombre de archivo.
        val storageRef = storage.reference.child("profile_images/${user.uid}")
        storageRef.putFile(imageUri!!)
            .addOnSuccessListener { 
                // Una vez subida la imagen, se obtiene su URL de descarga pública.
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    // Con la URL obtenida, se actualiza el documento del usuario en Firestore.
                    updateProfileImageUrl(uri.toString())
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al subir la imagen: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Guarda la nueva URL de la imagen de perfil en el documento del usuario en Firestore.
    private fun updateProfileImageUrl(url: String) {
        val user = auth.currentUser ?: return
        db.collection("users").document(user.uid)
            .update("profileImageUrl", url)
            .addOnSuccessListener { 
                Toast.makeText(this, "Imagen de perfil actualizada", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al guardar la URL de la imagen: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Guarda los cambios en los campos de texto (nombre y apellido) del perfil.
    private fun saveUserProfile() {
        val user = auth.currentUser ?: return
        val name = binding.nameEditText.text.toString().trim()
        val lastName = binding.lastNameEditText.text.toString().trim()

        if (name.isEmpty() || lastName.isEmpty()) {
            Toast.makeText(this, "Nombre y apellido no pueden estar vacíos", Toast.LENGTH_SHORT).show()
            return
        }

        val userUpdates = mapOf(
            "name" to name,
            "lastName" to lastName
        )

        db.collection("users").document(user.uid).update(userUpdates)
            .addOnSuccessListener {
                Toast.makeText(this, "Perfil actualizado con éxito", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al actualizar el perfil: ${e.message}", Toast.LENGTH_SHORT).show()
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