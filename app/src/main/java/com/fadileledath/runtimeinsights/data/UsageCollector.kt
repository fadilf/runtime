package com.fadileledath.runtimeinsights.data

import android.app.usage.UsageEvents
import java.util.Calendar

class UsageCollector(private val repository: UsageStatsRepository, private val dao: UsageSessionDao) {
    companion object {
        private const val MIN_DURATION = 5_000L
        private const val MAX_DURATION = 4 * 60 * 60 * 1_000L
        private const val MERGE_GAP = 60_000L
        private const val BACKFILL = 7L * 24 * 60 * 60 * 1_000
    }

    suspend fun collect() {
        if (!repository.isPermissionGranted()) return
        val now = System.currentTimeMillis()
        val begin = (dao.getLatestEndTime() ?: now - BACKFILL) - MERGE_GAP
        val sessions = parse(repository.queryEvents(begin, now) ?: return)
        if (sessions.isNotEmpty()) dao.insertAll(mergeWithExisting(sessions))
        // Sessions are retained indefinitely. Runtime is intended to
        // provide a durable personal history, and deletion must be explicit.
    }

    private suspend fun mergeWithExisting(sessions: List<UsageSession>): List<UsageSession> {
        val result = mutableListOf<UsageSession>()
        sessions.groupBy { it.packageName }.forEach { (pkg, values) ->
            val sorted = values.sortedBy { it.startTime }
            val earliest = sorted.first()
            val existing = dao.getLatestSession(pkg)
            if (existing != null && earliest.startTime - existing.endTime <= MERGE_GAP) {
                dao.deleteById(existing.id)
                makeSession(pkg, minOf(existing.startTime, earliest.startTime), maxOf(existing.endTime, earliest.endTime))?.let(result::add)
                result.addAll(sorted.drop(1))
            } else result.addAll(sorted)
        }
        return result
    }

    private fun parse(events: UsageEvents): List<UsageSession> {
        val starts = mutableMapOf<String, Long>()
        val raw = mutableListOf<Pair<String, Pair<Long, Long>>>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> starts[pkg] = event.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED -> starts.remove(pkg)?.let { raw += pkg to (it to event.timeStamp) }
            }
        }
        return raw.groupBy { it.first }.flatMap { (pkg, rows) ->
            val sorted = rows.map { it.second }.sortedBy { it.first }
            if (sorted.isEmpty()) emptyList() else buildList {
                var start = sorted.first().first; var end = sorted.first().second
                sorted.drop(1).forEach { (nextStart, nextEnd) ->
                    if (nextStart - end <= MERGE_GAP) end = maxOf(end, nextEnd)
                    else { makeSession(pkg, start, end)?.let(::add); start = nextStart; end = nextEnd }
                }
                makeSession(pkg, start, end)?.let(::add)
            }
        }
    }

    private fun makeSession(pkg: String, start: Long, end: Long): UsageSession? {
        val duration = end - start
        if (duration !in MIN_DURATION..MAX_DURATION) return null
        val calendar = Calendar.getInstance().apply { timeInMillis = start }
        return UsageSession(packageName = pkg, startTime = start, endTime = end, durationMs = duration, hourOfDay = calendar.get(Calendar.HOUR_OF_DAY), dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK))
    }
}
