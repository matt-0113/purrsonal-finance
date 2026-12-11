package dev.matt.purrsonalfinance.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.matt.purrsonalfinance.data.AppDatabase
import dev.matt.purrsonalfinance.data.BackupDao
import dev.matt.purrsonalfinance.data.CategoryDao
import dev.matt.purrsonalfinance.data.CategoryRepository
import dev.matt.purrsonalfinance.data.MIGRATION_1_2
import dev.matt.purrsonalfinance.data.MIGRATION_2_3
import dev.matt.purrsonalfinance.data.MIGRATION_3_4
import dev.matt.purrsonalfinance.data.PrefsSettingsRepository
import dev.matt.purrsonalfinance.data.RecurringDao
import dev.matt.purrsonalfinance.data.SettingsRepository
import dev.matt.purrsonalfinance.data.RecurringRepository
import dev.matt.purrsonalfinance.data.RoomRecurringRepository
import dev.matt.purrsonalfinance.data.RoomCategoryRepository
import dev.matt.purrsonalfinance.data.RoomTransactionRepository
import dev.matt.purrsonalfinance.data.TransactionDao
import dev.matt.purrsonalfinance.data.TransactionRepository
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun transactions(impl: RoomTransactionRepository): TransactionRepository
    @Binds abstract fun categories(impl: RoomCategoryRepository): CategoryRepository
    @Binds abstract fun recurring(impl: RoomRecurringRepository): RecurringRepository
    @Binds abstract fun settings(impl: PrefsSettingsRepository): SettingsRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "purrsonalfinance.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()

    @Provides fun transactionDao(db: AppDatabase): TransactionDao = db.transactionDao()
    /** Injected so tests can fix "today". */
    @Provides fun clock(): Clock = Clock.systemDefaultZone()

    @Provides fun categoryDao(db: AppDatabase): CategoryDao = db.categoryDao()
    @Provides fun recurringDao(db: AppDatabase): RecurringDao = db.recurringDao()
    @Provides fun backupDao(db: AppDatabase): BackupDao = db.backupDao()
}
