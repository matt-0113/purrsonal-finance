package dev.matt.purrsonalfinance

import dev.matt.purrsonalfinance.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Currency
import java.util.Locale

class MoneyTest {
    private val usd = Currency.getInstance("USD")
    private val jpy = Currency.getInstance("JPY")

    @Test fun parsesDecimalPointAndComma() {
        assertEquals(1250L, Money.parseToMinor("12.5", usd))
        assertEquals(1250L, Money.parseToMinor("12,50", usd))
        assertEquals(5L, Money.parseToMinor("0.05", usd))
    }

    @Test fun parsesZeroDecimalCurrency() {
        assertEquals(500L, Money.parseToMinor("500", jpy))
        assertNull(Money.parseToMinor("5.5", jpy))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(Money.parseToMinor("", usd))
        assertNull(Money.parseToMinor("abc", usd))
        assertNull(Money.parseToMinor("0", usd))
        assertNull(Money.parseToMinor("-3", usd))
        assertNull(Money.parseToMinor("1.234", usd))
    }

    @Test fun balanceAllowsZeroAndNegative() {
        assertEquals(0L, Money.parseToMinor("0", usd, allowZeroOrNegative = true))
        assertEquals(-4050L, Money.parseToMinor("-40,5", usd, allowZeroOrNegative = true))
        assertNull(Money.parseToMinor("-", usd, allowZeroOrNegative = true))
        assertEquals("-40.50", Money.toInputText(-4050, usd))
    }

    @Test fun acceptsTrailingZerosBeyondPrecision() {
        assertEquals(100L, Money.parseToMinor("1.000", usd))
    }

    @Test fun roundTripsToInputText() {
        assertEquals("12.50", Money.toInputText(1250, usd))
        assertEquals("500", Money.toInputText(500, jpy))
    }

    @Test fun formatsWholeUnitsForCells() {
        assertEquals("1,474", Money.formatWhole(147350, usd, locale = Locale.US))
        assertEquals("−13", Money.formatWhole(-1300, usd, signed = true, locale = Locale.US))
        assertEquals("+488", Money.formatWhole(48800, usd, signed = true, locale = Locale.US))
        assertEquals("0", Money.formatWhole(-40, usd, signed = true, locale = Locale.US))
        assertEquals("500", Money.formatWhole(500, jpy, locale = Locale.US))
    }

    @Test fun supportedCurrenciesDefaultFromLocaleElseUsd() {
        assertEquals("GBP", dev.matt.purrsonalfinance.data.SupportedCurrencies.default(Locale.UK).currencyCode)
        assertEquals("EUR", dev.matt.purrsonalfinance.data.SupportedCurrencies.default(Locale.GERMANY).currencyCode)
        assertEquals("USD", dev.matt.purrsonalfinance.data.SupportedCurrencies.default(Locale.JAPAN).currencyCode)
    }

    @Test fun formatsForLocale() {
        assertEquals("$12.50", Money.format(1250, usd, Locale.US))
    }
}
