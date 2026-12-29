package com.example.routewise.ui

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.routewise.R

internal enum class SecondaryScreen { PLANNER, STATIONS, SAVED_JOURNEYS }

internal fun secondaryScreenFromSavedState(stations: Boolean, savedJourneys: Boolean): SecondaryScreen =
    when {
        stations -> SecondaryScreen.STATIONS
        savedJourneys -> SecondaryScreen.SAVED_JOURNEYS
        else -> SecondaryScreen.PLANNER
    }

internal fun secondaryScreenSavedFlags(screen: SecondaryScreen): Pair<Boolean, Boolean> =
    (screen == SecondaryScreen.STATIONS) to (screen == SecondaryScreen.SAVED_JOURNEYS)

@Composable
fun RouteWiseApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE) }
    var theme by remember { mutableStateOf(preferences.getString("theme", "system") ?: "system") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val direction = if (locale.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        RouteWiseTheme(dark = theme == "dark" || (theme == "system" && isSystemInDarkTheme())) {
            // Keep the two legacy saveable slots so restored activity state remains readable.
            var showStationDirectory by rememberSaveable { mutableStateOf(false) }
            var showSavedJourneys by rememberSaveable { mutableStateOf(false) }
            var showWalkingCache by rememberSaveable { mutableStateOf(false) }
            val secondaryScreen = secondaryScreenFromSavedState(showStationDirectory, showSavedJourneys)
            fun navigateTo(screen: SecondaryScreen) {
                val (showStations, showSaved) = secondaryScreenSavedFlags(screen)
                showStationDirectory = showStations
                showSavedJourneys = showSaved
            }
            val showingSecondaryScreen = showWalkingCache || secondaryScreen != SecondaryScreen.PLANNER
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize().then(
                        if (showingSecondaryScreen) Modifier.clearAndSetSemantics { } else Modifier,
                    ),
                ) {
                    TehranMetroPlannerScreen(
                        onBrowseStations = { navigateTo(SecondaryScreen.STATIONS) },
                        onBrowseSavedJourneys = { navigateTo(SecondaryScreen.SAVED_JOURNEYS) },
                        onSettings = { showSettings = true },
                    )
                }
                if (showingSecondaryScreen) {
                    BackHandler { if (showWalkingCache) showWalkingCache = false else navigateTo(SecondaryScreen.PLANNER) }
                    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent() }
                    }) {
                        if (showWalkingCache) {
                            WalkingCacheScreen(onBack = { showWalkingCache = false })
                        } else when (secondaryScreen) {
                            SecondaryScreen.STATIONS -> StationDirectoryScreen(onBack = { navigateTo(SecondaryScreen.PLANNER) })
                            SecondaryScreen.SAVED_JOURNEYS -> SavedMetroJourneysScreen(onBack = { navigateTo(SecondaryScreen.PLANNER) })
                            else -> Unit
                        }
                    }
                }
            }
            if (showSettings) {
                SettingsDialog(
                    theme = theme,
                    language = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
                    onTheme = {
                        theme = it
                        preferences.edit().putString("theme", it).apply()
                    },
                    onLanguage = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) },
                    onDismiss = { showSettings = false },
                    onWalkingCache = { showSettings = false; showWalkingCache = true },
                )
            }
        }
    }
}

@Composable
private fun SettingsDialog(theme: String, language: String, onTheme: (String) -> Unit, onLanguage: (String) -> Unit, onDismiss: () -> Unit, onWalkingCache: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                SettingOption(stringResource(R.string.settings_system), language.isEmpty()) { onLanguage("") }
                SettingOption("فارسی", language.startsWith("fa")) { onLanguage("fa") }
                SettingOption("English", language.startsWith("en")) { onLanguage("en") }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
                SettingOption(stringResource(R.string.settings_system), theme == "system") { onTheme("system") }
                SettingOption(stringResource(R.string.settings_light), theme == "light") { onTheme("light") }
                SettingOption(stringResource(R.string.settings_dark), theme == "dark") { onTheme("dark") }
                Spacer(Modifier.height(16.dp))
                RouteWiseTextButton(onClick = onWalkingCache) { Text(stringResource(R.string.walking_cache_title)) }
            }
        },
        confirmButton = { RouteWiseTextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
    )
}

@Composable
private fun SettingOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = RouteWiseMinimumTouchTarget).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
