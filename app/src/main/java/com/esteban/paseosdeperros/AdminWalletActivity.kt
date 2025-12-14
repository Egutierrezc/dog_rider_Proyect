package com.esteban.paseosdeperros

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.esteban.paseosdeperros.databinding.ActivityAdminWalletBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale

/**
 * Actividad que muestra los ingresos totales de la aplicación.
 * Lee el documento de estadísticas del administrador.
 */
class AdminWalletActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminWalletBinding
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminWalletBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Ingresos de la App"

        db = FirebaseFirestore.getInstance()

        loadAdminWalletData()
    }

    /**
     * Obtiene el documento "stats" de la colección "admin" para leer el campo 'totalRevenue'.
     * Este campo es actualizado por una Cloud Function cada vez que un paseo se marca como "Pagado".
     */
    private fun loadAdminWalletData() {
        binding.progressBar.visibility = View.VISIBLE

        db.collection("admin").document("stats").get()
            .addOnSuccessListener { document ->
                binding.progressBar.visibility = View.GONE
                if (document != null && document.exists()) {
                    val totalRevenue = document.getDouble("totalRevenue") ?: 0.0
                    
                    val chileanLocale = Locale.Builder().setLanguage("es").setRegion("CL").build()
                    val format = NumberFormat.getCurrencyInstance(chileanLocale)
                    format.maximumFractionDigits = 0
                    binding.revenueTextView.text = format.format(totalRevenue)
                } else {
                    binding.revenueTextView.text = "$0"
                }
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Error al cargar los ingresos: ${e.message}", Toast.LENGTH_SHORT).show()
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