package de.jh.transkriptor.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Fallback: elegantes Dark-Theme (Deep Charcoal + Soft Lavender/Blue)
private val CharcoalScheme = darkColorScheme(
    primary = Color(0xFFC8BFFF),          // Soft Lavender
    onPrimary = Color(0xFF25204B),
    primaryContainer = Color(0xFF3C3663),
    onPrimaryContainer = Color(0xFFE4DFFF),
    secondary = Color(0xFFA8C7FA),        // Soft Blue
    onSecondary = Color(0xFF0A305F),
    secondaryContainer = Color(0xFF274777),
    onSecondaryContainer = Color(0xFFD6E3FF),
    background = Color(0xFF121316),       // Deep Charcoal
    onBackground = Color(0xFFE4E2E6),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE4E2E6),
    surfaceVariant = Color(0xFF45464C),
    onSurfaceVariant = Color(0xFFC5C5CE),
    surfaceContainer = Color(0xFF1E1F24),
    surfaceContainerHigh = Color(0xFF282A2F),
    outlineVariant = Color(0xFF45464C)
)

// Pixel-Look: stark abgerundete Ecken, 28dp für Cards & Sheets
private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TranskriptorTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colorScheme = when {
        // Dynamic Color (Monet) auf Android 12+
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (isSystemInDarkTheme()) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        else -> CharcoalScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = PixelShapes,
        content = content
    )
}
