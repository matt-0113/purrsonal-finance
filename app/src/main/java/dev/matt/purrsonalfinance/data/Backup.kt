package dev.matt.purrsonalfinance.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.matt.purrsonalfinance.domain.RepeatRule
import dev.matt.purrsonalfinance.domain.RepeatUnit
import dev.matt.purrsonalfinance.domain.transactionsCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.util.Currency
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the app stores, as database rows. */
data class BackupSnapshot(
    val categories: List<CategoryEntity>,
    val recurring: List<RecurringEntity>,
    val skips: List<RecurringSkipEntity>,
    val transactions: List<TransactionEntity>,
    val currencyCode: String?,
)

class NotABackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The backup file: JSON with a marker, a format number, and every row of every table, ids kept.
 * Format 1 matches database version 4. Decoding checks the structure and, with [checkValues], the
 * values, so nothing is replaced by a file the app could not then show.
 */
object BackupCodec {
    private const val APP = "purrsonal-finance"
    const val FORMAT = 1

    fun encode(s: BackupSnapshot): String = JSONObject().apply {
        put("app", APP)
        put("format", FORMAT)
        s.currencyCode?.let { put("currency", it) }
        put("categories", JSONArray(s.categories.map { c ->
            JSONObject().put("id", c.id).put("name", c.name).put("color", c.color).put("icon", c.icon).put("sortOrder", c.sortOrder)
        }))
        put("recurring", JSONArray(s.recurring.map { r ->
            JSONObject().put("id", r.id).put("type", r.type.name).put("amountMinor", r.amountMinor)
                .putOpt("categoryId", r.categoryId).put("note", r.note).put("showInReports", r.showInReports)
                .put("startEpochDay", r.startEpochDay).put("unit", r.unit.name).put("interval", r.interval)
                .put("weekdays", r.weekdays).putOpt("endEpochDay", r.endEpochDay)
        }))
        put("skips", JSONArray(s.skips.map { k -> JSONObject().put("recurringId", k.recurringId).put("epochDay", k.epochDay) }))
        put("transactions", JSONArray(s.transactions.map { t ->
            JSONObject().put("id", t.id).put("type", t.type.name).put("amountMinor", t.amountMinor)
                .putOpt("categoryId", t.categoryId).put("epochDay", t.epochDay).put("note", t.note)
                .put("confirmed", t.confirmed).put("showInReports", t.showInReports)
                .putOpt("recurringId", t.recurringId).putOpt("occurrenceEpochDay", t.occurrenceEpochDay)
        }))
    }.toString(2)

