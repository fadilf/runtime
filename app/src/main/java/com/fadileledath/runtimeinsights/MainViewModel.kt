package com.fadileledath.runtimeinsights

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.JsonReader
import android.util.JsonWriter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fadileledath.runtimeinsights.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

enum class UsagePeriod(val label: String) { TODAY("Today"), WEEK("7 days") }
data class DayUsage(val date: LocalDate, val durationMs: Long)
data class AppUsage(val name: String, val packageName: String, val durationMs: Long, val sessionCount: Int = 0)
data class AppChoice(val name: String, val packageName: String, val durationMs: Long = 0, val sessionCount: Int = 0)
data class DashboardState(
    val hasPermission: Boolean = false,
    val loading: Boolean = true,
    val todayMs: Long = 0,
    val weekMs: Long = 0,
    val todayApps: List<AppUsage> = emptyList(),
    val weekApps: List<AppUsage> = emptyList(),
    val days: List<DayUsage> = emptyList(),
    val lastUpdated: Long? = null,
    val error: String? = null,
    val exporting: Boolean = false,
    val exportMessage: String? = null,
    val importing: Boolean = false,
    val importMessage: String? = null,
    val insightsVisible: Boolean = true,
    val daysUntilInsights: Int = 0,
    val displayDelayDays: Int = 0,
)
data class DetailState(
    val apps: List<AppChoice> = emptyList(),
    val selected: AppChoice? = null,
    val analysis: UsageAnalysis? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

class MainViewModel(context: Context) : ViewModel() {
    private val context = context.applicationContext
    private val repo = UsageStatsRepository(context)
    private val dao = UsageDatabase.get(context).usageSessionDao()
    private val collector = UsageCollector(repo, dao)
    private val preferences = context.getSharedPreferences("insight_display", Context.MODE_PRIVATE)
    private val names = ConcurrentHashMap<String, String>()
    val icons = AppIconCache(context)
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()
    private val _detailState = MutableStateFlow(DetailState())
    val detailState: StateFlow<DetailState> = _detailState.asStateFlow()
    private var refreshJob: Job? = null
    private var detailJob: Job? = null

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val granted = withContext(Dispatchers.IO) { repo.isPermissionGranted() }
            updateDisplayDelay()
            _state.update { it.copy(hasPermission = granted, loading = true, error = null) }
            try {
                // Present stored history immediately; collection can take longer on first launch.
                if (_state.value.lastUpdated == null) loadHistory()
                if (granted) withContext(Dispatchers.IO) { collector.collect() }
                loadHistory()
                _detailState.value.selected?.let(::selectApp)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(error = "Couldn't update usage history. Try refreshing again.") }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    private suspend fun loadHistory() {
        val snapshot = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val weekStart = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
            val todayApps = dao.packagesInRange(dayStart, now).map(::toAppUsage)
            val weekApps = dao.packagesInRange(weekStart, now).map(::toAppUsage)
            val days = (6L downTo 0L).map { offset ->
                val date = today.minusDays(offset)
                DayUsage(date, dao.totalInRange(date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    minOf(now, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())))
            }
            val apps = dao.allPackageTotals().map { AppChoice(appName(it.packageName), it.packageName, it.durationMs, it.sessionCount) }
            HistorySnapshot(todayApps, weekApps, days, apps, now)
        }
        _state.update { it.copy(
            todayMs = snapshot.today.sumOf { app -> app.durationMs },
            weekMs = snapshot.week.sumOf { app -> app.durationMs },
            todayApps = snapshot.today, weekApps = snapshot.week, days = snapshot.days,
            lastUpdated = snapshot.updated,
        ) }
        _detailState.update { it.copy(apps = snapshot.apps) }
    }

    fun setInsightDisplayDelay(days: Int) {
        val delay = days.coerceIn(0, MAX_INSIGHT_DELAY_DAYS)
        preferences.edit().putLong(KEY_HIDE_UNTIL, if (delay == 0) 0L else System.currentTimeMillis() + delay * DAY_MS)
            .putInt(KEY_DELAY_DAYS, delay).apply()
        updateDisplayDelay()
    }

    private fun updateDisplayDelay() {
        val remaining = ((preferences.getLong(KEY_HIDE_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L) + DAY_MS - 1) / DAY_MS
        _state.update { it.copy(insightsVisible = remaining == 0L, daysUntilInsights = remaining.toInt(),
            displayDelayDays = preferences.getInt(KEY_DELAY_DAYS, 0)) }
    }

    fun selectApp(app: AppChoice) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            _detailState.update { it.copy(selected = app, analysis = null, loading = true, error = null) }
            try {
                val analysis = withContext(Dispatchers.Default) {
                    UsageAnalysisCalculator.calculate(dao.getSessionsForPackage(app.packageName))
                }
                _detailState.update { it.copy(analysis = analysis, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _detailState.update { it.copy(loading = false, error = "Couldn't analyze this app. Please try again.") }
            }
        }
    }

    fun clearSelectedApp() {
        detailJob?.cancel()
        _detailState.update { it.copy(selected = null, analysis = null, loading = false, error = null) }
    }

    fun exportTo(uri: Uri) = viewModelScope.launch {
        _state.value = _state.value.copy(exporting = true, exportMessage = null)
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val sessions = dao.getAllSessions()
                context.contentResolver.openOutputStream(uri)?.buffered()?.let { stream ->
                    JsonWriter(OutputStreamWriter(stream, Charsets.UTF_8)).use { writer ->
                        writer.beginObject()
                        writer.name("schema_version").value(1)
                        writer.name("exported_at").value(Instant.now().toString())
                        writer.name("timezone").value(TimeZone.getDefault().id)
                        writer.name("sessions").beginArray()
                        sessions.forEach { session ->
                            writer.beginObject()
                            writer.name("id").value(session.id)
                            writer.name("package_name").value(session.packageName)
                            writer.name("app_name").value(appName(session.packageName))
                            writer.name("start_time_epoch_ms").value(session.startTime)
                            writer.name("end_time_epoch_ms").value(session.endTime)
                            writer.name("duration_ms").value(session.durationMs)
                            writer.name("hour_of_day").value(session.hourOfDay.toLong())
                            writer.name("day_of_week").value(session.dayOfWeek.toLong())
                            writer.endObject()
                        }
                        writer.endArray()
                        writer.endObject()
                    }
                } ?: error("Android could not open the selected file")
                sessions.size
            }
        }
        _state.value = _state.value.copy(
            exporting = false,
            exportMessage = result.fold(
                onSuccess = { "Exported $it usage sessions." },
                onFailure = { "Export failed: ${it.message ?: "unknown error"}" },
            ),
        )
    }

    fun importFrom(uri: Uri) = viewModelScope.launch {
        _state.value = _state.value.copy(importing = true, importMessage = null)
        val result = runCatching {
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    val sessions = readImportedSessions(JsonReader(reader))
                    dao.insertAll(sessions)
                    sessions.size
                } ?: error("Android could not open the selected file")
            }
        }
        _state.value = _state.value.copy(
            importing = false,
            importMessage = result.fold(
                onSuccess = { "Imported $it usage sessions." },
                onFailure = { "Import failed: ${it.message ?: "invalid file"}" },
            ),
        )
        if (result.isSuccess) {
            refreshJob?.join()
            refresh()
        }
    }

    private fun readImportedSessions(reader: JsonReader): List<com.fadileledath.runtimeinsights.data.UsageSession> {
        val sessions = mutableListOf<com.fadileledath.runtimeinsights.data.UsageSession>()
        reader.use {
            it.beginObject()
            while (it.hasNext()) {
                when (it.nextName()) {
                    "sessions" -> {
                        it.beginArray()
                        while (it.hasNext()) sessions += readImportedSession(it)
                        it.endArray()
                    }
                    else -> it.skipValue()
                }
            }
            it.endObject()
        }
        return sessions
    }

    private fun readImportedSession(reader: JsonReader): com.fadileledath.runtimeinsights.data.UsageSession {
        var packageName: String? = null
        var startTime = 0L
        var endTime = 0L
        var durationMs = 0L
        var hourOfDay = 0
        var dayOfWeek = 0
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "package_name" -> packageName = reader.nextString()
                "start_time_epoch_ms" -> startTime = reader.nextLong()
                "end_time_epoch_ms" -> endTime = reader.nextLong()
                "duration_ms" -> durationMs = reader.nextLong()
                "hour_of_day" -> hourOfDay = reader.nextInt()
                "day_of_week" -> dayOfWeek = reader.nextInt()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        require(startTime > 0 && endTime > startTime && durationMs == endTime - startTime) { "Session has invalid timestamps or duration" }
        require(hourOfDay in 0..23 && dayOfWeek in 1..7) { "Session has invalid time metadata" }
        return com.fadileledath.runtimeinsights.data.UsageSession(
            packageName = packageName?.takeIf { it.isNotBlank() } ?: error("Session has no package name"),
            startTime = startTime,
            endTime = endTime,
            durationMs = durationMs,
            hourOfDay = hourOfDay,
            dayOfWeek = dayOfWeek,
        )
    }

    private fun toAppUsage(total: PackageTotal) = AppUsage(appName(total.packageName), total.packageName, total.durationMs, total.sessionCount)
    private fun appName(packageName: String): String = names.getOrPut(packageName) {
        try {
            context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) { packageName.substringAfterLast('.') }
    }

    private data class HistorySnapshot(val today: List<AppUsage>, val week: List<AppUsage>, val days: List<DayUsage>, val apps: List<AppChoice>, val updated: Long)
    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(context.applicationContext) as T
    }
    private companion object {
        const val KEY_HIDE_UNTIL = "hide_until"
        const val KEY_DELAY_DAYS = "delay_days"
        const val MAX_INSIGHT_DELAY_DAYS = 30
        const val DAY_MS = 24L * 60 * 60 * 1_000
    }
}
