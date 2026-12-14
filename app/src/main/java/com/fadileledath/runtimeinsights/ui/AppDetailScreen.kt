package com.fadileledath.runtimeinsights.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fadileledath.runtimeinsights.AppChoice
import com.fadileledath.runtimeinsights.AppIconCache
import com.fadileledath.runtimeinsights.DetailState
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun AppDetailScreen(app: AppChoice, detail: DetailState, icons: AppIconCache, back: () -> Unit, retry: () -> Unit) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            AppIcon(app.packageName, app.name, icons)
            Column(Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.titleLarge)
                Text("All recorded history", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(state = scroll, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (detail.loading) item {
                Panel { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp); Text("Analyzing your sessions…") } }
            }
            detail.error?.let { error -> item { MessageCard("Analysis unavailable", error, Icons.Outlined.Info, "Try again", retry) } }
            val analysis = detail.analysis
            if (analysis != null) {
                item {
                    Panel {
                        Text("A typical visit", style = MaterialTheme.typography.titleMedium)
                        Text(minutes(analysis.medianMinutes), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                        Text("Half your sessions are shorter than this; half are longer.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            DetailMetric("Total time", minutes(analysis.totalMinutes), Modifier.weight(1f))
                            DetailMetric("Sessions", analysis.sessionCount.toString(), Modifier.weight(1f))
                            DetailMetric("Average", minutes(analysis.meanMinutes), Modifier.weight(1f))
                        }
                    }
                }
                item { ChartSection("Time over the weeks", "Calendar weeks beginning Monday. Weeks without sessions are included. Showing up to the most recent 52 weeks.", "Week starting", "Time spent") { WeeklyUsageChart(analysis.weeklyUsage.takeLast(52)) } }
                item { ChartSection("How long you stay", "Each bar counts sessions in a ten-minute range. The final bar includes any longer sessions beyond the chart range.", "Session length", "Sessions") { HistogramChart(analysis) } }
                item { Panel { Text("Longer visits", style = MaterialTheme.typography.titleMedium); Text("95% of your sessions finish within ${minutes(analysis.p95Minutes)}. Your longest recorded visit was ${minutes(analysis.longestMinutes)}.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Session patterns", style = MaterialTheme.typography.titleLarge); Text("Explore what happens as a visit goes on", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = advanced, onCheckedChange = { advanced = it }, modifier = Modifier.semantics { contentDescription = "Show advanced session patterns" })
                    }
                }
                if (advanced) {
                    item { ChartSection("Still in the app", "The share of recorded sessions that lasted at least this long. Charts cover up to the first 24 hours.", "Minutes elapsed", "Sessions still going") { LineChart(analysis.survival, MaterialTheme.colorScheme.primary, 1f) { "${(it * 100).roundToInt()}%" } } }
                    item { ChartSection("Time you might have left", "Average remaining time among visits that reached this minute. Shading marks estimates supported by at least 15 sessions. Faded estimates have less data behind them.", "Minutes already spent", "Minutes remaining") { LineChart(analysis.residualLife, MaterialTheme.colorScheme.secondary, max(1f, analysis.residualLife.maxOrNull() ?: 1f), analysis.reliableThroughMinute) { "${it.roundToInt()}m" } } }
                    item { ChartSection("Chance of finishing soon", "Among visits still going at each minute, the share that ended in the next five minutes. Estimates get noisier as fewer sessions remain.", "Minutes elapsed", "Ending within 5 minutes") { LineChart(analysis.hazard, MaterialTheme.colorScheme.primary, 1f) { "${(it * 100).roundToInt()}%" } } }
                    item { Panel { Text("Why long sessions matter", style = MaterialTheme.typography.titleMedium); Text("A randomly selected visit averages ${minutes(analysis.meanMinutes)}. Weighting visits by the time they occupy raises that to ${minutes(analysis.lengthBiasedMeanMinutes)}. Long visits shape more of your time.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                }
            } else if (!detail.loading && detail.error == null) item { EmptyCard("No sessions to analyze", "Completed sessions will appear after the next collection.", Icons.Outlined.Info) }
            item { Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
@Composable private fun DetailMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, fontWeight = FontWeight.SemiBold) }
}
@Composable
internal fun ChartSection(title: String, description: String, xAxis: String, yAxis: String, chart: @Composable () -> Unit) {
    var explanation by rememberSaveable { mutableStateOf(false) }
    Panel {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(yAxis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = "$title. $description" }) { chart() }
        Text(xAxis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { explanation = !explanation }, contentPadding = PaddingValues(0.dp)) { Icon(Icons.Outlined.Info, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text(if (explanation) "Hide explanation" else "How to read this") }
        if (explanation) Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
