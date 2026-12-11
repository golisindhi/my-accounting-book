package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AccountingSemanticColors(
    val paid: Color,
    val paidContainer: Color,
    val partial: Color,
    val partialContainer: Color,
    val unpaid: Color,
    val unpaidContainer: Color,
    val advance: Color,
    val advanceContainer: Color,
    val adjustment: Color,
    val adjustmentContainer: Color,
    val heroStart: Color,
    val heroEnd: Color
)

private val LightSemanticColors = AccountingSemanticColors(
    paid = EmeraldPaid,
    paidContainer = EmeraldPaidContainer,
    partial = AmberPartial,
    partialContainer = AmberPartialContainer,
    unpaid = CrimsonUnpaid,
    unpaidContainer = CrimsonUnpaidContainer,
    advance = TealAdvance,
    advanceContainer = TealAdvanceContainer,
    adjustment = IndigoAdjustment,
    adjustmentContainer = IndigoAdjustmentContainer,
    heroStart = RoyalCobalt,
    heroEnd = SapphireBlue
)

private val DarkSemanticColors = AccountingSemanticColors(
    paid = EmeraldPaidDark,
    paidContainer = EmeraldPaidDarkContainer,
    partial = AmberPartialDark,
    partialContainer = AmberPartialDarkContainer,
    unpaid = CrimsonUnpaidDark,
    unpaidContainer = CrimsonUnpaidDarkContainer,
    advance = TealAdvanceDark,
    advanceContainer = TealAdvanceDarkContainer,
    adjustment = IndigoAdjustmentDark,
    adjustmentContainer = IndigoAdjustmentDarkContainer,
    heroStart = Color(0xFF0C2A4D),
    heroEnd = Color(0xFF15428A)
)

val LocalAccountingColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = RoyalCobalt,
    onPrimary = Color.White,
    primaryContainer = IceBlueSurface,
    onPrimaryContainer = RoyalCobalt,
    secondary = SapphireBlue,
    onSecondary = Color.White,
    secondaryContainer = SoftSlateContainer,
    onSecondaryContainer = DeepSlateInk,
    tertiary = TealAdvance,
    onTertiary = Color.White,
    tertiaryContainer = TealAdvanceContainer,
    onTertiaryContainer = DeepSlateInk,
    background = PorcelainBackground,
    onBackground = DeepSlateInk,
    surface = PureWhiteSurface,
    onSurface = DeepSlateInk,
    surfaceVariant = SoftSlateContainer,
    onSurfaceVariant = MutedSlateInk,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = Color(0xFFFBFDFF),
    surfaceContainer = Color(0xFFF1F5FB),
    surfaceContainerHigh = SoftSlateContainer,
    outline = SubtleOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = CrimsonUnpaid,
    onError = Color.White,
    errorContainer = CrimsonUnpaidContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyBlueDarkPrimary,
    onPrimary = Color(0xFF062040),
    primaryContainer = DeepBlueDarkContainer,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF092140),
    secondaryContainer = NavySurfaceVariant,
    onSecondaryContainer = IceWhiteInk,
    tertiary = TealAdvanceDark,
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = TealAdvanceDarkContainer,
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = MidnightBackground,
    onBackground = IceWhiteInk,
    surface = NavySurface,
    onSurface = IceWhiteInk,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = CoolGrayInk,
    surfaceContainerLowest = Color(0xFF070D19),
    surfaceContainerLow = NavySurface,
    surfaceContainer = Color(0xFF152238),
    surfaceContainerHigh = NavySurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E2F4C),
    error = CrimsonUnpaidDark,
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonUnpaidDarkContainer,
    onErrorContainer = Color(0xFFFECACA)
)

val AccountingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AccountingBookTheme(
    themeMode: String = "SYSTEM",
    isGujarati: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val typography = createAppTypography(isGujarati = isGujarati)

    CompositionLocalProvider(LocalAccountingColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AccountingShapes,
            content = content
        )
    }
}
