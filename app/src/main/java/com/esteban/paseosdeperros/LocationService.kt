package com.esteban.paseosdeperros

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import java.util.concurrent.TimeUnit

/**
 * Servicio en primer plano (Foreground Service) dedicado a registrar la ubicación del paseador durante un paseo.
 * Se ejecuta de forma independiente a la UI para asegurar que el seguimiento continúe aunque la app esté en segundo plano.
 */
class LocationService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var currentWalkId: String? = null // ID del paseo que se está siguiendo actualmente.

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_WALK_ID = "EXTRA_WALK_ID"
        private const val NOTIFICATION_CHANNEL_ID = "location_service_channel"
        private const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    /**
     * Punto de entrada principal del servicio. Se llama cada vez que se invoca startService().
     * Determina la acción a realizar (iniciar o detener) basándose en el Intent recibido.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentWalkId = intent.getStringExtra(EXTRA_WALK_ID)
                if (currentWalkId != null) {
                    startForegroundService() // Inicia el modo "Foreground" para evitar que Android lo cierre.
                    startLocationUpdates()   // Comienza a escuchar las actualizaciones de ubicación.
                }
            }
            ACTION_STOP -> {
                stopLocationService()
            }
        }
        // Indica al sistema que no intente recrear el servicio si es terminado. La lógica de la app lo reiniciará si es necesario.
        return START_NOT_STICKY
    }

    /**
     * Promueve este servicio a un "Servicio en Primer Plano".
     * Esto es un requisito de Android para tareas de larga duración como el seguimiento de GPS,
     * y obliga a mostrar una notificación persistente al usuario para que sepa que la app está activa.
     */
    private fun startForegroundService() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID, 
            "Seguimiento de Ubicación", 
            NotificationManager.IMPORTANCE_LOW // Prioridad baja para que la notificación sea menos intrusiva.
        )
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Paseo en Curso")
            .setContentText("Estamos registrando tu ruta. ¡Buen paseo!")
            .setSmallIcon(R.drawable.ic_dog)
            .setOngoing(true) // Hace que la notificación no se pueda descartar deslizando.
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    /**
     * Configura y solicita las actualizaciones de ubicación al sistema.
     */
    private fun startLocationUpdates() {
        // Se configura para alta precisión, con un intervalo de 15 segundos.
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, TimeUnit.SECONDS.toMillis(15)).apply {
            setMinUpdateIntervalMillis(TimeUnit.SECONDS.toMillis(10))
        }.build()

        // El callback que se ejecutará cada vez que el sistema tenga una nueva ubicación.
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let {
                    saveLocationToFirestore(it.latitude, it.longitude)
                }
            }
        }

        try {
            locationCallback?.let {
                fusedLocationClient.requestLocationUpdates(locationRequest, it, Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            // La gestión de permisos (ACCESS_FINE_LOCATION) se hace en la Actividad antes de iniciar el servicio.
            // Por lo tanto, en teoría, este bloque de catch nunca debería ejecutarse.
        }
    }

    /**
     * Guarda la coordenada GPS recibida en la subcolección "historialGPS" del paseo actual en Firestore.
     */
    private fun saveLocationToFirestore(latitude: Double, longitude: Double) {
        currentWalkId?.let {
            val locationData = hashMapOf(
                "position" to GeoPoint(latitude, longitude),
                "timestamp" to com.google.firebase.Timestamp.now()
            )
            FirebaseFirestore.getInstance()
                .collection("walks")
                .document(it)
                .collection("historialGPS")
                .add(locationData)
        }
    }

    /**
     * Detiene las actualizaciones de ubicación para ahorrar batería cuando el paseo termina o el servicio se detiene.
     */
    private fun stopLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }

    /**
     * Detiene todos los componentes del servicio de forma ordenada.
     */
    private fun stopLocationService() {
        stopLocationUpdates()
        stopForeground(STOP_FOREGROUND_REMOVE) // Elimina la notificación persistente.
        stopSelf() // Detiene el servicio.
    }

    // Este servicio no está diseñado para ser "vinculado" (bound), por lo que onBind devuelve null.
    override fun onBind(intent: Intent?): IBinder? = null
}