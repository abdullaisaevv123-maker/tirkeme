package com.example.data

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

@Entity(tableName = "completed_days")
data class CompletedDayEntity(
    @PrimaryKey val dayKey: String, // e.g. "w1_d0"
    val weekNumber: Int,
    val dayIndex: Int,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val lengthCm: Float,
    val girthCm: Float,
    val note: String = ""
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val chapterId: String,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val chapterId: String,
    val lastBlockIndex: Int,
    val totalBlocks: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_pdfs")
data class UserPdfEntity(
    @PrimaryKey val id: String,
    val title: String,
    val fileName: String,
    val thumbFileName: String = "",
    val pageCount: Int,
    val currentPage: Int = 0,
    val bookmarkedPagesCsv: String = "",
    val addedAtMillis: Long = System.currentTimeMillis(),
    val lastReadAtMillis: Long = System.currentTimeMillis()
) {
    val bookmarkedPages: Set<Int>
        get() = bookmarkedPagesCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

@Dao
interface WellnessDao {
    // Completed workout schedule days
    @Query("SELECT * FROM completed_days")
    fun observeCompletedDays(): Flow<List<CompletedDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markDayCompleted(entity: CompletedDayEntity)

    @Query("DELETE FROM completed_days WHERE dayKey = :dayKey")
    suspend fun removeDayCompleted(dayKey: String)

    @Query("DELETE FROM completed_days")
    suspend fun clearCompletedDays()

    // Weekly measurements
    @Query("SELECT * FROM measurements ORDER BY recordedAtMillis DESC")
    fun observeMeasurements(): Flow<List<MeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(entity: MeasurementEntity)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun deleteMeasurement(id: Long)

    @Query("DELETE FROM measurements")
    suspend fun clearMeasurements()

    // Bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY savedAtMillis DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBookmark(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE chapterId = :chapterId")
    suspend fun removeBookmark(chapterId: String)

    @Query("DELETE FROM bookmarks")
    suspend fun clearBookmarks()

    // Reading progress
    @Query("SELECT * FROM reading_progress")
    fun observeReadingProgress(): Flow<List<ReadingProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReadingProgress(entity: ReadingProgressEntity)

    @Query("DELETE FROM reading_progress")
    suspend fun clearReadingProgress()

    // Private on-device PDF books
    @Query("SELECT * FROM user_pdfs ORDER BY lastReadAtMillis DESC")
    fun observeUserPdfs(): Flow<List<UserPdfEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserPdf(entity: UserPdfEntity)

    @Query("UPDATE user_pdfs SET currentPage = :page, lastReadAtMillis = :ts WHERE id = :id")
    suspend fun updatePdfPage(id: String, page: Int, ts: Long = System.currentTimeMillis())

    @Query("UPDATE user_pdfs SET bookmarkedPagesCsv = :csv WHERE id = :id")
    suspend fun updatePdfBookmarks(id: String, csv: String)

    @Query("DELETE FROM user_pdfs WHERE id = :id")
    suspend fun deleteUserPdf(id: String)
}

@Database(
    entities = [
        CompletedDayEntity::class,
        MeasurementEntity::class,
        BookmarkEntity::class,
        ReadingProgressEntity::class,
        UserPdfEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wellnessDao(): WellnessDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_pdfs (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        thumbFileName TEXT NOT NULL DEFAULT '',
                        pageCount INTEGER NOT NULL,
                        currentPage INTEGER NOT NULL DEFAULT 0,
                        bookmarkedPagesCsv TEXT NOT NULL DEFAULT '',
                        addedAtMillis INTEGER NOT NULL,
                        lastReadAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mashyguu_local.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
