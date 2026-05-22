package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// ------------------------------------------------------------------------
// ENTITY 1: DuckScan (Original design for Gemini scanner logs)
// ------------------------------------------------------------------------
@Entity(tableName = "duck_scans")
data class DuckScan(
    @PrimaryKey val id: String,
    val speciesName: String,
    val scientificName: String,
    val confidenceScore: Int,
    val description: String,
    val habitat: String,
    val diet: String,
    val funFact: String,
    val imagePath: String,
    val timestamp: Long = System.currentTimeMillis()
)

// ------------------------------------------------------------------------
// ENTITY 2: DuckSighting (Bespoke custom user-made sighting logbook)
// ------------------------------------------------------------------------
@Entity(tableName = "duck_sightings")
data class DuckSighting(
    @PrimaryKey val id: String,
    val speciesName: String,
    val dateString: String,      // e.g. "2026-05-22"
    val timeString: String,      // e.g. "18:22"
    val gpsLocation: String,     // e.g. "Lat: 44.9778, Lon: -93.2650"
    val notes: String,
    val imagePath: String?,      // Optional local URI or image path
    val timestamp: Long = System.currentTimeMillis()
)

// ------------------------------------------------------------------------
// ENTITY 3: ForumPost (Community Forum Posts)
// ------------------------------------------------------------------------
@Entity(tableName = "forum_posts")
data class ForumPost(
    @PrimaryKey val id: String,
    val authorName: String,
    val speciesName: String,     // Species name or "Unknown Waterfowl" if help is requested
    val description: String,
    val imageUri: String?,       // Photo path (either local photo or online test presets)
    val gpsLocation: String?,    // Optional locality context
    val timestamp: Long = System.currentTimeMillis(),
    val isHelpRequested: Boolean = false, // If user is requesting classification help from peers
    val reportCount: Int = 0     // Simple moderation flag for user/peer reporting
)

// ------------------------------------------------------------------------
// ENTITY 4: ForumComment (Peer feedback & classification comments)
// ------------------------------------------------------------------------
@Entity(tableName = "forum_comments")
data class ForumComment(
    @PrimaryKey val id: String,
    val postId: String,
    val authorName: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

// ------------------------------------------------------------------------
// UNIFIED DAO: DuckScanDao (Access queries for scans, sightings, and forum)
// ------------------------------------------------------------------------
@Dao
interface DuckScanDao {
    // --- Scans Queries ---
    @Query("SELECT * FROM duck_scans ORDER BY timestamp DESC")
    fun getAllScans(): Flow<List<DuckScan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(scan: DuckScan)

    @Query("DELETE FROM duck_scans WHERE id = :scanId")
    suspend fun deleteScan(scanId: String)

    @Query("DELETE FROM duck_scans")
    suspend fun clearAllScans()

    // --- Sightings Queries ---
    @Query("SELECT * FROM duck_sightings ORDER BY timestamp DESC")
    fun getAllSightings(): Flow<List<DuckSighting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSighting(sighting: DuckSighting)

    @Query("DELETE FROM duck_sightings WHERE id = :sightingId")
    suspend fun deleteSighting(sightingId: String)

    @Query("DELETE FROM duck_sightings")
    suspend fun clearAllSightings()

    // --- Forum Posts Queries ---
    @Query("SELECT * FROM forum_posts ORDER BY timestamp DESC")
    fun getAllForumPosts(): Flow<List<ForumPost>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertForumPost(post: ForumPost)

    @Query("DELETE FROM forum_posts WHERE id = :postId")
    suspend fun deleteForumPost(postId: String)

    @Query("UPDATE forum_posts SET reportCount = reportCount + 1 WHERE id = :postId")
    suspend fun reportForumPost(postId: String)

    // --- Forum Comments Queries ---
    @Query("SELECT * FROM forum_comments WHERE postId = :postId ORDER BY timestamp ASC")
    fun getCommentsForPost(postId: String): Flow<List<ForumComment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertForumComment(comment: ForumComment)

    @Query("DELETE FROM forum_comments WHERE id = :commentId")
    suspend fun deleteForumComment(commentId: String)
}

// ------------------------------------------------------------------------
// DATABASE CONFIGURATION
// ------------------------------------------------------------------------
@Database(
    entities = [
        DuckScan::class,
        DuckSighting::class,
        ForumPost::class,
        ForumComment::class
    ],
    version = 2, // Upgraded database version
    exportSchema = false
)
abstract class DuckDatabase : RoomDatabase() {
    abstract val dao: DuckScanDao
}
