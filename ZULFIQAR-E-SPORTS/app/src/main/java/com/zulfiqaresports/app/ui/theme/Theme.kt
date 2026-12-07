package com.zulfiqaresports.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZfqDarkScheme = darkColorScheme(
    primary = ZfqColors.Red,
    onPrimary = ZfqColors.Text,
    secondary = ZfqColors.Gold,
    onSecondary = ZfqColors.Background,
    background = ZfqColors.Background,
    onBackground = ZfqColors.Text,
    surface = ZfqColors.Surface,
    onSurface = ZfqColors.Text,
    surfaceVariant = ZfqColors.SurfaceRaised,
    onSurfaceVariant = ZfqColors.Muted,
    outline = ZfqColors.Border
)

@Composable
fun ZulfiqarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZfqDarkScheme,
        shapes = MaterialTheme.shapes.copy(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
