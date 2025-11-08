package com.example.firebasetracker.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebasetracker.model.User
import com.example.firebasetracker.repository.FirebaseRepository
import com.example.firebasetracker.service.LocationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class MapUiState(
    val currentUser: User? = null,
    val connectedUsers: List<User> = emptyList(),
    val isTracking: Boolean = false,
    val error: String? = null
)

class MapViewModel(context: Context) : ViewModel() {
    private val repository = FirebaseRepository()
    private val locationService = LocationService(context)

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var locationUpdateJob: Job? = null
    private var currentUserId: String? = null

    fun initialize(userId: String) {
        currentUserId = userId
        observeCurrentUser(userId)
        observeConnectedUsers(userId)
    }

    private fun observeCurrentUser(userId: String) {
        viewModelScope.launch {
            repository.observeCurrentUser(userId).collect { user ->
                _uiState.update { it.copy(currentUser = user) }
            }
        }
    }

    private fun observeConnectedUsers(userId: String) {
        viewModelScope.launch {
            repository.observeConnectedUsers(userId).collect { users ->
                _uiState.update { it.copy(connectedUsers = users) }
            }
        }
    }

    fun toggleTracking(enabled: Boolean) {
        val userId = currentUserId ?: return

        viewModelScope.launch {
            val result = repository.updateConnectionStatus(userId, enabled)

            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isTracking = enabled) }

                    if (enabled) {
                        startLocationUpdates(userId)
                    } else {
                        stopLocationUpdates()
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(error = e.message) }
                }
            )
        }
    }

    private fun startLocationUpdates(userId: String) {
        locationUpdateJob?.cancel()
        locationUpdateJob = viewModelScope.launch {
            locationService.getLocationUpdates(5000).collect { location ->
                repository.addLocationToRoute(
                    uid = userId,
                    latitud = location.latitude,
                    longitud = location.longitude
                )
            }
        }
    }

    private fun stopLocationUpdates() {
        locationUpdateJob?.cancel()
        locationUpdateJob = null
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun logout() {
        val userId = currentUserId ?: return

        viewModelScope.launch {
            // Desconectar al usuario antes de cerrar sesión
            if (_uiState.value.isTracking) {
                repository.updateConnectionStatus(userId, false)
            }
            stopLocationUpdates()
            repository.logoutUser()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLocationUpdates()
    }
}