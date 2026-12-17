package com.vivi.browser.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.vivi.browser.data.dao.BookmarkDao
import com.vivi.browser.data.dao.DownloadDao
import com.vivi.browser.data.dao.HistoryDao
import com.vivi.browser.data.dao.TabDao
import com.vivi.browser.data.entity.BookmarkEntity
import com.vivi.browser.data.entity.DownloadEntity
import com.vivi.browser.data.entity.HistoryEntity
import com.vivi.browser.data.entity.TabEntity

@Database(
    entities = [
        TabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        DownloadEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ViviDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadDao(): DownloadDao
}