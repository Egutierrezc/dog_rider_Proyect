package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.esteban.paseosdeperros.databinding.ActivityEstadoVerificacionBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Pantalla informativa que actúa como una "sala de espera" para los paseadores
 * cuya cuenta aún no ha sido aprobada por un administrador.
 */
class EstadoVerificacionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEstadoVerificacionBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEstadoVerificacionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        loadStatus()

        binding.logoutButton.setOnClickListener { logout() }
        binding.retryButton.setOnClickListener { retryApplication() } // Se renombra la función para claridad.
    }

    /**
     * Obtiene el documento del usuario actual para leer su estado de verificación.
     */
    private fun loadStatus() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val status = document.getString("estadoVerificacion")
                    updateUI(status)
                }
            }
            .addOnFailureListener { 
                updateUI(null)
            }
    }

    /**
     * Adapta la interfaz (ícono, título, mensaje y visibilidad de botones)
     * para reflejar el estado actual de la cuenta del paseador.
     */
    private fun updateUI(status: String?) {
        when (status) {
            "Pendiente" -> {
                binding.statusIconImageView.setImageResource(R.drawable.ic_pending)
                binding.statusTitleTextView.text = "Cuenta Pendiente de Revisión"
                binding.statusMessageTextView.text = "Tu solicitud está siendo procesada por nuestro equipo. Te notificaremos cuando tu cuenta sea aprobada para que puedas empezar a aceptar paseos."
                binding.retryButton.visibility = View.GONE
            }
            "Rechazado" -> {
                binding.statusIconImageView.setImageResource(R.drawable.ic_rejected)
                binding.statusTitleTextView.text = "Solicitud Rechazada"
                binding.statusMessageTextView.text = "Tu solicitud ha sido rechazada. Esto puede deberse a que la información o el documento proporcionado no son válidos. Por favor, vuelve a intentarlo."
                binding.retryButton.visibility = View.VISIBLE
            }
            else -> {
                binding.statusIconImageView.setImageResource(R.drawable.ic_pending) // Ícono genérico
                binding.statusTitleTextView.text = "Error de Carga"
                binding.statusMessageTextView.text = "No se pudo cargar el estado de tu cuenta en este momento. Por favor, cierra la sesión e intenta iniciarla más tarde."
                binding.retryButton.visibility = View.GONE
            }
        }
    }

    /**
     * Cierra la sesión del usuario y lo redirige a la pantalla de Login.
     */
    private fun logout() {
        auth.signOut()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    /**
     * SOLUCIÓN LÓGICA: Redirige al usuario a la nueva pantalla "EditarSolicitudActivity"
     * en lugar de enviarlo de vuelta al registro. Esto le permite corregir su solicitud
     * sin tener que crear una cuenta nueva.
     */
    private fun retryApplication() {
        val intent = Intent(this, EditarSolicitudActivity::class.java)
        startActivity(intent)
        finish()
    }
}