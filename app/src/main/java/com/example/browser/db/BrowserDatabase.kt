package com.example.browser.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.browser.model.Bookmark
import com.example.browser.model.DownloadRecord
import com.example.browser.model.History
import com.example.browser.model.HomeLink

@Database(entities = [Bookmark::class, DownloadRecord::class, History::class, HomeLink::class], version = 3, exportSchema = false)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadRecordDao(): DownloadRecordDao
    abstract fun historyDao(): HistoryDao
    abstract fun homeLinkDao(): HomeLinkDao

    companion object {
        @Volatile
        private var INSTANCE: BrowserDatabase? = null

        fun getDatabase(context: Context): BrowserDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    BrowserDatabase::class.java,
                    "browser_database"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
