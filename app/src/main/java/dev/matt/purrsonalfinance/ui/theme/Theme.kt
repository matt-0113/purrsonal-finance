package dev.matt.purrsonalfinance.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun PurrsonalFinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    catMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        catMode -> if (darkTheme) CatDarkColors else CatLightColors
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/*
 * Fixed money colours, the same whatever the theme (dynamic colour can be grey): blue for income,
 * red for spending, as in the reference. Text colours meet 4.5:1 on the surface; the container
 * colours carry white text at 4.5:1 or better.
 */

/** Income amounts as text. */
@Composable
fun incomeColor(): Color = if (isSystemInDarkTheme()) Color(0xFF90CAF9) else Color(0xFF1565C0)

/** Spending amounts and overspend as text. */
@Composable
fun spendingColor(): Color = if (isSystemInDarkTheme()) Color(0xFFEF9A9A) else Color(0xFFC62828)

/** Background for income figures, with white text. */
val IncomeContainer = Color(0xFF1565C0)

/** Background for spending figures, with white text. */
val SpendingContainer = Color(0xFFC62828)
