package com.fadileledath.runtimeinsights.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fadileledath.runtimeinsights.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun RuntimeInsightsApp(viewModel: MainViewModel, openUsageAccess: () -> Unit, createExport: () -> Unit, chooseImport: () -> Unit) = InsightsTheme {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail by viewModel.detailState.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableIntStateOf(0) }
    var detailOrigin by rememberSaveable { mutableIntStateOf(1) }
    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
    var search by rememberSaveable { mutableStateOf("") }
    var sortByName by rememberSaveable { mutableStateOf(false) }
    val overviewScroll = rememberLazyListState()
    val appsScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()
    val selected = detail.selected.takeIf { destination == 1 && state.insightsVisible }
    fun closeDetails() { viewModel.clearSelectedApp(); destination = detailOrigin }
    BackHandler(enabled = selected != null || destination != 0) {
        if (selected != null) closeDetails() else destination = 0
    }
    val openApp: (AppChoice) -> Unit = { app ->
        detailOrigin = destination
        viewModel.selectApp(app)
        destination = 1
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                listOf("Overview" to Icons.Outlined.BarChart, "Apps" to Icons.Outlined.Apps, "Settings" to Icons.Outlined.Settings).forEachIndexed { index, (title, icon) ->
                    NavigationBarItem(selected = destination == index, onClick = {
                        if (index == 1) { viewModel.clearSelectedApp(); detailOrigin = 1 }
                        destination = index
                    }, icon = { Icon(icon, null) }, label = { Text(title) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                selected != null -> key(selected.packageName) {
                    AppDetailScreen(selected, detail, viewModel.icons, ::closeDetails, { viewModel.selectApp(selected) })
                }
                destination == 0 -> OverviewScreen(state, period, { period = it }, overviewScroll, viewModel.icons,
                    viewModel::refresh, openUsageAccess, { destination = 2 }, { destination = 1 }, openApp)
                destination == 1 -> AppsScreen(state, detail, search, { search = it }, sortByName, { sortByName = it },
                    appsScroll, viewModel.icons, openApp, { destination = 2 }, chooseImport)
                else -> SettingsScreen(state, settingsScroll, openUsageAccess, createExport, chooseImport, viewModel::setInsightDisplayDelay)
            }
        }
    }
}

