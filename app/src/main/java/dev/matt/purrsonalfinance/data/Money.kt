package dev.matt.purrsonalfinance.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object Money {
    /**
     * Parses user input such as "12.5" or "12,50" into minor units for [currency].
     * Returns null for blank, malformed or over-precise input, and for zero or negative
     * amounts unless [allowZeroOrNegative] (used for balance entries).
     */
    fun parseToMinor(input: String, currency: Currency, allowZeroOrNegative: Boolean = false): Long? {
        val text = input.trim().replace(',', '.')
        if (text.isEmpty()) return null
        val value = text.toBigDecimalOrNull() ?: return null
        val digits = currency.defaultFractionDigits.coerceAtLeast(0)
        if (value.scale() > digits && value.stripTrailingZeros().scale() > digits) return null
        if (!allowZeroOrNegative && value.signum() <= 0) return null
        return try {
            value.setScale(digits, RoundingMode.UNNECESSARY)
                .movePointRight(digits)
                .longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Plain editable text for [minor], e.g. 1250 -> "12.50". */
    fun toInputText(minor: Long, currency: Currency): String {
        val digits = currency.defaultFractionDigits.coerceAtLeast(0)
        return BigDecimal(minor).movePointLeft(digits).setScale(digits).toPlainString()
    }

    fun format(minor: Long, currency: Currency, locale: Locale = Locale.getDefault()): String {
        val digits = currency.defaultFractionDigits.coerceAtLeast(0)
        val nf = NumberFormat.getCurrencyInstance(locale)
        nf.currency = currency
        return nf.format(BigDecimal(minor).movePointLeft(digits))
    }

    /**
     * Whole units without a currency symbol, rounded half up, for tight spaces such as calendar
     * cells: 147350 -> "1,474". With [signed], positive values get a "+" and negative a "−".
     */
    fun formatWhole(minor: Long, currency: Currency, signed: Boolean = false, locale: Locale = Locale.getDefault()): String {
        val digits = currency.defaultFractionDigits.coerceAtLeast(0)
        val whole = BigDecimal(minor).movePointLeft(digits).setScale(0, RoundingMode.HALF_UP)
        val text = NumberFormat.getIntegerInstance(locale).format(whole.abs())
        return when {
            whole.signum() < 0 -> "−$text"
            signed && whole.signum() > 0 -> "+$text"
            else -> text
        }
    }

    /** Default currency from the device locale, falling back to USD. */
    fun defaultCurrency(locale: Locale = Locale.getDefault()): Currency =
        try {
            Currency.getInstance(locale)
        } catch (e: IllegalArgumentException) {
            Currency.getInstance("USD")
        }
}
