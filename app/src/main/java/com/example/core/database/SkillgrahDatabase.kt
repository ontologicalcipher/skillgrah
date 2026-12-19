package com.example.core.database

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

/**
 * STRICT ARCHITECTURAL RULE:
 * Room is used ONLY for read-through offline caching and pending public outbox drafts.
 * It NEVER stores passwords, auth tokens, server-verified grants, admin decisions, or bookings.
 */

@Entity(tableName = "cached_categories")
data class CachedCategoryEntity(
    @PrimaryKey val slug: String,
    val name: String,
    val blurb: String,
    val sortOrder: Int,
    val syncedAtMs: Long
)

@Entity(tableName = "cached_skills")
data class CachedSkillEntity(
    @PrimaryKey val id: String,
    val categorySlug: String,
    val title: String,
    val level: String,
    val formatsPipe: String,
    val summary: String,
    val outcomesJson: String,
    val prerequisites: String,
    val durationHoursMin: Double?,
    val durationHoursMax: Double?,
    val syncedAtMs: Long
)

@Entity(tableName = "cached_public_mentors")
data class CachedPublicMentorEntity(
    @PrimaryKey val id: Int,
    val displayName: String,
    val bio: String,
    val city: String,
    val grantsJson: String, // Allowlisted approved (skill_id, level, formats) only
    val syncedAtMs: Long
)

@Entity(tableName = "saved_mentor_refs")
data class SavedMentorRefEntity(
    @PrimaryKey val mentorId: Int,
    val displayName: String,
    val city: String,
    val savedAtMs: Long
)

@Entity(tableName = "pending_outbox")
data class PendingOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "enquiry" | "contact" | "safety_report"
    val summary: String,
    val payloadJson: String,
    val createdAtMs: Long,
    val lastError: String? = null
)

@Dao
interface CatalogCacheDao {
    @Query("SELECT * FROM cached_categories ORDER BY sortOrder ASC")
    fun observeCategories(): Flow<List<CachedCategoryEntity>>

    @Query("SELECT * FROM cached_skills ORDER BY title ASC")
    fun observeSkills(): Flow<List<CachedSkillEntity>>

    @Query("SELECT * FROM cached_public_mentors ORDER BY displayName ASC")
    fun observePublicMentors(): Flow<List<CachedPublicMentorEntity>>

    @Query("SELECT * FROM saved_mentor_refs ORDER BY savedAtMs DESC")
    fun observeSavedMentors(): Flow<List<SavedMentorRefEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceCategories(items: List<CachedCategoryEntity>)

    @Query("DELETE FROM cached_categories")
    suspend fun clearCategories()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceSkills(items: List<CachedSkillEntity>)

    @Query("DELETE FROM cached_skills")
    suspend fun clearSkills()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replacePublicMentors(items: List<CachedPublicMentorEntity>)

    @Query("DELETE FROM cached_public_mentors")
    suspend fun clearPublicMentors()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMentorRef(ref: SavedMentorRefEntity)

    @Query("DELETE FROM saved_mentor_refs WHERE mentorId = :mentorId")
    suspend fun removeSavedMentorRef(mentorId: Int)
}

@Dao
interface PendingOutboxDao {
    @Query("SELECT * FROM pending_outbox ORDER BY createdAtMs ASC")
    fun observeOutbox(): Flow<List<PendingOutboxEntity>>

    @Query("SELECT * FROM pending_outbox ORDER BY createdAtMs ASC")
    suspend fun getAllPending(): List<PendingOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun enqueue(item: PendingOutboxEntity): Long

    @Query("DELETE FROM pending_outbox WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("UPDATE pending_outbox SET lastError = :error WHERE id = :id")
    suspend fun markError(id: Long, error: String)
}

@Database(
    entities = [
        CachedCategoryEntity::class,
        CachedSkillEntity::class,
        CachedPublicMentorEntity::class,
        SavedMentorRefEntity::class,
        PendingOutboxEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SkillgrahCacheDatabase : RoomDatabase() {
    abstract fun catalogCacheDao(): CatalogCacheDao
    abstract fun pendingOutboxDao(): PendingOutboxDao

    companion object {
        @Volatile
        private var INSTANCE: SkillgrahCacheDatabase? = null

        fun getInstance(context: Context): SkillgrahCacheDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SkillgrahCacheDatabase::class.java,
                    "skillgrah_cache_only.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                    .also { INSTANCE = it }
            }
    }
}
