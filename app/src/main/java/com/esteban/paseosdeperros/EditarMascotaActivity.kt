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
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ActivityEditarMascotaBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

/**
 * Actividad que gestiona el formulario para editar la información de una mascota existente.
 */
class EditarMascotaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditarMascotaBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var storage: FirebaseStorage
    private var petId: String? = null
    private var imageUri: Uri? = null       // Almacena la URI si el usuario selecciona una nueva imagen.
    private var existingPhotoUrl: String? = null // Almacena la URL de la imagen actual de la mascota.

    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            imageUri = it.data?.data
            binding.petImageView.setImageURI(imageUri) // Muestra la vista previa de la nueva imagen.
        }
    }

    companion object {
        const val EXTRA_PET_ID = "extra_pet_id" // Clave para pasar el ID de la mascota a esta actividad.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditarMascotaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        petId = intent.getStringExtra(EXTRA_PET_ID)
        if (petId == null) {
            Toast.makeText(this, "Error: No se especificó una mascota para editar.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Editar Mascota"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        storage = FirebaseStorage.getInstance()

        loadPetData()

        binding.addPetImageButton.setOnClickListener { selectImage() }
        binding.savePetButton.setOnClickListener { savePet() }
    }

    private fun selectImage() {
        val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
        selectImageLauncher.launch(intent)
    }

    /**
     * Carga los datos actuales de la mascota desde Firestore y los muestra en el formulario.
     */
    private fun loadPetData() {
        val userId = auth.currentUser!!.uid
        db.collection("users").document(userId).collection("pets").document(petId!!).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val pet = document.toObject(Mascota::class.java)
                    binding.petNameEditText.setText(pet?.name)
                    binding.petBreedEditText.setText(pet?.breed)
                    binding.petAgeEditText.setText(pet?.age.toString())
                    existingPhotoUrl = pet?.photoUrl
                    if (!existingPhotoUrl.isNullOrEmpty()) {
                        Glide.with(this).load(existingPhotoUrl).into(binding.petImageView)
                    }
                }
            }
    }

    /**
     * Orquesta la lógica de guardado, decidiendo si se necesita subir una nueva imagen o no.
     */
    private fun savePet() {
        val name = binding.petNameEditText.text.toString().trim()
        val breed = binding.petBreedEditText.text.toString().trim()
        val age = binding.petAgeEditText.text.toString().toIntOrNull() ?: 0

        if (name.isEmpty() || breed.isEmpty() || age <= 0) {
            Toast.makeText(this, "Por favor, complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        // Si el usuario seleccionó una nueva imagen (imageUri no es nulo), se sube primero.
        if (imageUri != null) {
            uploadNewImageAndSavePet(name, breed, age)
        } else {
            // Si no hay imagen nueva, se actualizan solo los datos de texto con la URL de la imagen que ya existía.
            updatePetDocument(name, breed, age, existingPhotoUrl)
        }
    }

    /**
     * Sube la nueva imagen a Firebase Storage y, si tiene éxito, continúa para actualizar el documento de la mascota.
     */
    private fun uploadNewImageAndSavePet(name: String, breed: String, age: Int) {
        // SOLUCIÓN LÓGICA: Se genera un ID único para cada nueva imagen para evitar problemas de caché.
        // Sobrescribir el archivo con el mismo nombre puede hacer que la app siga mostrando la imagen antigua.
        val imageFileName = "${UUID.randomUUID()}"
        val storageRef = storage.reference.child("pet_images/$imageFileName")

        storageRef.putFile(imageUri!!)
            .addOnSuccessListener { 
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    updatePetDocument(name, breed, age, uri.toString())
                }
            }
            .addOnFailureListener { e -> handleSaveError(e.message) }
    }

    /**
     * Actualiza el documento completo de la mascota en Firestore con los nuevos datos.
     * Se usa .set() en lugar de .update() para reescribir el documento completo con el modelo actualizado.
     */
    private fun updatePetDocument(name: String, breed: String, age: Int, imageUrl: String?) {
        val userId = auth.currentUser!!.uid
        val updatedPet = Mascota(petId!!, name, breed, age, imageUrl)
        db.collection("users").document(userId).collection("pets").document(petId!!)
            .set(updatedPet)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Mascota actualizada con éxito", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e -> handleSaveError(e.message) }
    }

    private fun handleSaveError(message: String?) {
        binding.progressBar.visibility = View.GONE
        Toast.makeText(this, "Error al guardar la mascota: $message", Toast.LENGTH_SHORT).show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}