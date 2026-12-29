package com.example.routewise.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.routewise.R
import com.example.routewise.routing.CachedWalkingPath
import com.example.routewise.routing.WalkingPathCache
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun WalkingCacheScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val cache = remember(context) { WalkingPathCache.get(context) }
    val state by cache.state.collectAsState()
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(cache) {
        try { cache.refresh() } catch (_: IOException) { failed = true }
        finally { loading = false }
    }
    RouteWiseListScreen {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.sm)) {
                RouteWiseListHeader(
                    title = stringResource(R.string.walking_cache_title),
                    description = stringResource(R.string.walking_cache_description),
                    backLabel = stringResource(R.string.back_to_planner),
                    onBack = onBack,
                )
                Text(
                    stringResource(R.string.walking_cache_total, state.paths.size, Formatter.formatShortFileSize(context, state.bytes)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (failed) {
                    RouteWiseErrorText(stringResource(R.string.walking_cache_error))
                    RouteWiseTextButton(onClick = {
                        loading = true
                        failed = false
                        scope.launch {
                            try { cache.refresh() } catch (_: IOException) { failed = true }
                            finally { loading = false }
                        }
                    }, enabled = !busy) { Text(stringResource(R.string.saved_metro_retry)) }
                }
                if (state.paths.isNotEmpty()) {
                    RouteWiseTextButton(onClick = { confirmClear = true }, enabled = !busy) {
                        Text(stringResource(R.string.walking_cache_clear))
                    }
                }
            }
        }
        if (loading) item { RouteWiseStatusText(stringResource(R.string.walking_cache_loading)) }
        else if (state.paths.isEmpty() && !failed) item { RouteWiseStatusText(stringResource(R.string.walking_cache_empty)) }
        if (!loading) {
            items(state.paths, key = { it.id }) { path ->
                WalkingCacheCard(path, !busy) {
                    busy = true
                    failed = false
                    scope.launch {
                        try { cache.remove(path.id) } catch (_: IOException) { failed = true }
                        finally { busy = false }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.walking_cache_clear)) },
            text = { Text(stringResource(R.string.walking_cache_clear_confirm)) },
            confirmButton = {
                RouteWiseTextButton(onClick = {
                    confirmClear = false
                    busy = true
                    failed = false
                    scope.launch {
                        try { cache.clear() } catch (_: IOException) { failed = true }
                        finally { busy = false }
                    }
                }) { Text(stringResource(R.string.walking_cache_clear)) }
            },
            dismissButton = {
                RouteWiseTextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.map_picker_cancel)) }
            },
        )
    }
}

@Composable
private fun WalkingCacheCard(path: CachedWalkingPath, enabled: Boolean, onDelete: () -> Unit) {
    val context = LocalContext.current
    val fetched = remember(path.fetchedAtMillis) {
        Instant.ofEpochMilli(path.fetchedAtMillis).atZone(ZoneId.of("Asia/Tehran"))
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
    fun coordinate(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    val start = coordinate(path.source.latitude, path.source.longitude)
    val end = coordinate(path.target.latitude, path.target.longitude)
    val deleteLabel = stringResource(R.string.walking_cache_delete_description, start, end)
    RouteWiseCard {
        Column(Modifier.fillMaxWidth().padding(RouteWiseSpacing.lg), verticalArrangement = Arrangement.spacedBy(RouteWiseSpacing.xs)) {
            Text(stringResource(R.string.walking_cache_from, start), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.walking_cache_to, end), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.walking_cache_measure, path.meters.roundToInt(), ceil(path.seconds / 60.0).toInt()), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.walking_cache_saved, fetched, Formatter.formatShortFileSize(context, path.byteCount)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(path.provider, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RouteWiseTextButton(onClick = onDelete, enabled = enabled, modifier = Modifier.semantics { contentDescription = deleteLabel }) { Text(stringResource(R.string.walking_cache_delete)) }
        }
    }
}
