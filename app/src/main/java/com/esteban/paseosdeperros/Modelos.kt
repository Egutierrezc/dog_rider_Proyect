package com.esteban.paseosdeperros

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Define las estructuras de datos (modelos) que se usan en toda la aplicación.
 * Estas clases se mapean directamente a los documentos y colecciones de la base de datos Firestore.
 */

/**
 * Modelo para un usuario de la aplicación. Aunque se llama Paseador, representa a cualquier rol.
 * Contiene tanto datos de autenticación como datos específicos del perfil y la lógica de negocio.
 */
data class Paseador(
    val uid: String = "",                 // ID único de Firebase Authentication.
    val name: String = "",                // Nombre del usuario.
    val lastName: String = "",            // Apellido del usuario.
    val email: String = "",               // Email de registro.
    val role: String = "",                // Rol del usuario: "Dueño", "Paseador", o "admin".
    val idDocumentUrl: String = "",       // URL de la foto del carnet (solo para Paseadores).
    val estadoVerificacion: String = "Pendiente", // Estado del paseador: "Pendiente", "Verificado", "Rechazado".
    val profileImageUrl: String = "",    // URL de la foto de perfil del usuario.
    val balance: Double = 0.0              // Balance acumulado (solo para Paseadores).
)

/**
 * Modelo para una mascota. Cada mascota es un documento en la subcolección "pets" de un usuario Dueño.
 */
data class Mascota(
    val id: String = "",                 // ID único de la mascota (generado con UUID).
    val name: String = "",                // Nombre de la mascota.
    val breed: String = "",               // Raza de la mascota.
    val age: Int = 0,                    // Edad de la mascota.
    val photoUrl: String? = null         // URL de la foto de la mascota.
)

/**
 * El modelo central de la aplicación. Representa un servicio de paseo desde su solicitud hasta su finalización.
 */
data class Paseo(
    var id: String = "",                                 // ID único del paseo (el mismo que el ID del documento).
    var ownerId: String = "",                            // UID del usuario Dueño que solicitó el paseo.
    var walkerId: String? = null,                         // UID del usuario Paseador que aceptó el paseo. Es nullable porque al principio no hay nadie asignado.
    var dateTime: Timestamp? = null,                      // Fecha y hora programada para el inicio del paseo.
    @ServerTimestamp var creationTimestamp: Timestamp? = null, // Fecha y hora en que se creó la solicitud. El valor lo pone el servidor de Firebase.
    var durationMinutes: Int = 0,                     // Duración del paseo en minutos.
    var petIds: List<String> = emptyList(),             // Lista de IDs de las mascotas incluidas en el paseo.
    var petDetails: List<String> = emptyList(),         // Para optimizar lecturas, se guarda un resumen de las mascotas (ej: "Fido (Poodle)").
    var status: String = "Solicitado",                  // Estado del paseo: "Solicitado", "Aceptado", "En Curso", "Completado", "Pagado".
    var price: Double = 0.0                             // Precio final del paseo.
) {
    // Firestore requiere un constructor sin argumentos para poder convertir los documentos de la base de datos en objetos Kotlin.
    constructor() : this("", "", null, null, null, 0, emptyList(), emptyList(), "Solicitado", 0.0)
}

/**
 * Modelo para un único mensaje dentro de la subcolección "messages" de un documento de Paseo.
 */
data class ChatMessage(
    val messageId: String = "",                        // ID único del mensaje.
    val senderId: String = "",                         // UID del usuario que envió el mensaje.
    val text: String = "",                             // Contenido del mensaje.
    @ServerTimestamp val timestamp: Timestamp? = null  // Fecha y hora en que se envió el mensaje. El valor lo pone el servidor.
)
