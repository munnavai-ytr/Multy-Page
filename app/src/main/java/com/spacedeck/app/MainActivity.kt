package com.spacedeck.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.spacedeck.app.lock.LockGate
import com.spacedeck.app.ui.screens.SpaceScreen
import com.spacedeck.app.ui.spaces.SpacesHomeScreen
import com.spacedeck.app.ui.settings.SettingsScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SpaceDeckRoot()
                }
            }
        }
        // Lock gate must live outside Compose so it can show BiometricPrompt on cold start.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                LockGate.checkAndPrompt(this@MainActivity)
            }
        }
    }
}

@Composable
fun SpaceDeckRoot() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            SpacesHomeScreen(
                onOpenSpace = { navController.navigate("space/${it}") }
            )
        }
        composable("space/{spaceId}") { backStackEntry ->
            val spaceId = backStackEntry.arguments?.getString("spaceId") ?: "0"
            SpaceScreen(
                spaceId = spaceId.toLong(),
                onExit = { navController.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
