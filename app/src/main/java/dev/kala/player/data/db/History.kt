package dev.kala.player.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey val uri: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
    val watched: Boolean,
    val favourite: Boolean,
    val queued: Boolean
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history")
    fun allFlow(): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history WHERE uri = :uri")
    suspend fun get(uri: String): HistoryEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HistoryEntry)

    @Query("UPDATE history SET positionMs = :positionMs, durationMs = :durationMs, lastPlayedAt = :ts, watched = :watched, title = :title WHERE uri = :uri")
    suspend fun updateProgress(uri: String, positionMs: Long, durationMs: Long, ts: Long, watched: Boolean, title: String): Int

    @Query("UPDATE history SET favourite = :fav WHERE uri = :uri")
    suspend fun setFavourite(uri: String, fav: Boolean): Int

    @Query("UPDATE history SET queued = :queued WHERE uri = :uri")
    suspend fun setQueued(uri: String, queued: Boolean): Int

    @Query("DELETE FROM history WHERE uri = :uri")
    suspend fun delete(uri: String)
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = false)
abstract class HistoryDb : RoomDatabase() {
    abstract fun dao(): HistoryDao

    companion object {
        @Volatile private var instance: HistoryDb? = null
        fun get(context: Context): HistoryDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HistoryDb::class.java, "kala_history.db")
                .build().also { instance = it }
        }
    }
}
