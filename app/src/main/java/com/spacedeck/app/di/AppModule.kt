package com.spacedeck.app.di

import android.content.Context
import androidx.room.Room
import com.spacedeck.app.data.db.*
import com.spacedeck.app.data.SpaceRepository
import com.spacedeck.app.session.SessionManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDb(@ApplicationContext context: Context): SpaceDeckDb =
        Room.databaseBuilder(context, SpaceDeckDb::class.java, "spacedeck.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideSpaceDao(db: SpaceDeckDb): SpaceDao = db.spaceDao()
    @Provides fun provideTabDao(db: SpaceDeckDb): TabDao = db.tabDao()
    @Provides fun provideBookmarkDao(db: SpaceDeckDb): BookmarkDao = db.bookmarkDao()
    @Provides fun provideHistoryDao(db: SpaceDeckDb): HistoryDao = db.historyDao()
    @Provides fun provideUserscriptDao(db: SpaceDeckDb): UserscriptDao = db.userscriptDao()

    @Provides
    @Singleton
    fun provideSpaceRepository(
        spaceDao: SpaceDao, tabDao: TabDao, bookmarkDao: BookmarkDao,
        historyDao: HistoryDao, userscriptDao: UserscriptDao
    ): SpaceRepository = SpaceRepository(spaceDao, tabDao, bookmarkDao, historyDao, userscriptDao)

    @Provides
    @Singleton
    fun provideProfileApi(impl: com.spacedeck.app.session.WebkitProfileApi): com.spacedeck.app.session.ProfileApi = impl
}