@Composable
private fun OverviewScreen(state: DashboardState, period: UsagePeriod, setPeriod: (UsagePeriod) -> Unit, scroll: LazyListState,
    icons: AppIconCache, refresh: () -> Unit, openUsageAccess: () -> Unit, openSettings: () -> Unit, openApps: () -> Unit, openApp: (AppChoice) -> Unit) {
    val apps = if (period == UsagePeriod.TODAY) state.todayApps else state.weekApps
    val total = if (period == UsagePeriod.TODAY) state.todayMs else state.weekMs
    LazyColumn(state = scroll, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item(key = "heading") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("RUNTIME INSIGHTS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp)
                    Text("Your time, at a glance", style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(onClick = refresh, enabled = !state.loading) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Refresh, "Refresh usage")
                }
            }
        }
        state.error?.let { error -> item(key = "error") { MessageCard("Update unavailable", error, Icons.Outlined.Info, "Try again", refresh) } }
        if (!state.hasPermission && !state.loading) item(key = "permission") {
            MessageCard("Connect your usage history", "Allow Usage Access to see how you spend time in your apps. Your history stays on this device.", Icons.Outlined.Lock, "Allow Usage Access", openUsageAccess)
        }
        if (!state.insightsVisible) {
            item(key = "waiting") { WaitingCard(state.daysUntilInsights, openSettings) }
        } else {
            item(key = "period") { PeriodPicker(period, setPeriod) }
            item(key = "summary") {
                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (period == UsagePeriod.TODAY) "Time in apps today" else "Time in apps · last 7 days", style = MaterialTheme.typography.titleMedium)
                        Text(if (state.lastUpdated == null && state.loading) "—" else duration(total), fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Text("${apps.sumOf { it.sessionCount }} sessions", style = MaterialTheme.typography.bodyMedium)
                            Text("${apps.size} apps", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(if (period == UsagePeriod.TODAY) "Completed sessions since midnight" else "${duration(state.weekMs / 7)} per day across this window", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
                    }
                }
            }
            item(key = "trend") { WeekTrend(state.days) }
            if (apps.isNotEmpty()) item(key = "pattern") {
                val first = apps.first()
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(18.dp)).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Lightbulb, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("${first.name} accounts for ${share(first.durationMs, total)}% of your recorded time ${if (period == UsagePeriod.TODAY) "today" else "in the last 7 days"}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            item(key = "app-heading") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Most used ${if (period == UsagePeriod.TODAY) "today" else "this week"}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = openApps) { Text("All apps") }
                }
            }
            if (apps.isEmpty()) item(key = "empty") {
                EmptyCard(if (state.loading) "Loading your history" else "A fresh start", if (state.loading) "Saved sessions will appear here shortly." else "No completed sessions in this window. Use a few apps, then refresh to see your time here.", Icons.Outlined.Schedule)
            }
            items(apps.take(8), key = { it.packageName }, contentType = { "app" }) { app ->
                UsageRow(app.name, app.packageName, app.durationMs, "${app.sessionCount} sessions · ${share(app.durationMs, total)}%", icons,
                    app.durationMs.toFloat() / total.coerceAtLeast(1), { openApp(AppChoice(app.name, app.packageName)) })
            }
            item(key = "footnote") {
                val updated = state.lastUpdated?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a")) }
                Text("On-device history${updated?.let { " · Updated $it" } ?: ""}\nSessions appear after you leave an app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PeriodPicker(period: UsagePeriod, setPeriod: (UsagePeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        UsagePeriod.entries.forEach { option ->
            Surface(onClick = { setPeriod(option) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                color = if (option == period) MaterialTheme.colorScheme.surface else Color.Transparent,
                selected = period == option) {
                Text(option.label, Modifier.padding(vertical = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontWeight = if (option == period) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun WeekTrend(days: List<DayUsage>) {
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Your week", style = MaterialTheme.typography.titleMedium)
            Text("Daily time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val maximum = days.maxOfOrNull { it.durationMs }?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { index, day ->
                Column(Modifier.weight(1f).semantics { contentDescription = "${day.date}: ${duration(day.durationMs)}" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height((day.durationMs.toFloat() / maximum * 90).coerceAtLeast(4f).dp)
                            .background(if (index == days.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)))
                    }
                    Text(day.date.format(DateTimeFormatter.ofPattern("EEEEE")), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AppsScreen(state: DashboardState, detail: DetailState, search: String, setSearch: (String) -> Unit, sortByName: Boolean,
    setSort: (Boolean) -> Unit, scroll: LazyListState, icons: AppIconCache, openApp: (AppChoice) -> Unit, openSettings: () -> Unit, chooseImport: () -> Unit) {
    val filtered = remember(detail.apps, search, sortByName) {
        detail.apps.filter { it.name.contains(search, true) || it.packageName.contains(search, true) }
            .let { if (sortByName) it.sortedBy { app -> app.name.lowercase() } else it }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your apps", style = MaterialTheme.typography.headlineLarge)
            Text("Find an app. Understand your habits.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.insightsVisible) {
                OutlinedTextField(value = search, onValueChange = setSearch, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Search apps") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { setSearch("") }) { Icon(Icons.Outlined.Close, "Clear search") } }, shape = RoundedCornerShape(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${filtered.size} apps · all recorded history", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { setSort(!sortByName) }) { Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (sortByName) "A–Z" else "Most used") }
                }
            }
        }
        LazyColumn(state = scroll, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!state.insightsVisible) item { WaitingCard(state.daysUntilInsights, openSettings) }
            else if (filtered.isEmpty()) item {
                if (search.isNotBlank()) EmptyCard("No matching apps", "Try another app name or clear your search.", Icons.Outlined.Search)
                else MessageCard("Your history starts here", "Completed sessions will appear after collection. You can also restore an existing history export.", Icons.Outlined.Apps, "Import history", chooseImport)
            }
            else items(filtered, key = { it.packageName }, contentType = { "app" }) { app ->
                UsageRow(app.name, app.packageName, app.durationMs, "${app.sessionCount} recorded sessions", icons, null, { openApp(app) })
            }
        }
    }
}

@Composable
private fun UsageRow(name: String, packageName: String, time: Long, subtitle: String, icons: AppIconCache, fraction: Float?, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(packageName, name, icons)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(duration(time), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            fraction?.let { LinearProgressIndicator(progress = { it.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant) }
        }
    }
}

@Composable
internal fun AppIcon(packageName: String, name: String, icons: AppIconCache) {
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, packageName, icons) { value = icons.load(packageName) }
    val bitmap = icon
    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(44.dp))
    else Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text(name.firstOrNull()?.uppercase() ?: "?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsScreen(state: DashboardState, scroll: LazyListState, openUsageAccess: () -> Unit, createExport: () -> Unit,
    chooseImport: () -> Unit, setDelay: (Int) -> Unit) {
    var delay by rememberSaveable(state.displayDelayDays) { mutableFloatStateOf(state.displayDelayDays.toFloat()) }
    LazyColumn(state = scroll, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Text("Settings", style = MaterialTheme.typography.headlineLarge); Text("Your history, your control.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item {
            Panel {
                SectionLabel(Icons.Outlined.Lock, "Private by design")
                Text("Usage history is stored on this device. Export a copy whenever you need it.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Usage Access", style = MaterialTheme.typography.titleMedium); Text(if (state.hasPermission) "Enabled · collecting completed sessions" else "Permission needed to collect sessions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    TextButton(onClick = openUsageAccess) { Text(if (state.hasPermission) "Manage" else "Enable") }
                }
            }
        }
        item {
            Panel {
                SectionLabel(Icons.Outlined.FolderOpen, "History & backup")
                Text("Save your full session history as JSON, or restore a previous export. Matching sessions are skipped when importing.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = createExport, enabled = !state.exporting && !state.importing, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Outlined.FileDownload, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (state.exporting) "Exporting…" else "Export history") }
                OutlinedButton(onClick = chooseImport, enabled = !state.exporting && !state.importing, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Outlined.FileUpload, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (state.importing) "Importing…" else "Import history") }
                state.exportMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                state.importMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        item {
            Panel {
                SectionLabel(Icons.Outlined.Schedule, "Take a break from insights")
                Text("Keep collecting history while hiding your overview and app details for a while.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!state.insightsVisible) Text("${state.daysUntilInsights} days remaining", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                Text(if (delay.roundToInt() == 0) "Show insights now" else "Hide insights for ${delay.roundToInt()} days", style = MaterialTheme.typography.titleMedium)
                Slider(value = delay, onValueChange = { delay = it }, valueRange = 0f..30f, steps = 29)
                OutlinedButton(onClick = { setDelay(delay.roundToInt()) }, modifier = Modifier.fillMaxWidth()) { Text(if (delay.roundToInt() == 0) "Show insights now" else "Start ${delay.roundToInt()}-day break") }
                if (!state.insightsVisible && delay.roundToInt() != 0) TextButton(onClick = { delay = 0f; setDelay(0) }) { Text("End break now") }
            }
        }
        item { Text("Android may delay background updates. Opening Runtime collects the latest completed sessions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
@Composable private fun SectionLabel(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}
@Composable internal fun EmptyCard(title: String, text: String, icon: ImageVector) = MessageCard(title, text, icon)
@Composable internal fun MessageCard(title: String, text: String, icon: ImageVector, action: String? = null, onClick: () -> Unit = {}) {
    Panel { SectionLabel(icon, title); Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant); action?.let { Button(onClick = onClick) { Text(it) } } }
}
@Composable private fun WaitingCard(days: Int, settings: () -> Unit) = MessageCard("A little breathing room", "${if (days == 1) "1 day remains" else "$days days remain"} until your insights return. Your history is still being collected.", Icons.Outlined.Schedule, "Manage insight break", settings)
internal fun share(value: Long, total: Long) = if (total <= 0) 0 else (value.toDouble() / total * 100).roundToInt()
internal fun duration(milliseconds: Long): String = minutes(milliseconds / 60_000.0)
internal fun minutes(value: Double): String {
    if (value <= 0) return "0m"
    if (value < 1) return "<1m"
    val rounded = value.toLong()
    return if (rounded < 60) "${rounded}m" else if (rounded % 60 == 0L) "${rounded / 60}h" else "${rounded / 60}h ${rounded % 60}m"
}
