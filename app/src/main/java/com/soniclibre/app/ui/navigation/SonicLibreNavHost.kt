package com.soniclibre.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.soniclibre.app.R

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
        // Screens are skeletons until phase 3 (04_UI_DEVELOPMENT.md) implements them.
        composable<EqualizerRoute> { SkeletonScreen(R.string.nav_equalizer) }
        composable<PresetsRoute> { SkeletonScreen(R.string.nav_presets) }
        composable<PlayerRoute> { SkeletonScreen(R.string.nav_player) }
        composable<SettingsRoute> { SkeletonScreen(R.string.nav_settings) }
    }
}

/** Plain title-only screen used while the real screens are not yet built. */
@Composable
private fun SkeletonScreen(@StringRes titleRes: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(R.string.screen_not_implemented),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
