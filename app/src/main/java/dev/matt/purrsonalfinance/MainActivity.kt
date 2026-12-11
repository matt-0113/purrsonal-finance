package dev.matt.purrsonalfinance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.matt.purrsonalfinance.data.SettingsRepository
import dev.matt.purrsonalfinance.ui.theme.LocalCatMode
import dev.matt.purrsonalfinance.ui.theme.LocalCurrency
import javax.inject.Inject
import dev.matt.purrsonalfinance.ui.PurrsonalFinanceNavHost
import dev.matt.purrsonalfinance.ui.theme.PurrsonalFinanceTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val currency by settings.currency.collectAsStateWithLifecycle()
            val catMode by settings.catMode.collectAsStateWithLifecycle()
            PurrsonalFinanceTheme(catMode = catMode) {
                CompositionLocalProvider(LocalCurrency provides currency, LocalCatMode provides catMode) {
                    PurrsonalFinanceNavHost()
                }
            }
        }
    }
}
