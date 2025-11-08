package com.example.firebasetracker.ui.screens

import android.Manifest
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.firebasetracker.model.User
import com.example.firebasetracker.viewmodel.MapViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun MapScreen(
    userId: String,
    viewModel: MapViewModel,
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var showMenu by remember { mutableStateOf(false) }

    val locationPermissions = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    LaunchedEffect(userId) {
        viewModel.initialize(userId)
        if (!locationPermissions.allPermissionsGranted) {
            locationPermissions.launchMultiplePermissionRequest()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rastreador de Ubicación") },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menú")
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar perfil") },
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            onClick = {
                                showMenu = false
                                onNavigateToProfile()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Cerrar sesión") },
                            leadingIcon = { Icon(Icons.Default.Logout, null) },
                            onClick = {
                                showMenu = false
                                viewModel.logout()
                                onLogout()
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (!locationPermissions.allPermissionsGranted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.LocationOff,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Se requieren permisos de ubicación")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { locationPermissions.launchMultiplePermissionRequest() }) {
                        Text("Solicitar permisos")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Switch de conexión
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (uiState.currentUser?.conectado == true)
                                    Icons.Default.LocationOn else Icons.Default.LocationOff,
                                contentDescription = null,
                                tint = if (uiState.currentUser?.conectado == true)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.currentUser?.conectado == true)
                                    "Conectado" else "No conectado",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Switch(
                            checked = uiState.currentUser?.conectado ?: false,
                            onCheckedChange = { viewModel.toggleTracking(it) }
                        )
                    }
                }

                // Mapa
                MapView(
                    currentUser = uiState.currentUser,
                    connectedUsers = uiState.connectedUsers
                )
            }
        }

        // Mostrar errores
        uiState.error?.let { error ->
            Snackbar(
                modifier = Modifier.padding(16.dp),
                action = {
                    TextButton(onClick = { viewModel.clearError() }) {
                        Text("OK")
                    }
                }
            ) {
                Text(error)
            }
        }
    }
}

@Composable
fun MapView(
    currentUser: User?,
    connectedUsers: List<User>
) {
    val defaultLocation = LatLng(4.6097, -74.0817) // Bogotá
    val currentLocation = currentUser?.let {
        LatLng(it.latitud, it.longitud)
    } ?: defaultLocation

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(currentLocation, 15f)
    }

    LaunchedEffect(currentUser?.latitud, currentUser?.longitud) {
        if (currentUser != null && currentUser.latitud != 0.0 && currentUser.longitud != 0.0) {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(
                LatLng(currentUser.latitud, currentUser.longitud),
                cameraPositionState.position.zoom
            )
        }
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(isMyLocationEnabled = false)
    ) {
        // Marcador del usuario actual
        currentUser?.let { user ->
            if (user.latitud != 0.0 && user.longitud != 0.0) {
                Marker(
                    state = MarkerState(position = LatLng(user.latitud, user.longitud)),
                    title = "Tú",
                    snippet = user.nombre,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                )

                // Polyline de la ruta del usuario actual
                if (user.ruta.size > 1) {
                    Polyline(
                        points = user.ruta.map { LatLng(it.latitud, it.longitud) },
                        color = Color.Blue,
                        width = 8f
                    )
                }
            }
        }

        // Marcadores y rutas de otros usuarios conectados
        connectedUsers.forEach { user ->
            if (user.latitud != 0.0 && user.longitud != 0.0) {
                Marker(
                    state = MarkerState(position = LatLng(user.latitud, user.longitud)),
                    title = user.nombre,
                    snippet = "Usuario conectado",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                )

                // Polyline de la ruta de otros usuarios
                if (user.ruta.size > 1) {
                    Polyline(
                        points = user.ruta.map { LatLng(it.latitud, it.longitud) },
                        color = Color.Red,
                        width = 8f
                    )
                }
            }
        }
    }
}