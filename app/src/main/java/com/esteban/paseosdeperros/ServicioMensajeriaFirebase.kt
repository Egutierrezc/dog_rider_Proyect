package com.esteban.paseosdeperros

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// Servicio que se ejecuta en segundo plano para gestionar las notificaciones de Firebase Cloud Messaging (FCM).
class ServicioMensajeriaFirebase : FirebaseMessagingService() {

    /**
     * Se llama cuando FCM genera un nuevo token para este dispositivo o cuando el token existente se actualiza.
     * Esto puede ocurrir en la primera instalación, al restaurar la app en un nuevo dispositivo,
     * o si el usuario reinstala la app o limpia sus datos.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Es fundamental enviar este token al servidor para poder dirigir notificaciones a este dispositivo específico.
        sendRegistrationToServer(token)
    }

    /**
     * Se llama cuando se recibe un mensaje de datos mientras la aplicación está en primer plano.
     * Si la app está en segundo plano o cerrada, FCM muestra la notificación automáticamente en la bandeja del sistema.
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        // En una implementación futura, aquí se podría manejar la recepción de mensajes de datos
        // para mostrar una notificación personalizada dentro de la app o realizar acciones en segundo plano.
    }

    /**
     * Actualiza el token de FCM del usuario actual en su documento de Firestore.
     * Sin este paso, el backend no sabría a qué dispositivo enviar las notificaciones.
     */
    private fun sendRegistrationToServer(token: String?) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid
        if (userId != null && token != null) {
            // Se busca el documento del usuario y se actualiza el campo 'fcmToken'.
            // Si el campo no existe, se crea. Si ya existe, se sobrescribe con el nuevo token.
            FirebaseFirestore.getInstance().collection("users").document(userId)
                .update("fcmToken", token)
        }
    }
}