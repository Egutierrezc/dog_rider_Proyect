package com.esteban.paseosdeperros

import android.graphics.Color
import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.esteban.paseosdeperros.databinding.ActivityMapBinding
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * Actividad que muestra el seguimiento en vivo de un paseo en un mapa de Google.
 * Se suscribe a los cambios de ubicación de un paseo y dibuja la ruta en tiempo real.
 */
class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityMapBinding
    private lateinit var map: GoogleMap
    private lateinit var db: FirebaseFirestore
    private var walkId: String? = null
    private var locationListener: ListenerRegistration? = null // Listener para desuscribirse al salir.
    private val pathPoints = mutableListOf<LatLng>()         // Lista de todas las coordenadas recibidas.
    private var walkerMarker: Marker? = null                 // Marcador que indica la posición actual del paseador.

    companion object {
        const val EXTRA_WALK_ID = "extra_walk_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)

        walkId = intent.getStringExtra(EXTRA_WALK_ID)
        if (walkId == null) {
            Toast.makeText(this, "Error: No se especificó un paseo para el seguimiento.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Seguimiento en Vivo"

        db = FirebaseFirestore.getInstance()

        // Inicia la carga asíncrona del fragmento del mapa.
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    /**
     * Callback que se ejecuta cuando el mapa está listo para ser utilizado.
     * Es el punto de entrada para empezar a dibujar en el mapa.
     */
    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        startLocationListener()
    }

    /**
     * Se suscribe a la subcolección "historialGPS" del paseo actual.
     * Usa un SnapshotListener para recibir nuevas coordenadas en tiempo real a medida que se añaden.
     */
    private fun startLocationListener() {
        walkId?.let {
            locationListener = db.collection("walks").document(it).collection("historialGPS")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Toast.makeText(this, "Error al cargar la ruta: ${error.message}", Toast.LENGTH_SHORT).show()
                        return@addSnapshotListener
                    }

                    // Se procesan solo los documentos nuevos (dc.type == ADDED) para optimizar el rendimiento
                    // y evitar redibujar puntos que ya están en el mapa.
                    for (dc in snapshots!!.documentChanges) {
                        if (dc.type == DocumentChange.Type.ADDED) {
                            val geoPoint = dc.document.getGeoPoint("position")
                            geoPoint?.let { gp ->
                                val newPoint = LatLng(gp.latitude, gp.longitude)
                                pathPoints.add(newPoint)
                            }
                        }
                    }
                    // Una vez añadidos los nuevos puntos, se actualiza el mapa.
                    updateMap()
                }
        }
    }

    /**
     * Redibuja la ruta y el marcador del paseador en el mapa con la información actualizada.
     */
    private fun updateMap() {
        if (pathPoints.isEmpty()) return

        map.clear() // Limpia marcadores y polilíneas anteriores para evitar duplicados.

        // Dibuja una línea azul que conecta todos los puntos de la ruta recibidos hasta ahora.
        val polylineOptions = PolylineOptions().addAll(pathPoints).color(Color.BLUE).width(10f)
        map.addPolyline(polylineOptions)

        val lastPosition = pathPoints.last()
        // Si el marcador del paseador no existe, lo crea. Si ya existe, solo actualiza su posición.
        // Esto es más eficiente que crear un nuevo marcador en cada actualización.
        if (walkerMarker == null) {
            walkerMarker = map.addMarker(MarkerOptions().position(lastPosition).title("Paseador"))
        } else {
            walkerMarker?.position = lastPosition
        }
        
        // Anima la cámara para centrarla suavemente en la última ubicación conocida del paseador.
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(lastPosition, 16f))
    }

    /**
     * Cuando la actividad se detiene (pasa a segundo plano), se cancela la suscripción a Firestore.
     * Esto es CRUCIAL para evitar consumo de datos y batería innecesarios.
     */
    override fun onStop() {
        super.onStop()
        locationListener?.remove()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}