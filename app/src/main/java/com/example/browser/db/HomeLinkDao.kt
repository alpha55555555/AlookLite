package com.example.browser.db

import androidx.room.*
import com.example.browser.model.HomeLink

@Dao
interface HomeLinkDao {
    @Query("SELECT * FROM home_links ORDER BY createdAt DESC")
    suspend fun getAllHomeLinks(): List<HomeLink>

    @Query("SELECT * FROM home_links WHERE url = :url LIMIT 1")
    suspend fun getHomeLinkByUrl(url: String): HomeLink?

    @Query("SELECT EXISTS(SELECT 1 FROM home_links WHERE url = :url LIMIT 1)")
    suspend fun isHomeLinked(url: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(homeLink: HomeLink)

    @Delete
    suspend fun delete(homeLink: HomeLink)

    @Query("DELETE FROM home_links WHERE id = :id")
    suspend fun deleteById(id: String)
}
