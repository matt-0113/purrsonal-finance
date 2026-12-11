package dev.matt.purrsonalfinance.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Currency
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** The currencies the app offers. All use two decimal places, so stored minor units stay valid. */
object SupportedCurrencies {
    val all: List<Currency> = listOf("GBP", "EUR", "USD").map(Currency::getInstance)

    /** The device locale's currency if offered, else US dollars. */
    fun default(locale: Locale = Locale.getDefault()): Currency =
        Money.defaultCurrency(locale).takeIf { it in all } ?: Currency.getInstance("USD")
}

/**
 * App settings. The currency only changes how amounts are shown and entered: amounts are not
 * converted (single currency; see docs/decisions.md).
 */
interface SettingsRepository {
    val currency: StateFlow<Currency>
    fun setCurrency(currency: Currency)

    /** Cat theming: palette, paw prints and cat empty screens. Off by default. */
    val catMode: StateFlow<Boolean>
    fun setCatMode(on: Boolean)
}

@Singleton
class PrefsSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsRepository {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(
        prefs.getString(KEY_CURRENCY, null)
            ?.let { code -> SupportedCurrencies.all.find { it.currencyCode == code } }
            ?: SupportedCurrencies.default(),
    )
    override val currency: StateFlow<Currency> = _currency.asStateFlow()

    override fun setCurrency(currency: Currency) {
        require(currency in SupportedCurrencies.all) { "Unsupported currency ${currency.currencyCode}" }
        prefs.edit().putString(KEY_CURRENCY, currency.currencyCode).apply()
        _currency.value = currency
    }

    private val _catMode = MutableStateFlow(prefs.getBoolean(KEY_CAT_MODE, false))
    override val catMode: StateFlow<Boolean> = _catMode.asStateFlow()

    override fun setCatMode(on: Boolean) {
        prefs.edit().putBoolean(KEY_CAT_MODE, on).apply()
        _catMode.value = on
    }

    private companion object {
        const val KEY_CURRENCY = "currency"
        const val KEY_CAT_MODE = "cat_mode"
    }
}
