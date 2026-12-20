package com.celllock.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val CellLockLightColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = PaperWhite,
    primaryContainer = PaperSubtle,
    onPrimaryContainer = InkPrimary,
    secondary = BrandVermilion,
    onSecondary = PaperWhite,
    secondaryContainer = PaperHover,
    onSecondaryContainer = InkPrimary,
    tertiary = StatusLiveGreen,
    onTertiary = PaperWhite,
    background = PaperWhite,
    onBackground = InkPrimary,
    surface = PaperWhite,
    onSurface = InkPrimary,
    surfaceVariant = PaperSubtle,
    onSurfaceVariant = InkSecondary,
    outline = HairlineStrong,
    outlineVariant = Hairline,
    error = StatusErrorRed,
    onError = PaperWhite
)

@Composable
fun CellLockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CellLockLightColorScheme,
        typography = CellLockTypography,
        content = content
    )
}
