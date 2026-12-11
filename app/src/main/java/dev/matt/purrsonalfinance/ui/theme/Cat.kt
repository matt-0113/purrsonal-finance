package dev.matt.purrsonalfinance.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.matt.purrsonalfinance.R

/** Cat mode from Settings, provided at the root by MainActivity. */
val LocalCatMode = staticCompositionLocalOf { false }

/*
 * Cat mode palette, from the launcher icon: ginger primary, cream surfaces, green secondary.
 * Text pairs (onX on X) meet 4.5:1.
 */
internal val CatLightColors = lightColorScheme(
    primary = Color(0xFFA8501F), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2), onPrimaryContainer = Color(0xFF3A1600),
    secondary = Color(0xFF2E7D4F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFC9EBD3), onSecondaryContainer = Color(0xFF00210F),
    tertiary = Color(0xFF7A5A00), onTertiary = Color.White,
    background = Color(0xFFFFF8F1), onBackground = Color(0xFF2A1F17),
    surface = Color(0xFFFFF8F1), onSurface = Color(0xFF2A1F17),
    surfaceVariant = Color(0xFFF2E0D0), onSurfaceVariant = Color(0xFF5C4A3D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFDF2E7),
    surfaceContainer = Color(0xFFFBEDE0), surfaceContainerHigh = Color(0xFFF6E6D7),
    surfaceContainerHighest = Color(0xFFF1E0CE),
    outline = Color(0xFF8C7666), outlineVariant = Color(0xFFDCC6B4),
    inverseSurface = Color(0xFF3F322A), inverseOnSurface = Color(0xFFFCEEE3),
)

internal val CatDarkColors = darkColorScheme(
    primary = Color(0xFFFFB68A), onPrimary = Color(0xFF552000),
    primaryContainer = Color(0xFF7A3510), onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFF8FD5A6), onSecondary = Color(0xFF00391C),
    secondaryContainer = Color(0xFF13502D), onSecondaryContainer = Color(0xFFC9EBD3),
    tertiary = Color(0xFFE9C26A), onTertiary = Color(0xFF3F2E00),
    background = Color(0xFF1E1712), onBackground = Color(0xFFF1E0D4),
    surface = Color(0xFF1E1712), onSurface = Color(0xFFF1E0D4),
    surfaceVariant = Color(0xFF53443A), onSurfaceVariant = Color(0xFFD7C2B2),
    surfaceContainerLowest = Color(0xFF18120E), surfaceContainerLow = Color(0xFF241C16),
    surfaceContainer = Color(0xFF2A211B), surfaceContainerHigh = Color(0xFF352A22),
    surfaceContainerHighest = Color(0xFF40332A),
    outline = Color(0xFFA08D7E), outlineVariant = Color(0xFF53443A),
    inverseSurface = Color(0xFFF1E0D4), inverseOnSurface = Color(0xFF3F322A),
)

/** Faint, staggered paw prints behind the content, in Cat mode only. */
@Composable
fun Modifier.pawBackground(): Modifier {
    if (!LocalCatMode.current) return this
    val painter = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_paw))
    val tint = ColorFilter.tint(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
    return drawBehind {
        val step = 76.dp.toPx()
        val paw = 22.dp.toPx()
        var y = step / 3
        var row = 0
        while (y < size.height + paw) {
            var x = if (row % 2 == 0) step / 4 else step * 3 / 4
            while (x < size.width + paw) {
                rotate(if (row % 2 == 0) -20f else 18f, pivot = Offset(x, y)) {
                    translate(x - paw / 2, y - paw / 2) {
                        with(painter) { draw(Size(paw, paw), colorFilter = tint) }
                    }
                }
                x += step
            }
            y += step * 0.8f
            row++
        }
    }
}

/** A small paw print, e.g. stamped on today's date. */
@Composable
fun PawStamp(color: Color, modifier: Modifier = Modifier) {
    Image(
        painterResource(R.drawable.ic_paw),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(12.dp),
    )
}

/** Empty-screen message; in Cat mode with a sleeping cat above it. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (LocalCatMode.current) {
            Image(
                painterResource(R.drawable.cat_sleeping),
                contentDescription = null,
                modifier = if (compact) Modifier.size(112.dp, 70.dp) else Modifier.size(192.dp, 120.dp),
            )
        }
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
