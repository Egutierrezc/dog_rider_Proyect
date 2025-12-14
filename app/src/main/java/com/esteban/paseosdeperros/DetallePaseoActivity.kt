package com.esteban.paseosdeperros

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.esteban.paseosdeperros.databinding.ActivityDetallePaseoBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Actividad que muestra los detalles completos de un paseo.
 * Esta es una de las pantallas más complejas, ya que su interfaz y acciones cambian
 * dinámicamente según el estado del paseo y el rol del usuario que la visualiza.
 */
class DetallePaseoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetallePaseoBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var walkId: String? = null
    private var currentWalk: Paseo? = null
    private var currentUserRole: String? = null

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null
    private var walkListener: ListenerRegistration? = null

    companion object {
        const val EXTRA_WALK_ID = "extra_walk_id"
    }

    // Launcher para manejar la respuesta del usuario al diálogo de solicitud de permisos.
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            startWalkInternal()
        } else {
            Toast.makeText(this, "Se requieren todos los permisos para iniciar el paseo.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetallePaseoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Detalles del Paseo"

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        walkId = intent.getStringExtra(EXTRA_WALK_ID)

        if (walkId == null) {
            finish()
            return
        }

        fetchCurrentUserRole() // Se obtiene el rol antes de empezar a escuchar cambios.
        setupClickListeners()
    }

    /**
     * Obtiene el rol del usuario actual desde Firestore. 
     * El rol es necesario para decidir qué botones y datos mostrar en la UI.
     */
    private fun fetchCurrentUserRole() {
        auth.currentUser?.uid?.let {
            db.collection("users").document(it).get()
                .addOnSuccessListener { doc ->
                    currentUserRole = doc.getString("role")
                    startWalkListener()
                }
        }
    }

    /**
     * Se suscribe al documento del paseo en Firestore para recibir actualizaciones en tiempo real.
     * Cada vez que el estado del paseo cambia (ej: de "Aceptado" a "En Curso"), la UI se redibuja.
     */
    private fun startWalkListener() {
        walkId?.let {
            walkListener = db.collection("walks").document(it)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Toast.makeText(this, "Error al cargar: ${error.message}", Toast.LENGTH_SHORT).show()
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        currentWalk = snapshot.toObject(Paseo::class.java)
                        currentWalk?.let { bindWalkData(it) } // Actualiza la UI con los nuevos datos.
                    } else {
                        Toast.makeText(this, "Este paseo ya no existe.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
        }
    }

    /**
     * Rellena todos los campos de la interfaz con los datos del objeto Paseo.
     */
    private fun bindWalkData(walk: Paseo) {
        binding.statusTextView.text = walk.status
        val sdf = SimpleDateFormat("dd MMMM, yyyy 'a las' HH:mm", Locale.getDefault())
        binding.dateTimeTextView.text = walk.dateTime?.toDate()?.let { sdf.format(it) } ?: "N/A"
        binding.durationTextView.text = "${walk.durationMinutes} minutos"
        
        var price = walk.price
        if (price <= 0 && walk.durationMinutes > 0) {
            price = PriceCalculator.calculate(walk.durationMinutes)
        }
        val chileanLocale = Locale.Builder().setLanguage("es").setRegion("CL").build()
        val format = NumberFormat.getCurrencyInstance(chileanLocale)
        format.maximumFractionDigits = 0
        binding.priceTextView.text = format.format(price)

        binding.petsTextView.text = if (walk.petDetails.isNotEmpty()) {
            walk.petDetails.joinToString("\n")
        } else {
            "Detalles de mascotas no disponibles."
        }

        updateUIVisibility(walk) // Llama a la máquina de estados para actualizar los botones.
    }

    /**
     * El cerebro de la actividad. Muestra y oculta los diferentes botones de acción
     * basándose en una combinación del estado actual del paseo y el rol del usuario.
     */
    private fun updateUIVisibility(walk: Paseo) {
        val currentUserId = auth.currentUser?.uid ?: return
        val isOwner = currentUserId == walk.ownerId
        val isWalkerRole = currentUserRole == "Paseador"
        val isAssignedWalker = currentUserId == walk.walkerId

        // El botón de aceptar solo es visible para cualquier paseador si el paseo está "Solicitado".
        binding.acceptWalkButton.isVisible = isWalkerRole && !isAssignedWalker && walk.status == "Solicitado"
        
        // Los controles del paseo solo son visibles para el paseador asignado.
        binding.walkControlsLayout.isVisible = isAssignedWalker && (walk.status == "Aceptado" || walk.status == "En Curso")
        binding.startWalkButton.isVisible = walk.status == "Aceptado"
        binding.finishWalkButton.isVisible = walk.status == "En Curso"

        // Los controles del dueño.
        binding.viewMapButton.isVisible = isOwner && walk.status == "En Curso"
        binding.payButton.isVisible = isOwner && walk.status == "Completado"

        // El chat es visible para ambos involucrados una vez que el paseo ha sido aceptado.
        binding.chatButton.isVisible = (isOwner || isAssignedWalker) && walk.status != "Solicitado"

        // El temporizador de espera solo es visible para el dueño mientras el paseo está solicitado.
        if (isOwner && walk.status == "Solicitado") {
            binding.timerTextView.isVisible = true
            walk.creationTimestamp?.let { startTimer(it.toDate().time) }
        } else {
            stopTimer()
            binding.timerTextView.isVisible = false
        }
    }

    // ========== Lógica de Acciones del Paseo ==========

    // Asigna el ID del paseador actual al paseo y cambia el estado a "Aceptado".
    private fun acceptWalk() {
        val currentUser = auth.currentUser ?: return
        walkId?.let {
            binding.progressBar.isVisible = true
            db.collection("walks").document(it).update(mapOf("status" to "Aceptado", "walkerId" to currentUser.uid))
                .addOnSuccessListener { binding.progressBar.isVisible = false }
                .addOnFailureListener { e ->
                    binding.progressBar.isVisible = false
                    Toast.makeText(this, "Error al aceptar: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    /**
     * Verifica los permisos necesarios y, si son concedidos, inicia el servicio de localización.
     */
    private fun startWalk() {
        val requiredPermissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val allPermissionsGranted = requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

        if (allPermissionsGranted) {
            startWalkInternal()
        } else {
            requestPermissionsLauncher.launch(requiredPermissions.toTypedArray())
        }
    }
    
    // Actualiza el estado a "En Curso" e inicia el LocationService.
    private fun startWalkInternal(){
         updateWalkStatus("En Curso")
         Intent(this, LocationService::class.java).apply {
             action = LocationService.ACTION_START
             putExtra(LocationService.EXTRA_WALK_ID, walkId)
             startService(this)
         }
    }

    // Actualiza el estado a "Completado" y detiene el LocationService.
    private fun finishWalk() {
        Intent(this, LocationService::class.java).apply {
            action = LocationService.ACTION_STOP
            startService(this)
        }
        updateWalkStatus("Completado")
    }

    // Lanza la pantalla de pago, pasando el ID del paseo y el precio.
    private fun onPayButtonClicked() {
        currentWalk?.let {
            var price = it.price
            if (price <= 0 && it.durationMinutes > 0) {
                price = PriceCalculator.calculate(it.durationMinutes)
            }

            if (price > 0) {
                // SOLUCIÓN LÓGICA: Se pasa el precio como Long para alinearse con la API de Stripe.
                val intent = Intent(this, PagoActivity::class.java).apply {
                    putExtra("EXTRA_WALK_ID", it.id)
                    putExtra("EXTRA_AMOUNT", price.toLong())
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "No se puede pagar un paseo sin precio o duración.", Toast.LENGTH_SHORT).show()
            }
        } ?: run {
            Toast.makeText(this, "Error: Datos del paseo no cargados.", Toast.LENGTH_SHORT).show()
        }
    }

    // Abre la pantalla de chat, pasando los datos necesarios del otro usuario.
    private fun openChat() {
        val currentUserId = auth.currentUser?.uid ?: return
        currentWalk?.let { walk ->
            val otherUserId = if (currentUserId == walk.ownerId) walk.walkerId else walk.ownerId

            if (otherUserId == null) {
                Toast.makeText(this, "Aún no hay un paseador asignado a este chat.", Toast.LENGTH_SHORT).show()
                return
            }

            db.collection("users").document(otherUserId).get()
                .addOnSuccessListener { userDoc ->
                    if (userDoc != null && userDoc.exists()) {
                        val intent = Intent(this, ChatActivity::class.java).apply {
                            putExtra(ChatActivity.EXTRA_WALK_ID, walkId)
                            putExtra(ChatActivity.EXTRA_OTHER_USER_NAME, userDoc.getString("name"))
                            putExtra(ChatActivity.EXTRA_OTHER_USER_EMAIL, userDoc.getString("email"))
                            putExtra(ChatActivity.EXTRA_OTHER_USER_IMAGE_URL, userDoc.getString("profileImageUrl"))
                        }
                        startActivity(intent)
                    } else {
                        Toast.makeText(this, "No se pudo encontrar al otro usuario del chat.", Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }
    
    // Abre la actividad del mapa para ver el seguimiento.
    private fun openMap() {
        val intent = Intent(this, MapActivity::class.java).apply {
            putExtra(MapActivity.EXTRA_WALK_ID, walkId)
        }
        startActivity(intent)
    }

    // Actualiza el campo 'status' del paseo en Firestore.
    private fun updateWalkStatus(newStatus: String) {
        walkId?.let {
            db.collection("walks").document(it).update("status", newStatus)
        }
    }

    // ========== Lógica del Temporizador ==========

    private fun startTimer(creationTime: Long) {
        stopTimer() // Se asegura de detener cualquier temporizador anterior.
        timerRunnable = object : Runnable {
            override fun run() {
                val elapsedTime = System.currentTimeMillis() - creationTime
                val hours = TimeUnit.MILLISECONDS.toHours(elapsedTime)
                val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsedTime) % 60
                val seconds = TimeUnit.MILLISECONDS.toSeconds(elapsedTime) % 60
                binding.timerTextView.text = String.format("Tiempo de espera: %02d:%02d:%02d", hours, minutes, seconds)
                handler.postDelayed(this, 1000) // Se vuelve a ejecutar cada segundo.
            }
        }
        handler.post(timerRunnable!!)
    }

    private fun stopTimer() {
        timerRunnable?.let { handler.removeCallbacks(it) }
    }

    // Se asegura de detener todos los listeners cuando la actividad se va de la pantalla.
    override fun onStop() {
        super.onStop()
        stopTimer()
        walkListener?.remove()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
    
    private fun setupClickListeners() {
        binding.acceptWalkButton.setOnClickListener { acceptWalk() }
        binding.payButton.setOnClickListener { onPayButtonClicked() }
        binding.chatButton.setOnClickListener { openChat() }
        binding.startWalkButton.setOnClickListener { startWalk() }
        binding.finishWalkButton.setOnClickListener { finishWalk() }
        binding.viewMapButton.setOnClickListener { openMap() }
    }
}