package com.fadileledath.runtimeinsights.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "usage_sessions", indices = [Index(value = ["package_name", "start_time"], unique = true)])
data class UsageSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "start_time") val startTime: Long,
    @ColumnInfo(name = "end_time") val endTime: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "hour_of_day") val hourOfDay: Int,
    @ColumnInfo(name = "day_of_week") val dayOfWeek: Int,
)

data class PackageTotal(val packageName: String, val durationMs: Long, val sessionCount: Int = 0)
data class HourTotal(val hour: Int, val durationMs: Long)

@Dao
interface UsageSessionDao {
    @Query("SELECT package_name AS packageName, SUM(MIN(end_time, :end) - MAX(start_time, :start)) AS durationMs, COUNT(*) AS sessionCount FROM usage_sessions WHERE end_time > :start AND start_time < :end AND end_time > start_time GROUP BY package_name ORDER BY durationMs DESC")
    suspend fun packagesInRange(start: Long, end: Long): List<PackageTotal>
    @Query("SELECT COALESCE(SUM(MIN(end_time, :end) - MAX(start_time, :start)), 0) FROM usage_sessions WHERE end_time > :start AND start_time < :end AND end_time > start_time")
    suspend fun totalInRange(start: Long, end: Long): Long
    @Query("SELECT package_name AS packageName, SUM(duration_ms) AS durationMs, COUNT(*) AS sessionCount FROM usage_sessions GROUP BY package_name ORDER BY durationMs DESC")
    suspend fun allPackageTotals(): List<PackageTotal>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(sessions: List<UsageSession>)
    @Query("SELECT MAX(end_time) FROM usage_sessions") suspend fun getLatestEndTime(): Long?
    @Query("SELECT * FROM usage_sessions WHERE package_name = :packageName ORDER BY start_time DESC LIMIT 1") suspend fun getLatestSession(packageName: String): UsageSession?
    @Query("DELETE FROM usage_sessions WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT COALESCE(SUM(duration_ms), 0) FROM usage_sessions WHERE start_time >= :start") suspend fun totalSince(start: Long): Long
    @Query("SELECT package_name AS packageName, SUM(duration_ms) AS durationMs, COUNT(*) AS sessionCount FROM usage_sessions WHERE start_time >= :start GROUP BY package_name ORDER BY durationMs DESC LIMIT :limit") suspend fun topPackagesSince(start: Long, limit: Int): List<PackageTotal>
    @Query("SELECT hour_of_day AS hour, SUM(duration_ms) AS durationMs FROM usage_sessions WHERE start_time >= :start GROUP BY hour_of_day ORDER BY durationMs DESC LIMIT 1") suspend fun busiestHourSince(start: Long): HourTotal?
    @Query("SELECT * FROM usage_sessions ORDER BY start_time ASC") suspend fun getAllSessions(): List<UsageSession>
    @Query("SELECT DISTINCT package_name FROM usage_sessions ORDER BY package_name") suspend fun getPackageNames(): List<String>
    @Query("SELECT * FROM usage_sessions WHERE package_name = :packageName ORDER BY start_time ASC") suspend fun getSessionsForPackage(packageName: String): List<UsageSession>
}

@Database(entities = [UsageSession::class], version = 1)
abstract class UsageDatabase : RoomDatabase() {
    abstract fun usageSessionDao(): UsageSessionDao
    companion object {
        @Volatile private var instance: UsageDatabase? = null
        fun get(context: Context): UsageDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, UsageDatabase::class.java, "usage_sessions.db").build().also { instance = it }
        }
    }
}
