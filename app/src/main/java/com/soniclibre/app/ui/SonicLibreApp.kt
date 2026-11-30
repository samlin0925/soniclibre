package com.soniclibre.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.soniclibre.app.ui.navigation.ConnectionInfoRoute
import com.soniclibre.app.ui.navigation.PlayerRoute
import com.soniclibre.app.ui.navigation.SonicLibreNavHost
import com.soniclibre.app.ui.navigation.TopLevelDestination
import com.soniclibre.app.ui.player.MiniPlayer
import com.soniclibre.app.ui.player.PlayerViewModel

/** Root composable: navigation host, mini player and bottom navigation bar. */
@Composable
fun SonicLibreApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            Column {
                if (currentDestination?.isOn(PlayerRoute::class) != true) {
                    MiniPlayer(
                        state = playerState,
                        onOpenPlayer = { navController.navigateToTopLevel(TopLevelDestination.Player) },
                        onTogglePlay = playerViewModel::togglePlayPause,
                    )
                }
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentDestination?.isOn(destination.route::class) == true ||
                                // Child screens keep their parent tab selected.
                                (destination == TopLevelDestination.Settings &&
                                    currentDestination?.isOn(ConnectionInfoRoute::class) == true),
                            onClick = { navController.navigateToTopLevel(destination) },
                            icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                            // Single line: with large font scales, labels must not break mid-word.
                            label = {
                                Text(
                                    stringResource(destination.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        SonicLibreNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

private fun NavDestination.isOn(route: kotlin.reflect.KClass<*>): Boolean = hierarchy.any { it.hasRoute(route) }

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
