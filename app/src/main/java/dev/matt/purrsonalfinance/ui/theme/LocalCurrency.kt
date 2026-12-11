package dev.matt.purrsonalfinance.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import dev.matt.purrsonalfinance.data.SupportedCurrencies
import java.util.Currency

/** The currency chosen in Settings, provided at the root by MainActivity. */
val LocalCurrency = staticCompositionLocalOf<Currency> { SupportedCurrencies.default() }
