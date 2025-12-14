package com.esteban.paseosdeperros

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.esteban.paseosdeperros.databinding.ActivityWalletBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale

/**
 * Actividad que muestra el balance acumulado para el usuario actual (diseñada para el rol de Paseador).
 */
class WalletActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWalletBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWalletBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Mi Billetera"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        loadWalletData()
    }

    /**
     * Obtiene el documento del usuario actual desde Firestore para leer su campo 'balance'.
     */
    private fun loadWalletData() {
        binding.progressBar.visibility = View.VISIBLE
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                binding.progressBar.visibility = View.GONE
                // Se convierte el documento a nuestro modelo de datos Paseador para un acceso seguro.
                val user = document.toObject(Paseador::class.java)
                // Se usa el operador elvis (?:) para asegurar que si el balance es nulo, se muestre 0.0.
                val balance = user?.balance ?: 0.0

                // Se da formato al número Double para mostrarlo como moneda chilena (CLP).
                val chileanLocale = Locale.Builder().setLanguage("es").setRegion("CL").build()
                val format = NumberFormat.getCurrencyInstance(chileanLocale)
                format.maximumFractionDigits = 0 // No mostrar decimales.
                binding.balanceTextView.text = format.format(balance)
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Error al cargar el balance: ${e.message}", Toast.LENGTH_SHORT).show()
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