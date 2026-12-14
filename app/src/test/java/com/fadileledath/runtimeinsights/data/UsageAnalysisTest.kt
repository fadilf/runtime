package com.fadileledath.runtimeinsights.data

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class UsageAnalysisTest {
    private fun session(minutes: Double, start: Long = 1_700_000_000_000L): UsageSession {
        val duration = (minutes * 60_000).toLong()
        return UsageSession(packageName = "test.app", startTime = start, endTime = start + duration,
            durationMs = duration, hourOfDay = 12, dayOfWeek = 2)
    }

    @Test fun `optimized curves agree with direct calculations`() {
        val random = Random(37)
        val sessions = List(2000) { session(random.nextDouble(0.1, 240.0)) }
        val analysis = UsageAnalysisCalculator.calculate(sessions)!!
        val minutes = sessions.map { it.durationMs / 60_000.0 }
        for (minute in analysis.survival.indices) {
            val survivors = minutes.filter { it >= minute }
            assertEquals(survivors.size.toFloat() / minutes.size, analysis.survival[minute], 0.00001f)
            assertEquals(if (survivors.isEmpty()) 0f else (survivors.average() - minute).toFloat(), analysis.residualLife[minute], 0.0001f)
            val ended = survivors.count { it < minute + 5 }
            assertEquals(if (survivors.isEmpty()) 0f else ended.toFloat() / survivors.size, analysis.hazard[minute], 0.00001f)
        }
        assertEquals(minutes.size, analysis.histogram.sum())
        assertEquals((0..240).last { t -> minutes.count { it >= t } >= 15 }, analysis.reliableThroughMinute)
    }

    @Test fun `ending probability covers five minutes rather than a per-minute rate`() {
        val analysis = UsageAnalysisCalculator.calculate(listOf(session(2.0), session(4.0), session(10.0)))!!
        assertEquals(2f / 3, analysis.hazard[0], 0.00001f)
        assertEquals(1f, analysis.hazard[10], 0.00001f)
    }

    @Test fun `small histories use the middle pair for median and cover 95 percent of visits`() {
        val analysis = UsageAnalysisCalculator.calculate(listOf(session(2.0), session(4.0), session(10.0), session(20.0)))!!
        assertEquals(7.0, analysis.medianMinutes, 0.001)
        assertEquals(20.0, analysis.p95Minutes, 0.001)
        assertEquals(-1, analysis.reliableThroughMinute)
    }

    @Test fun `empty and invalid history produces no analysis`() {
        assertNull(UsageAnalysisCalculator.calculate(emptyList()))
        assertNull(UsageAnalysisCalculator.calculate(listOf(session(0.0), session(-5.0))))
    }

    @Test fun `long imported sessions keep chart allocations bounded`() {
        val analysis = UsageAnalysisCalculator.calculate(listOf(session(100_000.0)))!!
        assertEquals(1441, analysis.survival.size)
        assertEquals(1, analysis.histogram.sum())
        assertEquals(100_000.0, analysis.longestMinutes, 0.01)
    }

    @Test fun `weekly history includes empty weeks across daylight savings`() {
        val zone = ZoneId.systemDefault()
        val first = LocalDate.of(2026, 3, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val last = LocalDate.of(2026, 3, 16).atStartOfDay(zone).toInstant().toEpochMilli()
        val analysis = UsageAnalysisCalculator.calculate(listOf(session(10.0, first), session(20.0, last)))!!
        assertEquals(3, analysis.weeklyUsage.size)
        assertEquals(0L, analysis.weeklyUsage[1].durationMs)
        assertEquals(30 * 60_000L, analysis.weeklyUsage.sumOf { it.durationMs })
    }
}
