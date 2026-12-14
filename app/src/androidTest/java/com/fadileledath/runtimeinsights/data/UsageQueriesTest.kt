package com.fadileledath.runtimeinsights.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class UsageQueriesTest {
    @Test fun `range totals clip crossing sessions and exclude boundary sessions`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), UsageDatabase::class.java).build()
        try {
            val dao = database.usageSessionDao()
            fun session(start: Long, end: Long) = UsageSession(packageName = "test.app", startTime = start,
                endTime = end, durationMs = end - start, hourOfDay = 0, dayOfWeek = 1)
            dao.insertAll(listOf(session(50, 150), session(175, 225), session(0, 100), session(200, 300)))
            assertEquals(75L, dao.totalInRange(100, 200))
            val app = dao.packagesInRange(100, 200).single()
            assertEquals(75L, app.durationMs)
            assertEquals(2, app.sessionCount)
            assertEquals(4, dao.allPackageTotals().single().sessionCount)
            assertEquals(0L, dao.totalInRange(400, 500))
            assertTrue(dao.packagesInRange(400, 500).isEmpty())
        } finally { database.close() }
    }
}
