package com.example.firebasetracker.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.firebasetracker.ui.screens.AuthScreen
import com.example.firebasetracker.ui.screens.MapScreen
import com.example.firebasetracker.ui.screens.ProfileScreen
import com.example.firebasetracker.viewmodel.AuthViewModel
import com.example.firebasetracker.viewmodel.MapViewModel
import com.example.firebasetracker.viewmodel.ProfileViewModel

sealed class Screen(val route: String) {
    object Auth : Screen("auth")
    object Map : Screen("map/{userId}") {
        fun createRoute(userId: String) = "map/$userId"
    }
    object Profile : Screen("profile/{userId}") {
        fun createRoute(userId: String) = "profile/$userId"
    }
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Auth.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Auth.route) {
            val authViewModel: AuthViewModel = viewModel()
            AuthScreen(
                viewModel = authViewModel,
                onAuthSuccess = { userId ->
                    navController.navigate(Screen.Map.createRoute(userId)) {
                        popUpTo(Screen.Auth.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Map.route) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val mapViewModel: MapViewModel = viewModel(
                factory = MapViewModelFactory(navController.context)
            )

            MapScreen(
                userId = userId,
                viewModel = mapViewModel,
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.createRoute(userId))
                },
                onLogout = {
                    navController.navigate(Screen.Auth.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Profile.route) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val profileViewModel: ProfileViewModel = viewModel()

            ProfileScreen(
                userId = userId,
                viewModel = profileViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}

// Factory para MapViewModel que requiere Context
class MapViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MapViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MapViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}