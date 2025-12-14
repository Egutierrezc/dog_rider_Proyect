package com.esteban.paseosdeperros

import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.stripe.android.PaymentConfiguration
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult
import com.esteban.paseosdeperros.databinding.ActivityPagoBinding

/**
 * Actividad que orquesta el flujo de pago utilizando el componente PaymentSheet de Stripe.
 * Su responsabilidad es comunicarse con la Cloud Function para obtener las claves necesarias
 * y luego presentar al usuario la interfaz de pago de Stripe.
 */
class PagoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPagoBinding
    private lateinit var functions: FirebaseFunctions
    private lateinit var paymentSheet: PaymentSheet

    private var walkId: String? = null
    private var amount: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPagoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Realizar Pago"

        walkId = intent.getStringExtra("EXTRA_WALK_ID")
        amount = intent.getLongExtra("EXTRA_AMOUNT", 0)

        if (walkId == null || amount <= 0) {
            showError("Error: Los datos del paseo a pagar son inválidos.")
            finish()
            return
        }

        functions = FirebaseFunctions.getInstance("us-central1")
        paymentSheet = PaymentSheet(this, ::onPaymentSheetResult)

        binding.payButton.setOnClickListener { startCheckout() }
    }

    private fun startCheckout() {
        binding.payButton.isEnabled = false
        createPaymentIntent(amount)
    }

    private fun createPaymentIntent(amountInBaseUnit: Long) {
        val data = hashMapOf(
            "amount" to amountInBaseUnit,
            "currency" to "clp"
        )

        functions
            .getHttpsCallable("createPaymentIntent")
            .call(data)
            .addOnSuccessListener { result ->
                val stripeData = result.data
                // SOLUCIÓN: Se usa un "smart cast". Se comprueba si la respuesta es un mapa
                // y Kotlin automáticamente la trata como tal dentro del bloque if, eliminando el warning.
                if (stripeData is Map<*, *>) {
                    val paymentIntentClientSecret = stripeData["paymentIntent"] as? String
                    val ephemeralKeySecret = stripeData["ephemeralKey"] as? String
                    val customerId = stripeData["customer"] as? String
                    val publishableKey = stripeData["publishableKey"] as? String

                    if (paymentIntentClientSecret != null && ephemeralKeySecret != null && customerId != null && publishableKey != null) {
                        PaymentConfiguration.init(applicationContext, publishableKey)
                        presentPaymentSheet(paymentIntentClientSecret, customerId, ephemeralKeySecret)
                    } else {
                        showError("Error de configuración. El servidor devolvió claves de pago incompletas.")
                        binding.payButton.isEnabled = true
                    }
                } else {
                    showError("Respuesta inesperada del servidor.")
                    binding.payButton.isEnabled = true
                }
            }
            .addOnFailureListener { e ->
                showError("Error de red al contactar con el servidor de pagos: ${e.message}")
                binding.payButton.isEnabled = true
            }
    }

    private fun presentPaymentSheet(clientSecret: String, customerId: String, ephemeralKey: String) {
        val customerConfig = PaymentSheet.CustomerConfiguration(customerId, ephemeralKey)

        paymentSheet.presentWithPaymentIntent(
            clientSecret,
            PaymentSheet.Configuration(
                merchantDisplayName = "Dog Rider",
                customer = customerConfig
            )
        )
    }

    private fun onPaymentSheetResult(paymentSheetResult: PaymentSheetResult) {
        binding.payButton.isEnabled = true
        when (paymentSheetResult) {
            is PaymentSheetResult.Completed -> updateWalkStatusToPaid()
            is PaymentSheetResult.Canceled -> showError("Pago cancelado por el usuario.")
            is PaymentSheetResult.Failed -> showError("El pago falló: ${paymentSheetResult.error.message}")
        }
    }

    private fun updateWalkStatusToPaid() {
        walkId?.let {
            FirebaseFirestore.getInstance().collection("walks").document(it)
                .update("status", "Pagado")
                .addOnSuccessListener { showSuccessDialog() }
                .addOnFailureListener { e -> showError("Error al actualizar el estado del paseo: ${e.message}") }
        }
    }

    private fun showSuccessDialog() {
        AlertDialog.Builder(this)
            .setTitle("Pago Exitoso")
            .setMessage("¡Gracias! Tu pago ha sido procesado.")
            .setPositiveButton("OK") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}