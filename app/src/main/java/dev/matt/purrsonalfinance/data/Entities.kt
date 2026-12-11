package dev.matt.purrsonalfinance.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.matt.purrsonalfinance.domain.RepeatUnit

object CategoryDefaults {
    /** 0xFF607D8B (slate) as a signed Int. */
    const val COLOR = -10453621
    const val ICON = "label"
}

@Entity(tableName = "categories", indices = [Index(value = ["name"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "-10453621") val color: Int = CategoryDefaults.COLOR,
    @ColumnInfo(defaultValue = "label") val icon: String = CategoryDefaults.ICON,
    @ColumnInfo(defaultValue = "0") val sortOrder: Long = 0,
)

/** Stored by name; never rename the constants. */
enum class TransactionType { EXPENSE, INCOME, BALANCE }

/**
 * Amounts are stored as integer minor units (e.g. cents) to avoid floating point errors.
 * Expense and income amounts are positive; the [type] gives the direction. A [TransactionType.BALANCE]
 * amount is the total balance at the start of [epochDay] and may be zero or negative.
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = RecurringEntity::class,
            parentColumns = ["id"],
            childColumns = ["recurringId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("categoryId"), Index("epochDay"), Index("recurringId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "EXPENSE") val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long,
    @ColumnInfo(name = "categoryId") val categoryId: Long?,
    /** Local date as [java.time.LocalDate.toEpochDay]. */
    val epochDay: Long,
    val note: String = "",
    /** True once it has actually happened; false while expected. */
    @ColumnInfo(defaultValue = "1") val confirmed: Boolean = true,
    /** False excludes it from spending and income summaries, not from the balance. */
    @ColumnInfo(defaultValue = "1") val showInReports: Boolean = true,
    /** The series this was saved from, if any; null after the series is deleted. */
    val recurringId: Long? = null,
    /** The scheduled date in that series this transaction stands for (its own date may differ). */
    val occurrenceEpochDay: Long? = null,
)

data class TransactionWithCategory(
    @Embedded val transaction: TransactionEntity,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: CategoryEntity?,
)

/**
 * A repeating income or expense. Its occurrences are not stored: they are projected from the rule
 * as unconfirmed items until one is saved as a transaction (linked by `recurringId` and
 * `occurrenceEpochDay`) or skipped. [weekdays] is a bit mask, Monday = bit 0; 0 means the start
 * date's weekday.
 */
@Entity(
    tableName = "recurring",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("categoryId")],
)
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val categoryId: Long?,
    val note: String,
    val showInReports: Boolean,
    val startEpochDay: Long,
    val unit: RepeatUnit,
    val interval: Int,
    val weekdays: Int,
    val endEpochDay: Long?,
)

data class RecurringWithCategory(
    @Embedded val recurring: RecurringEntity,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: CategoryEntity?,
)

/** An occurrence the user deleted; it is no longer projected. */
@Entity(
    tableName = "recurring_skips",
    primaryKeys = ["recurringId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = RecurringEntity::class,
            parentColumns = ["id"],
            childColumns = ["recurringId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RecurringSkipEntity(
    val recurringId: Long,
    val epochDay: Long,
)
