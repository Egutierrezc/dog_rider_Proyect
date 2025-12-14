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
import com.esteban.paseosdeperros.databinding.ActivityAnadirMascotaBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

// Actividad que gestiona el formulario para que un Dueño añada una nueva mascota a su perfil.
class AnadirMascotaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAnadirMascotaBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var storage: FirebaseStorage
    // Almacena la URI local del archivo de imagen seleccionado por el usuario.
    private var imageUri: Uri? = null 

    // Launcher que gestiona el resultado de la selección de imagen de la galería.
    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            imageUri = it.data?.data
            // Muestra la imagen seleccionada como vista previa.
            binding.petImageView.setImageURI(imageUri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAnadirMascotaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Añadir Mascota"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        binding.addPetImageButton.setOnClickListener { selectImage() }
        binding.savePetButton.setOnClickListener { savePet() }
    }

    // Abre la galería del dispositivo para que el usuario seleccione una imagen.
    private fun selectImage() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        selectImageLauncher.launch(intent)
    }

    // Orquesta el proceso completo para guardar la nueva mascota.
    private fun savePet() {
        val name = binding.petNameEditText.text.toString().trim()
        val breed = binding.petBreedEditText.text.toString().trim()
        val age = binding.petAgeEditText.text.toString().toIntOrNull() ?: 0

        // 1. Validación de campos: se asegura que todos los datos y la imagen estén presentes.
        if (name.isEmpty() || breed.isEmpty() || age <= 0 || imageUri == null) {
            Toast.makeText(this, "Por favor, complete todos los campos y seleccione una imagen", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        // 2. Se inicia el proceso subiendo primero la imagen a Firebase Storage.
        uploadImageAndSavePet(name, breed, age)
    }

    // Sube la imagen a Storage y, si tiene éxito, continúa para guardar los datos en Firestore.
    private fun uploadImageAndSavePet(name: String, breed: String, age: Int) {
        val petId = UUID.randomUUID().toString() // Genera un ID único para la nueva mascota.
        val storageRef = storage.reference.child("pet_images/$petId")

        // 3. Sube el archivo de la imagen seleccionada.
        storageRef.putFile(imageUri!!)
            .addOnSuccessListener { 
                // 4. Si la subida es exitosa, obtiene la URL de descarga pública.
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    // 5. Con la URL en mano, se guarda el documento completo de la mascota en Firestore.
                    savePetDocument(petId, name, breed, age, uri.toString())
                }
            }
            .addOnFailureListener { e -> handleSaveError(e.message) }
    }

    // Guarda el objeto Mascota en la subcolección "pets" del usuario actual.
    private fun savePetDocument(petId: String, name: String, breed: String, age: Int, imageUrl: String) {
        val newPet = Mascota(petId, name, breed, age, imageUrl)
        val userId = auth.currentUser!!.uid
        
        // El documento de la mascota se guarda dentro de la subcolección del usuario.
        db.collection("users").document(userId).collection("pets").document(petId)
            .set(newPet)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Mascota añadida con éxito", Toast.LENGTH_SHORT).show()
                finish() // Cierra la actividad y vuelve a la lista de mascotas.
            }
            .addOnFailureListener { e -> handleSaveError(e.message) }
    }

    // Centraliza el manejo de errores para el proceso de guardado.
    private fun handleSaveError(message: String?) {
        binding.progressBar.visibility = View.GONE
        Toast.makeText(this, "Error al guardar la mascota: $message", Toast.LENGTH_SHORT).show()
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