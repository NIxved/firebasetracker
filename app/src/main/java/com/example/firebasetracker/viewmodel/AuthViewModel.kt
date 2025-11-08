package com.example.firebasetracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebasetracker.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val uid: String) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel : ViewModel() {
    private val repository = FirebaseRepository()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        checkCurrentUser()
    }

    private fun checkCurrentUser() {
        val uid = repository.getCurrentUserId()
        if (uid != null) {
            _authState.value = AuthState.Success(uid)
        }
    }

    fun registerUser(
        email: String,
        password: String,
        nombre: String,
        numeroIdentificacion: String,
        telefono: String
    ) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = repository.registerUser(
                email = email,
                password = password,
                nombre = nombre,
                numeroIdentificacion = numeroIdentificacion,
                telefono = telefono
            )

            _authState.value = result.fold(
                onSuccess = { uid -> AuthState.Success(uid) },
                onFailure = { e -> AuthState.Error(e.message ?: "Error desconocido") }
            )
        }
    }

    fun loginUser(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = repository.loginUser(email, password)

            _authState.value = result.fold(
                onSuccess = { uid -> AuthState.Success(uid) },
                onFailure = { e -> AuthState.Error(e.message ?: "Error desconocido") }
            )
        }
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }
}