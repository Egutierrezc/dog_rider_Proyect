package com.esteban.paseosdeperros

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.esteban.paseosdeperros.databinding.ActivityRegistroDuenioBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Actividad que gestiona el formulario de registro para nuevos usuarios de tipo "Dueño".
class RegistroDuenioActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistroDuenioBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegistroDuenioBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Registro para Dueños"

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        binding.createAccountButton.setOnClickListener {
            registerUser()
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

    // Orquesta el proceso de registro en dos pasos.
    private fun registerUser() {
        val name = binding.nameEditText.text.toString().trim()
        val lastName = binding.lastNameEditText.text.toString().trim()
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        // 1. Validación de campos: se asegura que no haya datos vacíos.
        if (name.isEmpty() || lastName.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Por favor, complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        // 2. Creación en Firebase Authentication: se crea la cuenta con email y contraseña.
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // 3. Si la autenticación es exitosa, se procede a guardar los datos del usuario en la base de datos.
                    saveUserInFirestore(name, lastName, email)
                } else {
                    // Si la creación del usuario en Auth falla (ej: email ya existe), se muestra el error.
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this, "Error en el registro: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    // Guarda la información del perfil del nuevo usuario en la colección "users" de Firestore.
    private fun saveUserInFirestore(name: String, lastName: String, email: String) {
        val user = auth.currentUser!!
        val userMap = hashMapOf(
            "uid" to user.uid,
            "name" to name,
            "lastName" to lastName,
            "email" to email,
            "role" to "Dueño" // Se asigna el rol correspondiente a este flujo de registro.
        )

        // 4. Creación en Firestore: se crea el documento del usuario usando su UID como identificador.
        db.collection("users").document(user.uid)
            .set(userMap)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "¡Cuenta de dueño creada con éxito! Por favor, inicie sesión.", Toast.LENGTH_LONG).show()
                // 5. Se cierra la sesión del usuario recién creado.
                // Esto fuerza a que el usuario deba volver a la pantalla de Login e iniciar sesión manualmente,
                // asegurando que el flujo de redirección por rol se ejecute correctamente.
                auth.signOut() 
                finish() // Se cierra esta actividad para volver a la pantalla de Login.
            }
            .addOnFailureListener { e ->
                // Si la creación en Auth tuvo éxito pero la de Firestore falla,
                // es un estado inconsistente. Se informa al usuario.
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Error al guardar el perfil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}