package com.example.data

import kotlinx.coroutines.flow.Flow

class DuckRepository(private val dao: DuckScanDao) {
    // --- Scans (original) ---
    val allScans: Flow<List<DuckScan>> = dao.getAllScans()

    suspend fun saveScan(scan: DuckScan) {
        dao.insertScan(scan)
    }

    suspend fun deleteScan(scanId: String) {
        dao.deleteScan(scanId)
    }

    suspend fun clearJournal() {
        dao.clearAllScans()
    }

    // --- Sightings ---
    val allSightings: Flow<List<DuckSighting>> = dao.getAllSightings()

    suspend fun saveSighting(sighting: DuckSighting) {
        dao.insertSighting(sighting)
    }

    suspend fun deleteSighting(sightingId: String) {
        dao.deleteSighting(sightingId)
    }

    suspend fun clearSightings() {
        dao.clearAllSightings()
    }

    // --- Forum Posts ---
    val allForumPosts: Flow<List<ForumPost>> = dao.getAllForumPosts()

    suspend fun saveForumPost(post: ForumPost) {
        dao.insertForumPost(post)
    }

    suspend fun deleteForumPost(postId: String) {
        dao.deleteForumPost(postId)
    }

    suspend fun reportForumPost(postId: String) {
        dao.reportForumPost(postId)
    }

    // --- Forum Comments ---
    fun getCommentsForPost(postId: String): Flow<List<ForumComment>> {
        return dao.getCommentsForPost(postId)
    }

    suspend fun saveForumComment(comment: ForumComment) {
        dao.insertForumComment(comment)
    }

    suspend fun deleteForumComment(commentId: String) {
        dao.deleteForumComment(commentId)
    }
}
