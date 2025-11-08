package com.example.firebasetracker.model

data class User(
    val uid: String = "",
    val nombre: String = "",
    val numeroIdentificacion: String = "",
    val correo: String = "",
    val telefono: String = "",
    val latitud: Double = 0.0,
    val longitud: Double = 0.0,
    val conectado: Boolean = false,
    val ruta: List<LocationPoint> = emptyList()
)

data class LocationPoint(
    val latitud: Double = 0.0,
    val longitud: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

// Clase para enviar datos a Firestore
data class UserFirestore(
    val nombre: String = "",
    val numeroIdentificacion: String = "",
    val correo: String = "",
    val telefono: String = "",
    val latitud: Double = 0.0,
    val longitud: Double = 0.0,
    val conectado: Boolean = false,
    val ruta: List<Map<String, Any>> = emptyList()
) {
    companion object {
        fun fromUser(user: User): UserFirestore {
            return UserFirestore(
                nombre = user.nombre,
                numeroIdentificacion = user.numeroIdentificacion,
                correo = user.correo,
                telefono = user.telefono,
                latitud = user.latitud,
                longitud = user.longitud,
                conectado = user.conectado,
                ruta = user.ruta.map {
                    mapOf(
                        "latitud" to it.latitud,
                        "longitud" to it.longitud,
                        "timestamp" to it.timestamp
                    )
                }
            )
        }
    }
}