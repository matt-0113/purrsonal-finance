package dev.matt.purrsonalfinance.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds category color, icon and sort order. Existing categories keep their creation order. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN color INTEGER NOT NULL DEFAULT -10453621")
        db.execSQL("ALTER TABLE categories ADD COLUMN icon TEXT NOT NULL DEFAULT 'label'")
        db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE categories SET sortOrder = id")
    }
}

/**
 * Replaces `expenses` with `transactions`, which adds a type and the confirmed and show-in-reports flags.
 * Existing rows become confirmed expenses that show in reports, keeping their ids.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transactions` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL DEFAULT 'EXPENSE', " +
                "`amountMinor` INTEGER NOT NULL, " +
                "`categoryId` INTEGER, " +
                "`epochDay` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, " +
                "`confirmed` INTEGER NOT NULL DEFAULT 1, " +
                "`showInReports` INTEGER NOT NULL DEFAULT 1, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        )
        db.execSQL(
            "INSERT INTO `transactions` (`id`, `type`, `amountMinor`, `categoryId`, `epochDay`, `note`, `confirmed`, `showInReports`) " +
                "SELECT `id`, 'EXPENSE', `amountMinor`, `categoryId`, `epochDay`, `note`, 1, 1 FROM `expenses`",
        )
        db.execSQL("DROP TABLE `expenses`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_epochDay` ON `transactions` (`epochDay`)")
    }
}

/**
 * Adds recurring series and skipped occurrences, and links transactions to the series occurrence
 * they were saved from. `transactions` is rebuilt because SQLite cannot add a foreign key to an
 * existing table.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `categoryId` INTEGER, `note` TEXT NOT NULL, " +
                "`showInReports` INTEGER NOT NULL, `startEpochDay` INTEGER NOT NULL, `unit` TEXT NOT NULL, " +
                "`interval` INTEGER NOT NULL, `weekdays` INTEGER NOT NULL, `endEpochDay` INTEGER, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_categoryId` ON `recurring` (`categoryId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_skips` (" +
                "`recurringId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, PRIMARY KEY(`recurringId`, `epochDay`), " +
                "FOREIGN KEY(`recurringId`) REFERENCES `recurring`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transactions_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL DEFAULT 'EXPENSE', " +
                "`amountMinor` INTEGER NOT NULL, " +
                "`categoryId` INTEGER, " +
                "`epochDay` INTEGER NOT NULL, " +
                "`note` TEXT NOT NULL, " +
                "`confirmed` INTEGER NOT NULL DEFAULT 1, " +
                "`showInReports` INTEGER NOT NULL DEFAULT 1, " +
                "`recurringId` INTEGER, " +
                "`occurrenceEpochDay` INTEGER, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , " +
                "FOREIGN KEY(`recurringId`) REFERENCES `recurring`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
        )
        db.execSQL(
            "INSERT INTO `transactions_new` (`id`, `type`, `amountMinor`, `categoryId`, `epochDay`, `note`, `confirmed`, `showInReports`) " +
                "SELECT `id`, `type`, `amountMinor`, `categoryId`, `epochDay`, `note`, `confirmed`, `showInReports` FROM `transactions`",
        )
        db.execSQL("DROP TABLE `transactions`")
        db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_epochDay` ON `transactions` (`epochDay`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_recurringId` ON `transactions` (`recurringId`)")
    }
}
