package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.esteban.paseosdeperros.databinding.ActivityLoginBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

// Actividad principal de autenticación. Permite el inicio de sesión y redirige a los flujos de registro.
@Suppress("DEPRECATION") // SOLUCIÓN: Suprime las advertencias de la API de Google Sign-In obsoleta.
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var googleSignInClient: GoogleSignInClient

    // Launcher moderno para manejar el resultado del flujo de inicio de sesión de Google.
    private val googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            // Si el login con Google tiene éxito, se obtiene la cuenta y se intercambia el token con Firebase.
            val account = task.getResult(ApiException::class.java)!!
            firebaseAuthWithGoogle(account.idToken!!)
        } catch (e: ApiException) {
            // Si el usuario cancela o hay un error de red, se maneja aquí.
            handleSignInError("Inicio de sesión con Google fallido: ${e.localizedMessage}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWindowInsets()

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Configura el cliente de Google Sign-In para solicitar el idToken del usuario, necesario para la autenticación con Firebase.
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        setupClickListeners()
    }

    // Ajusta el padding de la vista para no superponerse con las barras del sistema (barra de estado, etc.).
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    // Asigna las acciones a los diferentes botones de la pantalla.
    private fun setupClickListeners() {
        binding.loginButton.setOnClickListener { loginUser() }
        binding.registerButton.setOnClickListener { startActivity(Intent(this, RegistroDuenioActivity::class.java)) }
        binding.googleSignInButton.setOnClickListener { signInWithGoogle() }
        binding.goToRegisterPaseadorButton.setOnClickListener { startActivity(Intent(this, RegistroPaseadorActivity::class.java)) }
    }

    // Inicia el flujo de inicio de sesión de Google a través del launcher.
    private fun signInWithGoogle() {
        binding.progressBar.visibility = View.VISIBLE
        val signInIntent = googleSignInClient.signInIntent
        googleSignInLauncher.launch(signInIntent)
    }

    // Una vez que se obtiene un token de Google, se intercambia por una credencial de Firebase para iniciar sesión.
    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // Si es la primera vez que el usuario inicia sesión, se crea su documento en Firestore.
                    val user = auth.currentUser!!
                    checkAndCreateUserDocument(user)
                } else {
                    handleSignInError("Error de autenticación de Firebase con Google.")
                }
            }
    }

    // Verifica si ya existe un documento para el usuario. Si no, lo crea con el rol "Dueño" por defecto.
    private fun checkAndCreateUserDocument(user: FirebaseUser) {
        val userDocRef = db.collection("users").document(user.uid)
        userDocRef.get().addOnSuccessListener { document ->
            if (!document.exists()) {
                // Si el documento no existe, es un usuario nuevo. Se crea su perfil básico.
                val userMap = hashMapOf(
                    "uid" to user.uid,
                    "name" to (user.displayName ?: ""),
                    "lastName" to "",
                    "email" to (user.email ?: ""),
                    "role" to "Dueño" // Por defecto, un usuario de Google se registra como Dueño.
                )
                userDocRef.set(userMap)
                    .addOnSuccessListener { redirectUserBasedOnRole(user.uid) } // Tras crear el doc, se redirige.
                    .addOnFailureListener { e ->
                        handleSignInError("Error al crear el perfil de usuario: ${e.message}")
                    }
            } else {
                // Si el usuario ya existe, simplemente se le redirige.
                redirectUserBasedOnRole(user.uid)
            }
        }
        .addOnFailureListener { e ->
            handleSignInError("Error al comprobar el perfil de usuario: ${e.message}")
        }
    }

    // Gestiona el inicio de sesión tradicional con correo y contraseña.
    private fun loginUser() {
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Por favor, complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    // Si el login es exitoso, se consulta el rol para la redirección.
                    redirectUserBasedOnRole(auth.currentUser!!.uid)
                } else {
                    handleSignInError("Error en el inicio de sesión: ${task.exception?.message}")
                }
            }
    }

    // Punto central de redirección. Lee el rol del usuario desde Firestore y lo envía a la pantalla correcta.
    private fun redirectUserBasedOnRole(userId: String) {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                binding.progressBar.visibility = View.GONE
                if (document != null && document.exists()) {
                    val role = document.getString("role")

                    var intent: Intent? = null
                    when {
                        // Caso especial: si es Paseador, se comprueba si su cuenta está verificada.
                        role.equals("Paseador", ignoreCase = true) -> {
                            val verificationStatus = document.getString("estadoVerificacion")
                            intent = if (verificationStatus == "Verificado") {
                                Intent(this, InicioPaseadorActivity::class.java)
                            } else {
                                Intent(this, EstadoVerificacionActivity::class.java)
                            }
                        }
                        role.equals("Dueño", ignoreCase = true) -> {
                            intent = Intent(this, ListaMascotasActivity::class.java)
                        }
                        role.equals("admin", ignoreCase = true) -> {
                            intent = Intent(this, AdminDashboardActivity::class.java)
                        }
                    }

                    if (intent != null) {
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish() // Cierra LoginActivity para que el usuario no pueda volver atrás.
                    } else {
                        handleSignInError("Rol de usuario desconocido: $role. Contacte a soporte.")
                    }
                } else {
                    handleSignInError("No se encontró el perfil del usuario en la base de datos.")
                }
            }
            .addOnFailureListener { e ->
                handleSignInError("Error al obtener el rol del usuario: ${e.message}")
            }
    }

    // Centraliza el manejo de errores: oculta el progreso, muestra un Toast y desloguea de Google si es necesario.
    private fun handleSignInError(message: String) {
        binding.progressBar.visibility = View.GONE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        Log.e("LoginActivity", message)
        // Se hace signOut de Google para permitir que el usuario pueda intentar iniciar sesión con otra cuenta.
        googleSignInClient.signOut() 
    }
}