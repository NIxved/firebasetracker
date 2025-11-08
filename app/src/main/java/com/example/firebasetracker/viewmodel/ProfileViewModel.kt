package com.example.firebasetracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebasetracker.model.User
import com.example.firebasetracker.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ProfileState {
    object Loading : ProfileState()
    data class Success(val user: User) : ProfileState()
    data class Error(val message: String) : ProfileState()
    object UpdateSuccess : ProfileState()
}

class ProfileViewModel : ViewModel() {
    private val repository = FirebaseRepository()

    private val _profileState = MutableStateFlow<ProfileState>(ProfileState.Loading)
    val profileState: StateFlow<ProfileState> = _profileState.asStateFlow()

    fun loadUserProfile(userId: String) {
        viewModelScope.launch {
            _profileState.value = ProfileState.Loading
            val result = repository.getUserData(userId)

            _profileState.value = result.fold(
                onSuccess = { user -> ProfileState.Success(user) },
                onFailure = { e -> ProfileState.Error(e.message ?: "Error al cargar perfil") }
            )
        }
    }

    fun updateUserProfile(
        userId: String,
        nombre: String,
        numeroIdentificacion: String,
        telefono: String,
        password: String?
    ) {
        viewModelScope.launch {
            _profileState.value = ProfileState.Loading
            val result = repository.updateUserInfo(
                uid = userId,
                nombre = nombre,
                numeroIdentificacion = numeroIdentificacion,
                telefono = telefono,
                password = password
            )

            result.fold(
                onSuccess = {
                    _profileState.value = ProfileState.UpdateSuccess
                    loadUserProfile(userId)
                },
                onFailure = { e ->
                    _profileState.value = ProfileState.Error(e.message ?: "Error al actualizar")
                }
            )
        }
    }
}