package com.example.browser.db

import androidx.lifecycle.LiveData
import androidx.room.*
import com.example.browser.model.DownloadRecord

@Dao
interface DownloadRecordDao {
    @Query("SELECT * FROM download_records ORDER BY createdAt DESC")
    fun getAllDownloads(): LiveData<List<DownloadRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DownloadRecord)

    @Query("UPDATE download_records SET status = :status, progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: String, status: Int, progress: Int)

    @Query("UPDATE download_records SET status = :status, localUri = :localUri, completedAt = :completedAt, fileSize = :fileSize WHERE id = :id")
    suspend fun updateCompleted(id: String, status: Int, localUri: String, completedAt: Long, fileSize: Long)

    @Query("DELETE FROM download_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_records")
    suspend fun deleteAll()
}
