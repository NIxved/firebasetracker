package com.example.firebasetracker.repository

import com.example.firebasetracker.model.LocationPoint
import com.example.firebasetracker.model.User
import com.example.firebasetracker.model.UserFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseRepository {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val usersCollection = firestore.collection("users")

    // Registro de usuario
    suspend fun registerUser(
        email: String,
        password: String,
        nombre: String,
        numeroIdentificacion: String,
        telefono: String
    ): Result<String> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: return Result.failure(Exception("No se pudo obtener UID"))

            val user = UserFirestore(
                nombre = nombre,
                numeroIdentificacion = numeroIdentificacion,
                correo = email,
                telefono = telefono,
                latitud = 0.0,
                longitud = 0.0,
                conectado = false
            )

            usersCollection.document(uid).set(user).await()
            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Iniciar sesión
    suspend fun loginUser(email: String, password: String): Result<String> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val uid = authResult.user?.uid ?: return Result.failure(Exception("No se pudo obtener UID"))
            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Cerrar sesión
    fun logoutUser() {
        auth.signOut()
    }

    // Obtener usuario actual
    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    // Obtener datos del usuario
    suspend fun getUserData(uid: String): Result<User> {
        return try {
            val document = usersCollection.document(uid).get().await()
            val data = document.data ?: return Result.failure(Exception("Usuario no encontrado"))

            val rutaList = (data["ruta"] as? List<*>)?.mapNotNull { item ->
                val map = item as? Map<*, *>
                if (map != null) {
                    LocationPoint(
                        latitud = (map["latitud"] as? Number)?.toDouble() ?: 0.0,
                        longitud = (map["longitud"] as? Number)?.toDouble() ?: 0.0,
                        timestamp = (map["timestamp"] as? Number)?.toLong() ?: 0L
                    )
                } else null
            } ?: emptyList()

            val user = User(
                uid = uid,
                nombre = data["nombre"] as? String ?: "",
                numeroIdentificacion = data["numeroIdentificacion"] as? String ?: "",
                correo = data["correo"] as? String ?: "",
                telefono = data["telefono"] as? String ?: "",
                latitud = (data["latitud"] as? Number)?.toDouble() ?: 0.0,
                longitud = (data["longitud"] as? Number)?.toDouble() ?: 0.0,
                conectado = data["conectado"] as? Boolean ?: false,
                ruta = rutaList
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Actualizar información del usuario
    suspend fun updateUserInfo(
        uid: String,
        nombre: String,
        numeroIdentificacion: String,
        telefono: String,
        password: String?
    ): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>(
                "nombre" to nombre,
                "numeroIdentificacion" to numeroIdentificacion,
                "telefono" to telefono
            )

            usersCollection.document(uid).update(updates).await()

            // Actualizar contraseña si se proporciona
            if (!password.isNullOrBlank()) {
                auth.currentUser?.updatePassword(password)?.await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Actualizar ubicación del usuario
    suspend fun updateUserLocation(uid: String, latitud: Double, longitud: Double): Result<Unit> {
        return try {
            val updates = mapOf(
                "latitud" to latitud,
                "longitud" to longitud
            )
            usersCollection.document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Actualizar estado de conexión
    suspend fun updateConnectionStatus(uid: String, conectado: Boolean): Result<Unit> {
        return try {
            val updates = if (conectado) {
                mapOf("conectado" to true)
            } else {
                mapOf(
                    "conectado" to false,
                    "ruta" to emptyList<Map<String, Any>>()
                )
            }
            usersCollection.document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Agregar punto a la ruta
    suspend fun addLocationToRoute(uid: String, latitud: Double, longitud: Double): Result<Unit> {
        return try {
            val user = getUserData(uid).getOrThrow()
            val newPoint = mapOf(
                "latitud" to latitud,
                "longitud" to longitud,
                "timestamp" to System.currentTimeMillis()
            )

            val updatedRoute = user.ruta.map {
                mapOf(
                    "latitud" to it.latitud,
                    "longitud" to it.longitud,
                    "timestamp" to it.timestamp
                )
            }.toMutableList()
            updatedRoute.add(newPoint)

            usersCollection.document(uid).update(
                mapOf(
                    "latitud" to latitud,
                    "longitud" to longitud,
                    "ruta" to updatedRoute
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Observar usuarios conectados en tiempo real
    fun observeConnectedUsers(currentUserId: String): Flow<List<User>> = callbackFlow {
        val listener: ListenerRegistration = usersCollection
            .whereEqualTo("conectado", true)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                val users = snapshot?.documents?.mapNotNull { document ->
                    try {
                        val data = document.data ?: return@mapNotNull null
                        val uid = document.id

                        // No incluir al usuario actual
                        if (uid == currentUserId) return@mapNotNull null

                        val rutaList = (data["ruta"] as? List<*>)?.mapNotNull { item ->
                            val map = item as? Map<*, *>
                            if (map != null) {
                                LocationPoint(
                                    latitud = (map["latitud"] as? Number)?.toDouble() ?: 0.0,
                                    longitud = (map["longitud"] as? Number)?.toDouble() ?: 0.0,
                                    timestamp = (map["timestamp"] as? Number)?.toLong() ?: 0L
                                )
                            } else null
                        } ?: emptyList()

                        User(
                            uid = uid,
                            nombre = data["nombre"] as? String ?: "",
                            numeroIdentificacion = data["numeroIdentificacion"] as? String ?: "",
                            correo = data["correo"] as? String ?: "",
                            telefono = data["telefono"] as? String ?: "",
                            latitud = (data["latitud"] as? Number)?.toDouble() ?: 0.0,
                            longitud = (data["longitud"] as? Number)?.toDouble() ?: 0.0,
                            conectado = data["conectado"] as? Boolean ?: false,
                            ruta = rutaList
                        )
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                trySend(users)
            }

        awaitClose { listener.remove() }
    }

    // Observar el usuario actual en tiempo real
    fun observeCurrentUser(uid: String): Flow<User?> = callbackFlow {
        val listener: ListenerRegistration = usersCollection.document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                val user = try {
                    val data = snapshot?.data
                    if (data != null) {
                        val rutaList = (data["ruta"] as? List<*>)?.mapNotNull { item ->
                            val map = item as? Map<*, *>
                            if (map != null) {
                                LocationPoint(
                                    latitud = (map["latitud"] as? Number)?.toDouble() ?: 0.0,
                                    longitud = (map["longitud"] as? Number)?.toDouble() ?: 0.0,
                                    timestamp = (map["timestamp"] as? Number)?.toLong() ?: 0L
                                )
                            } else null
                        } ?: emptyList()

                        User(
                            uid = uid,
                            nombre = data["nombre"] as? String ?: "",
                            numeroIdentificacion = data["numeroIdentificacion"] as? String ?: "",
                            correo = data["correo"] as? String ?: "",
                            telefono = data["telefono"] as? String ?: "",
                            latitud = (data["latitud"] as? Number)?.toDouble() ?: 0.0,
                            longitud = (data["longitud"] as? Number)?.toDouble() ?: 0.0,
                            conectado = data["conectado"] as? Boolean ?: false,
                            ruta = rutaList
                        )
                    } else null
                } catch (e: Exception) {
                    null
                }

                trySend(user)
            }

        awaitClose { listener.remove() }
    }
}