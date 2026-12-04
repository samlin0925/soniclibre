// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.soniclibre.app.ui.adaptive.LocalWindowSize
import com.soniclibre.app.ui.adaptive.WindowSize
import com.soniclibre.app.ui.equalizer.ImportCorrectionDialog
import com.soniclibre.app.ui.listening.ListeningTestDialog
import com.soniclibre.app.ui.navigation.AboutRoute
import com.soniclibre.app.ui.navigation.ConnectionInfoRoute
import com.soniclibre.app.ui.navigation.SonicLibreNavHost
import com.soniclibre.app.ui.navigation.TopLevelDestination

/**
 * Root composable: measures the window, provides [LocalWindowSize], and shows the navigation as a
 * bottom bar (compact width) or a side rail (wide or short windows: tablets, landscape phones,
 * head units).
 *
 * [listeningTestRequests] goes up when the floating panel's Check button opens the app; each new
 * value shows the listening test over whatever screen is open. AutoEq files opened or shared from
 * other apps are confirmed in a dialog over whatever screen is open, too.
 */
@Composable
fun SonicLibreApp(listeningTestRequests: Int = 0) {
    var showListeningTest by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(listeningTestRequests) {
        if (listeningTestRequests > 0) showListeningTest = true
    }
    if (showListeningTest) {
        ListeningTestDialog(onDismiss = { showListeningTest = false })
    }
    // An AutoEq file opened or shared from another app, waiting for the user to confirm.
    ImportCorrectionDialog()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowSize = WindowSize(maxWidth.value, maxHeight.value)
        CompositionLocalProvider(LocalWindowSize provides windowSize) {
            if (windowSize.useNavigationRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // The rail handles the start, top and bottom system insets itself.
                    NavigationRail {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationRailItem(
                                selected = currentDestination.isSelected(destination),
                                onClick = { navController.navigateToTopLevel(destination) },
                                icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                                label = { NavLabel(destination) },
                            )
                        }
                    }
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom,
                        ),
                    ) { innerPadding ->
                        SonicLibreNavHost(
                            navController = navController,
                            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
                        )
                    }
                }
            } else {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            TopLevelDestination.entries.forEach { destination ->
                                NavigationBarItem(
                                    selected = currentDestination.isSelected(destination),
                                    onClick = { navController.navigateToTopLevel(destination) },
                                    icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                                    label = { NavLabel(destination) },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    SonicLibreNavHost(
                        navController = navController,
                        modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
                    )
                }
            }
        }
    }
}

/** Single line: with large font scales, labels must not break mid-word. */
@Composable
private fun NavLabel(destination: TopLevelDestination) {
    Text(stringResource(destination.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Child screens keep their parent tab selected. */
private fun NavDestination?.isSelected(destination: TopLevelDestination): Boolean {
    if (this == null) return false
    if (isOn(destination.route::class)) return true
    return destination == TopLevelDestination.Settings && (isOn(ConnectionInfoRoute::class) || isOn(AboutRoute::class))
}

private fun NavDestination.isOn(route: kotlin.reflect.KClass<*>): Boolean = hierarchy.any { it.hasRoute(route) }

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