    fun decode(text: String): BackupSnapshot = try {
        val o = JSONObject(text)
        if (o.optString("app") != APP) throw NotABackupException("Not a Purrsonal Finance backup")
        if (o.getInt("format") > FORMAT) throw NotABackupException("Backup is from a newer version")
        BackupSnapshot(
            categories = o.getJSONArray("categories").objects().map {
                CategoryEntity(it.getLong("id"), it.getString("name"), it.getInt("color"), it.getString("icon"), it.getLong("sortOrder"))
            },
            recurring = o.getJSONArray("recurring").objects().map {
                RecurringEntity(
                    id = it.getLong("id"),
                    type = TransactionType.valueOf(it.getString("type")),
                    amountMinor = it.getLong("amountMinor"),
                    categoryId = it.optLongOrNull("categoryId"),
                    note = it.getString("note"),
                    showInReports = it.getBoolean("showInReports"),
                    startEpochDay = it.getLong("startEpochDay"),
                    unit = RepeatUnit.valueOf(it.getString("unit")),
                    interval = it.getInt("interval"),
                    weekdays = it.getInt("weekdays"),
                    endEpochDay = it.optLongOrNull("endEpochDay"),
                )
            },
            skips = o.getJSONArray("skips").objects().map { RecurringSkipEntity(it.getLong("recurringId"), it.getLong("epochDay")) },
            transactions = o.getJSONArray("transactions").objects().map {
                TransactionEntity(
                    id = it.getLong("id"),
                    type = TransactionType.valueOf(it.getString("type")),
                    amountMinor = it.getLong("amountMinor"),
                    categoryId = it.optLongOrNull("categoryId"),
                    epochDay = it.getLong("epochDay"),
                    note = it.getString("note"),
                    confirmed = it.getBoolean("confirmed"),
                    showInReports = it.getBoolean("showInReports"),
                    recurringId = it.optLongOrNull("recurringId"),
                    occurrenceEpochDay = it.optLongOrNull("occurrenceEpochDay"),
                )
            },
            currencyCode = o.optString("currency").ifEmpty { null },
        ).also { it.checkValues() }
    } catch (e: NotABackupException) {
        throw e
    } catch (e: Exception) {
        throw NotABackupException("Unreadable backup file", e)
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
    private fun JSONObject.optLongOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
}

/** Dates the app can show and project from; the date pickers offer 1900 to 2100. */
private val VALID_DAYS = LocalDate.of(1900, 1, 1).toEpochDay()..LocalDate.of(2200, 12, 31).toEpochDay()

/** Larger than years of daily use; a bigger file is not a backup and could exhaust memory. */
private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

/**
 * Throws [NotABackupException] unless every row holds values the app itself would save: anything
 * else could crash every screen after a restore (e.g. a series with interval 0), with no way back
 * short of clearing the app's data.
 */
internal fun BackupSnapshot.checkValues() {
    fun check(ok: Boolean) {
        if (!ok) throw NotABackupException("Backup contains invalid data")
    }
    fun Long?.isDayOrNull() = this == null || this in VALID_DAYS
    fun <T> List<T>.isUniqueBy(key: (T) -> Any) = map(key).toSet().size == size

    val categoryIds = categories.map { it.id }.toSet()
    val recurringIds = recurring.map { it.id }.toSet()
    fun Long?.isCategoryOrNull() = this == null || this in categoryIds

    check(categories.isUniqueBy { it.id } && categories.isUniqueBy { it.name })
    check(categories.all { it.name.isNotBlank() })

    check(recurring.isUniqueBy { it.id })
    check(
        recurring.all {
            it.type != TransactionType.BALANCE && it.amountMinor > 0 &&
                it.interval in 1..RepeatRule.MAX_INTERVAL && it.weekdays in 0..0b1111111 &&
                it.startEpochDay in VALID_DAYS && it.endEpochDay.isDayOrNull() && it.categoryId.isCategoryOrNull()
        },
    )

    check(skips.isUniqueBy { it.recurringId to it.epochDay })
    check(skips.all { it.recurringId in recurringIds && it.epochDay in VALID_DAYS })

    check(transactions.isUniqueBy { it.id })
    check(
        transactions.all {
            val amountOk = if (it.type == TransactionType.BALANCE) it.categoryId == null else it.amountMinor > 0
            amountOk && it.epochDay in VALID_DAYS && it.occurrenceEpochDay.isDayOrNull() &&
                it.categoryId.isCategoryOrNull() && (it.recurringId == null || it.recurringId in recurringIds)
        },
    )
}

/** Reads the whole stream as UTF-8, refusing more than [limit] bytes. */
internal fun InputStream.readTextUpTo(limit: Int): String {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        if (out.size() + n > limit) throw NotABackupException("File is too large to be a backup")
        out.write(buffer, 0, n)
    }
    return out.toString(Charsets.UTF_8.name())
}

/** Writes backups and CSV exports to, and restores from, files the user picks. */
@Singleton
class DataTransfer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BackupDao,
    private val transactions: TransactionRepository,
    private val settings: SettingsRepository,
) {
    suspend fun snapshot() = BackupSnapshot(
        dao.categories(), dao.recurring(), dao.skips(), dao.transactions(), settings.currency.value.currencyCode,
    )

    suspend fun backUp(uri: Uri) = write(uri, BackupCodec.encode(snapshot()))

    /** Returns the number of transactions restored. Throws [NotABackupException] and changes nothing if the file is bad. */
    suspend fun restore(uri: Uri): Int {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readTextUpTo(MAX_BACKUP_BYTES) }
        } ?: throw NotABackupException("Could not open the file")
        val snapshot = BackupCodec.decode(text)
        dao.replaceAll(snapshot)
        snapshot.currencyCode
            ?.let { code -> SupportedCurrencies.all.find { it.currencyCode == code } }
            ?.let(settings::setCurrency)
        return snapshot.transactions.size
    }

    /** Saved transactions only; projected occurrences are not data. */
    suspend fun exportCsv(uri: Uri, currency: Currency) =
        write(uri, transactionsCsv(transactions.observeTransactions().first(), currency))

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
            ?: error("Could not open the file")
    }
}
