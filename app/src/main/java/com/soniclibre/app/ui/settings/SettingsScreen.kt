// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.ui.common.outputDeviceName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AppLanguage
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.TestSignal
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.settingsSummaryRes
import com.soniclibre.app.ui.listening.ListeningTestDialog
import com.soniclibre.app.ui.theme.supportsDynamicColor

@Composable
fun SettingsScreen(
    onOpenConnectionInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    val effects by viewModel.effectsState.collectAsStateWithLifecycle()
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    val language by viewModel.language.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    var showEngineDialog by rememberSaveable { mutableStateOf(false) }
    var showConnectionDialog by rememberSaveable { mutableStateOf(false) }
    var showListeningTest by rememberSaveable { mutableStateOf(false) }
    var startFailed by rememberSaveable { mutableStateOf(false) }
    var overlayUnavailable by rememberSaveable { mutableStateOf(false) }
    val overlayGranted by viewModel.overlayPermissionGranted.collectAsStateWithLifecycle()
    val servicePreferences by viewModel.servicePreferences.collectAsStateWithLifecycle()
    var showBackgroundGuide by rememberSaveable { mutableStateOf(false) }
    var showTestSignalDialog by rememberSaveable { mutableStateOf(false) }
    var showForgetOutputs by rememberSaveable { mutableStateOf(false) }
    var ignoringBatteryOptimizations by remember { mutableStateOf(true) }
    val context = LocalContext.current
    // Re-checked whenever the screen resumes, e.g. after returning from system settings.
    var notificationsEnabled by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        ignoringBatteryOptimizations = viewModel.isIgnoringBatteryOptimizations()
        viewModel.refreshOverlayPermission()
        viewModel.refreshLanguage()
        onPauseOrDispose { }
    }

    // Wide windows: keep lines readable by limiting the width and centering the content.
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            SectionHeader(R.string.settings_section_appearance, showDivider = false)
            SettingsItem(
                title = stringResource(R.string.settings_theme),
                summary = stringResource(settings.themeMode.labelRes),
                onClick = { showThemeDialog = true },
            )
            if (supportsDynamicColor) {
                ToggleRow(
                    title = stringResource(R.string.settings_dynamic_color),
                    supportingText = stringResource(R.string.settings_dynamic_color_summary),
                    checked = settings.dynamicColor,
                    onCheckedChange = viewModel::setDynamicColor,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            SectionHeader(R.string.settings_section_audio)
            ToggleRow(
                title = stringResource(R.string.settings_background_service),
                supportingText = if (startFailed) {
                    stringResource(R.string.settings_service_start_failed)
                } else {
                    stringResource(R.string.settings_background_service_summary)
                },
                checked = effects.serviceRunning,
                onCheckedChange = { startFailed = !viewModel.setServiceRunning(it) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ToggleRow(
                title = stringResource(R.string.settings_start_on_boot),
                supportingText = stringResource(R.string.settings_start_on_boot_summary),
                checked = servicePreferences.startOnBoot,
                onCheckedChange = viewModel::setStartOnBoot,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            SettingsItem(
                title = stringResource(R.string.settings_background_guide),
                summary = stringResource(
                    if (ignoringBatteryOptimizations) {
                        R.string.settings_background_guide_ok
                    } else {
                        R.string.settings_background_guide_optimized
                    },
                ),
                onClick = { showBackgroundGuide = true },
            )
            ToggleRow(
                title = stringResource(R.string.settings_floating_panel),
                supportingText = stringResource(
                    when {
                        overlayUnavailable -> R.string.settings_floating_panel_unavailable
                        settings.floatingPanelEnabled && !overlayGranted -> R.string.settings_floating_panel_needs_permission
                        settings.floatingPanelEnabled && !effects.serviceRunning -> R.string.settings_floating_panel_needs_service
                        else -> R.string.settings_floating_panel_summary
                    },
                ),
                // On only when it can actually be shown; otherwise the summary says what is missing.
                checked = settings.floatingPanelEnabled && overlayGranted,
                onCheckedChange = { enable ->
                    val wantOn = enable || (settings.floatingPanelEnabled && !overlayGranted)
                    overlayUnavailable = !viewModel.setFloatingPanelEnabled(wantOn)
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (!notificationsEnabled) {
                SettingsItem(
                    title = stringResource(R.string.settings_notifications_open),
                    summary = stringResource(R.string.settings_notifications_off),
                    onClick = { openNotificationSettings(context) },
                )
            }
            SettingsItem(
                title = stringResource(R.string.settings_connection),
                summary = connectionSummary(effects.connectionMode, effects.globalSupport),
                onClick = { showConnectionDialog = true },
            )
            SettingsItem(
                title = stringResource(R.string.connection_info_title),
                summary = stringResource(R.string.connection_info_summary),
                onClick = onOpenConnectionInfo,
            )
            if (effects.connectionMode == ConnectionMode.Auto) {
                SettingsItem(
                    title = stringResource(R.string.settings_listening_test),
                    summary = stringResource(R.string.settings_listening_test_summary),
                    onClick = { showListeningTest = true },
                )
            }

            ToggleRow(
                title = stringResource(R.string.settings_correction),
                supportingText = stringResource(R.string.settings_correction_summary),
                checked = effects.correctionFeatureEnabled,
                onCheckedChange = viewModel::setCorrectionFeatureEnabled,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ToggleRow(
                title = stringResource(R.string.settings_output_profiles),
                supportingText = outputProfilesSummary(effects),
                checked = effects.outputProfilesEnabled,
                onCheckedChange = viewModel::setOutputProfilesEnabled,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (effects.outputProfilesEnabled && effects.otherSavedOutputs > 0) {
                SettingsItem(
                    title = stringResource(R.string.settings_output_forget),
                    summary = pluralStringResource(
                        R.plurals.settings_output_profiles_saved,
                        effects.otherSavedOutputs,
                        effects.otherSavedOutputs,
                    ),
                    onClick = { showForgetOutputs = true },
                )
            }

            SectionHeader(R.string.settings_section_language)
            SettingsItem(
                title = stringResource(R.string.settings_language),
                summary = stringResource(language.labelRes),
                onClick = { showLanguageDialog = true },
            )

            SectionHeader(R.string.settings_section_backup)
            PresetBackupSection()

            SectionHeader(R.string.settings_section_about)
            SettingsItem(
                title = stringResource(R.string.about_settings_item),
                summary = stringResource(R.string.about_settings_summary, BuildConfig.VERSION_NAME),
                onClick = onOpenAbout,
            )

            // Release builds show them only after seven taps on the version in About.
            if (BuildConfig.DEBUG || settings.developerToolsEnabled) {
                SectionHeader(R.string.dev_section)
                SettingsItem(
                    title = stringResource(R.string.dev_engine),
                    summary = engineSummary(effects.preferredEngine, effects.engine),
                    onClick = { showEngineDialog = true },
                )
                viewModel.testSignalPlayer?.let { player ->
                    val playing by player.playing.collectAsStateWithLifecycle()
                    SettingsItem(
                        title = stringResource(R.string.dev_test_signal),
                        summary = stringResource(testSignalLabelRes(playing)) + "\n" +
                            stringResource(R.string.dev_test_signal_summary),
                        onClick = { showTestSignalDialog = true },
                    )
                }
                ToggleRow(
                    title = stringResource(R.string.dev_simulate_global_unsupported),
                    supportingText = stringResource(R.string.dev_simulate_global_unsupported_summary),
                    checked = effects.simulateGlobalUnsupported,
                    onCheckedChange = viewModel::setSimulateGlobalUnsupported,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    val testSignalPlayer = viewModel.testSignalPlayer
    if (showTestSignalDialog && testSignalPlayer != null) {
        val playing by testSignalPlayer.playing.collectAsStateWithLifecycle()
        TestSignalDialog(
            current = playing,
            onSelect = {
                if (it == null) testSignalPlayer.stop() else testSignalPlayer.play(it)
                showTestSignalDialog = false
            },
            onDismiss = { showTestSignalDialog = false },
        )
    }

    if (showBackgroundGuide) {
        BackgroundGuideDialog(
            batteryOptimized = !ignoringBatteryOptimizations,
            hasVendorAutostart = viewModel.hasVendorAutostart,
            onOpenBattery = viewModel::openBatteryOptimizationSettings,
            onOpenAutostart = viewModel::openAutostartSettings,
            onDismiss = { showBackgroundGuide = false },
        )
    }

    if (showListeningTest) {
        ListeningTestDialog(onDismiss = { showListeningTest = false })
    }

    if (showForgetOutputs) {
        AlertDialog(
            onDismissRequest = { showForgetOutputs = false },
            title = { Text(stringResource(R.string.settings_output_forget_title)) },
            text = { Text(stringResource(R.string.settings_output_forget_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.forgetOtherOutputs()
                    showForgetOutputs = false
                }) { Text(stringResource(R.string.settings_output_forget_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showForgetOutputs = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showConnectionDialog) {
        ConnectionDialog(
            current = effects.connectionMode,
            onSelect = {
                viewModel.setConnectionMode(it)
                showConnectionDialog = false
            },
            onDismiss = { showConnectionDialog = false },
        )
    }

    if (showEngineDialog) {
        EngineDialog(
            current = effects.preferredEngine,
            available = effects.availableEngines,
            onSelect = {
                viewModel.setPreferredEngine(it)
                showEngineDialog = false
            },
            onDismiss = { showEngineDialog = false },
        )
    }

    if (showLanguageDialog) {
        LanguageDialog(
            current = language,
            onSelect = {
                showLanguageDialog = false
                // Android 13+ recreates the activity itself; older versions need it here.
                if (viewModel.setLanguage(it)) activity?.recreate()
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showThemeDialog) {
        ThemeDialog(
            current = settings.themeMode,
            onSelect = {
                viewModel.setThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }
}

@get:StringRes
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.System -> R.string.theme_system
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    }

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Some head units and custom ROMs have no such screen; the summary already explains the situation.
    }
}

@get:StringRes
private val ConnectionMode.labelRes: Int
    get() = when (this) {
        ConnectionMode.Auto -> R.string.connection_auto
        ConnectionMode.AppSessionsOnly -> R.string.connection_app_sessions
    }

@get:StringRes
private val ConnectionMode.summaryRes: Int
    get() = when (this) {
        ConnectionMode.Auto -> R.string.connection_auto_summary
        ConnectionMode.AppSessionsOnly -> R.string.connection_app_sessions_summary
    }

/** The chosen mode, plus what was found out about the global mix on this device (when tried). */
/** The description, followed by the current output while it is on. */
@Composable
private fun outputProfilesSummary(effects: AudioEffectsState): String {
    val summary = stringResource(R.string.settings_output_profiles_summary)
    val device = effects.outputDevice?.takeIf { effects.outputProfilesEnabled } ?: return summary
    return summary + "\n" + stringResource(R.string.settings_output_profiles_now, outputDeviceName(device))
}

@Composable
private fun connectionSummary(mode: ConnectionMode, support: GlobalSupport?): String {
    val label = stringResource(mode.labelRes)
    return if (support == null) label else label + "\n" + stringResource(support.settingsSummaryRes)
}

@Composable
private fun ConnectionDialog(current: ConnectionMode, onSelect: (ConnectionMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_connection)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                ConnectionMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = mode == current, role = Role.RadioButton, onClick = { onSelect(mode) })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == current, onClick = null)
                        Column(modifier = Modifier.padding(start = 16.dp)) {
                            Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(mode.summaryRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@StringRes
private fun engineLabelRes(engine: EqEngineType?): Int = when (engine) {
    null -> R.string.dev_engine_auto
    EqEngineType.DynamicsProcessing -> R.string.dev_engine_dynamics
    EqEngineType.Equalizer -> R.string.dev_engine_equalizer
}

@Composable
private fun engineSummary(preferred: EqEngineType?, active: EqEngineType?): String =
    stringResource(
        R.string.dev_engine_summary,
        stringResource(engineLabelRes(preferred)),
        if (active == null) stringResource(R.string.dev_engine_none) else stringResource(engineLabelRes(active)),
    )

@StringRes
private fun testSignalLabelRes(signal: TestSignal?): Int = when (signal) {
    null -> R.string.dev_test_signal_off
    TestSignal.PinkNoise -> R.string.dev_test_signal_pink
    TestSignal.Tone60Hz -> R.string.dev_test_signal_60
    TestSignal.Tone1kHz -> R.string.dev_test_signal_1k
    TestSignal.Tone10kHz -> R.string.dev_test_signal_10k
}

/** Debug-only: play a generated signal to hear the equalizer without a streaming app. */
@Composable
private fun TestSignalDialog(current: TestSignal?, onSelect: (TestSignal?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dev_test_signal)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                (listOf<TestSignal?>(null) + TestSignal.entries).forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = option == current, role = Role.RadioButton, onClick = { onSelect(option) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = null)
                        Text(stringResource(testSignalLabelRes(option)), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Debug-only: force an EQ engine so both can be verified on one device. */
@Composable
private fun EngineDialog(
    current: EqEngineType?,
    available: List<EqEngineType>,
    onSelect: (EqEngineType?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dev_engine)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                (listOf<EqEngineType?>(null) + EqEngineType.entries).forEach { option ->
                    val enabled = option == null || option in available
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = option == current,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = null, enabled = enabled)
                        Text(stringResource(engineLabelRes(option)), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun SectionHeader(@StringRes textRes: Int, showDivider: Boolean = true) {
    if (showDivider) HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsItem(
    title: String,
    summary: String,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    if (onClick != null) {
        ListItem(onClick = onClick, enabled = enabled, supportingContent = { Text(summary) }) { Text(title) }
    } else {
        ListItem(enabled = enabled, supportingContent = { Text(summary) }) { Text(title) }
    }
}

/** "Follow system" in the UI language, then each language in its own name (not translated). */
private val AppLanguage?.labelRes: Int
    get() = when (this) {
        null -> R.string.language_system
        AppLanguage.English -> R.string.language_name_en
        AppLanguage.TraditionalChinese -> R.string.language_name_zh_tw
        AppLanguage.SimplifiedChinese -> R.string.language_name_zh_cn
        AppLanguage.Japanese -> R.string.language_name_ja
        AppLanguage.Korean -> R.string.language_name_ko
        AppLanguage.Spanish -> R.string.language_name_es
        AppLanguage.French -> R.string.language_name_fr
        AppLanguage.German -> R.string.language_name_de
        AppLanguage.BrazilianPortuguese -> R.string.language_name_pt_br
    }

@Composable
private fun LanguageDialog(current: AppLanguage?, onSelect: (AppLanguage?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            // Ten options: scrollable for short windows such as head units in landscape.
            Column(modifier = Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                (listOf<AppLanguage?>(null) + AppLanguage.entries).forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = language == current,
                                role = Role.RadioButton,
                                onClick = { onSelect(language) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = language == current, onClick = null)
                        Text(stringResource(language.labelRes), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ThemeDialog(current: ThemeMode, onSelect: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = mode == current, role = Role.RadioButton, onClick = { onSelect(mode) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == current, onClick = null)
                        Text(stringResource(mode.labelRes), modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
