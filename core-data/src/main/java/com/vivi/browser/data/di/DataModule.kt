package com.vivi.browser.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vivi.browser.data.ViviDatabase
import com.vivi.browser.data.dao.BookmarkDao
import com.vivi.browser.data.dao.DownloadDao
import com.vivi.browser.data.dao.HistoryDao
import com.vivi.browser.data.dao.TabDao
import com.vivi.browser.data.prefs.UserPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE downloads ADD COLUMN downloadedBytes INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL(
                "ALTER TABLE downloads ADD COLUMN systemDownloadId INTEGER NOT NULL DEFAULT 0",
            )
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ViviDatabase =
        Room.databaseBuilder(context, ViviDatabase::class.java, "vivi.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides fun provideTabDao(db: ViviDatabase): TabDao = db.tabDao()
    @Provides fun provideHistoryDao(db: ViviDatabase): HistoryDao = db.historyDao()
    @Provides fun provideBookmarkDao(db: ViviDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun provideDownloadDao(db: ViviDatabase): DownloadDao = db.downloadDao()

    @Provides
    @Singleton
    fun provideUserPreferences(@ApplicationContext context: Context): UserPreferences =
        UserPreferences(context)
}