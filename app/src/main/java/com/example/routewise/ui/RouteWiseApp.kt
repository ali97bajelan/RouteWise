package com.example.routewise.ui

import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.example.routewise.R

private val Amber = Color(0xFFF59E0B)
private val Cyan = Color(0xFF06B6D4)
private val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF111827),
    secondary = Cyan,
    background = Color(0xFF0C0F14),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0C0F14),
    onSurface = Color(0xFFF8FAFC),
    surfaceContainerLow = Color(0xFF151A22),
    surfaceContainer = Color(0xFF1D2430),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2A3342),
)
private val LightColors = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    secondary = Color(0xFF0E7490),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0C0F14),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0C0F14),
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
)
private val Space = FontFamily(Font(R.font.space_grotesk))
private val Inter = FontFamily(Font(R.font.inter))
private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Space, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Space, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun RouteWiseApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE) }
    var theme by remember { mutableStateOf(preferences.getString("theme", "system") ?: "system") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val direction = if (locale.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(colorScheme = if (theme == "dark" || (theme == "system" && isSystemInDarkTheme())) DarkColors else LightColors, typography = AppTypography) {
            var showStationDirectory by rememberSaveable { mutableStateOf(false) }
            var showSavedJourneys by rememberSaveable { mutableStateOf(false) }
            val showingSecondaryScreen = showStationDirectory || showSavedJourneys
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize().then(
                        if (showingSecondaryScreen) Modifier.clearAndSetSemantics { } else Modifier,
                    ),
                ) {
                    TehranMetroPlannerScreen(
                        onBrowseStations = { showStationDirectory = true },
                        onBrowseSavedJourneys = { showSavedJourneys = true },
                        onSettings = { showSettings = true },
                    )
                }
                if (showingSecondaryScreen) {
                    BackHandler {
                        showStationDirectory = false
                        showSavedJourneys = false
                    }
                    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent() }
                    }) {
                        if (showStationDirectory) {
                            StationDirectoryScreen(onBack = { showStationDirectory = false })
                        } else {
                            SavedMetroJourneysScreen(onBack = { showSavedJourneys = false })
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
                )
            }
        }
    }
}

@Composable
private fun SettingsDialog(theme: String, language: String, onTheme: (String) -> Unit, onLanguage: (String) -> Unit, onDismiss: () -> Unit) {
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
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
    )
}

@Composable
private fun SettingOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
