package com.soniclibre.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.soniclibre.app.ui.connection.ConnectionInfoScreen
import com.soniclibre.app.ui.equalizer.EqualizerScreen
import com.soniclibre.app.ui.player.PlayerScreen
import com.soniclibre.app.ui.presets.PresetsScreen
import com.soniclibre.app.ui.settings.SettingsScreen

@Composable
fun SonicLibreNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = EqualizerRoute,
        modifier = modifier,
    ) {
        composable<EqualizerRoute> { EqualizerScreen() }
        composable<PresetsRoute> { PresetsScreen() }
        composable<PlayerRoute> { PlayerScreen() }
        composable<SettingsRoute> {
            SettingsScreen(onOpenConnectionInfo = { navController.navigate(ConnectionInfoRoute) { launchSingleTop = true } })
        }
        composable<ConnectionInfoRoute> {
            ConnectionInfoScreen(onBack = { navController.popBackStack() })
        }
    }
}
