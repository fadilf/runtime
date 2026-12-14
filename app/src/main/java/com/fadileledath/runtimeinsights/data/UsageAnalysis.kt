package com.fadileledath.runtimeinsights.data

import kotlin.math.ceil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class WeeklyUsage(val weekStart: Long, val durationMs: Long)

data class UsageAnalysis(
    val sessionCount: Int,
    val totalMinutes: Double,
    val meanMinutes: Double,
    val medianMinutes: Double,
    val p95Minutes: Double,
    val longestMinutes: Double,
    val lengthBiasedMeanMinutes: Double,
    val histogram: List<Int>,
    val histogramMaxMinutes: Int,
    val survival: List<Float>,
    val residualLife: List<Float>,
    val hazard: List<Float>,
    val reliableThroughMinute: Int,
    val weeklyUsage: List<WeeklyUsage>,
)

object UsageAnalysisCalculator {
    fun calculate(sessions: List<UsageSession>): UsageAnalysis? {
        val validSessions = sessions.filter { it.durationMs > 0 && it.endTime > it.startTime }
        if (validSessions.isEmpty()) return null
        val minutes = validSessions.map { it.durationMs / 60_000.0 }.sorted()
        val maximum = ceil(minutes.last()).toInt().coerceIn(1, 24 * 60)
        val histogramBins = ((maximum + 9) / 10).coerceAtLeast(1)
        val histogram = MutableList(histogramBins) { 0 }
        minutes.forEach { histogram[(it.toInt() / 10).coerceAtMost(histogramBins - 1)]++ }
        // Walk the sorted durations once instead of scanning every session at every minute.
        val suffixSum = DoubleArray(minutes.size + 1)
        for (index in minutes.indices.reversed()) suffixSum[index] = suffixSum[index + 1] + minutes[index]
        val counts = IntArray(maximum + 6)
        val residual = ArrayList<Float>(maximum + 1)
        var first = 0
        for (minute in counts.indices) {
            while (first < minutes.size && minutes[first] < minute) first++
            val count = minutes.size - first
            counts[minute] = count
            if (minute <= maximum) residual.add(if (count == 0) 0f else (suffixSum[first] / count - minute).toFloat())
        }
        val survival = (0..maximum).map { counts[it].toFloat() / minutes.size }
        val hazard = (0..maximum).map { t ->
            if (counts[t] == 0) 0f else (counts[t] - counts[t + 5]).toFloat() / counts[t]
        }
        val weeklyTotals = minutesByWeek(validSessions)
        val reliability = (0..maximum).lastOrNull { counts[it] >= 15 } ?: -1
        val sum = minutes.sum()
        return UsageAnalysis(
            sessionCount = minutes.size,
            totalMinutes = sum,
            meanMinutes = sum / minutes.size,
            medianMinutes = if (minutes.size % 2 == 0) (minutes[minutes.size / 2 - 1] + minutes[minutes.size / 2]) / 2 else minutes[minutes.size / 2],
            p95Minutes = minutes[(ceil(0.95 * minutes.size).toInt() - 1).coerceAtLeast(0)],
            longestMinutes = minutes.last(),
            lengthBiasedMeanMinutes = minutes.sumOf { it * it } / sum,
            histogram = histogram,
            histogramMaxMinutes = histogramBins * 10,
            survival = survival,
            residualLife = residual,
            hazard = hazard,
            reliableThroughMinute = reliability,
            weeklyUsage = weeklyTotals,
        )
    }

    private fun minutesByWeek(sessions: List<UsageSession>): List<WeeklyUsage> {
        val zone = ZoneId.systemDefault()
        val totals = sessions.groupBy { weekStart(it.startTime, zone) }
            .mapValues { (_, weekSessions) -> weekSessions.sumOf { it.durationMs } }
        val first = totals.keys.minOrNull() ?: return emptyList()
        val last = totals.keys.maxOrNull() ?: first
        return generateSequence(first) { current ->
            current.plusWeeks(1).takeIf { it <= last }
        }.map { week ->
            WeeklyUsage(week.atStartOfDay(zone).toInstant().toEpochMilli(), totals[week] ?: 0L)
        }.toList()
    }

    private fun weekStart(timestamp: Long, zone: ZoneId): LocalDate {
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        return date.minusDays((date.dayOfWeek.value - 1).toLong())
    }

}
