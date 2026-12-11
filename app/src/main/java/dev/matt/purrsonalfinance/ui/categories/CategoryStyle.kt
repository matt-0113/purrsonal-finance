package dev.matt.purrsonalfinance.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SmokingRooms
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.matt.purrsonalfinance.data.Category
import dev.matt.purrsonalfinance.data.CategoryDefaults

/** The fixed palette and icon set offered for categories. Keys are stored in the database: never rename them. */
object CategoryStyle {
    val palette: List<Int> = listOf(
        0xFF3B5BDB, 0xFF1E9BD7, 0xFF8BC34A, 0xFFA7B845, 0xFFF2C94C, 0xFFF59E0B,
        0xFFF2655F, 0xFFE04848, 0xFFD63AA8, 0xFF5E3C99, 0xFF607D8B, 0xFFADB5BD,
    ).map { it.toInt() }

    val icons: List<Pair<String, ImageVector>> = listOf(
        "label" to Icons.Filled.Label,
        "home" to Icons.Filled.Home,
        "cart" to Icons.Filled.ShoppingCart,
        "restaurant" to Icons.Filled.Restaurant,
        "cafe" to Icons.Filled.LocalCafe,
        "bus" to Icons.Filled.DirectionsBus,
        "flight" to Icons.Filled.Flight,
        "pets" to Icons.Filled.Pets,
        "medical" to Icons.Filled.LocalHospital,
        "school" to Icons.Filled.School,
        "clothing" to Icons.Filled.Checkroom,
        "gift" to Icons.Filled.CardGiftcard,
        "music" to Icons.Filled.MusicNote,
        "movie" to Icons.Filled.Movie,
        "games" to Icons.Filled.SportsEsports,
        "fitness" to Icons.Filled.FitnessCenter,
        "beauty" to Icons.Filled.Spa,
        "smoking" to Icons.Filled.SmokingRooms,
        "bolt" to Icons.Filled.Bolt,
        "subscriptions" to Icons.Filled.Subscriptions,
        "receipt" to Icons.Filled.Receipt,
        "savings" to Icons.Filled.Savings,
        "money" to Icons.Filled.AttachMoney,
        "work" to Icons.Filled.Work,
        "kids" to Icons.Filled.ChildCare,
        "repairs" to Icons.Filled.Build,
        "other" to Icons.Filled.MoreHoriz,
    )

    private val byKey = icons.toMap()

    fun icon(key: String): ImageVector = byKey[key] ?: byKey.getValue(CategoryDefaults.ICON)
}

/** Colored circle with a white icon, as in the reference category picker. */
@Composable
fun CategoryBadge(category: Category?, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val color = Color(category?.color ?: CategoryDefaults.COLOR)
    Box(
        modifier.size(size).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            CategoryStyle.icon(category?.icon ?: CategoryDefaults.ICON),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}
