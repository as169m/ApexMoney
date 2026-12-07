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
data class ApexSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color
)

val LocalApexColors = staticCompositionLocalOf {
    ApexSemanticColors(
        income = ApexIncome,
        incomeContainer = ApexIncomeContainerLight,
        expense = ApexExpense,
        expenseContainer = ApexExpenseContainerLight,
        pending = ApexPending,
        pendingContainer = ApexPendingContainerLight,
        cardBorder = ApexLightBorder,
        heroStart = Color(0xFF0F172A),
        heroEnd = Color(0xFF1E3A8A)
    )
}

private val ApexDarkColorScheme = darkColorScheme(
    primary = ApexPrimaryLight,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = ApexPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = ApexSecondaryContainerDark,
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFF34D399),
    background = ApexDarkBackground,
    onBackground = ApexDarkOnSurface,
    surface = ApexDarkSurface,
    onSurface = ApexDarkOnSurface,
    surfaceVariant = ApexDarkSurfaceVariant,
    onSurfaceVariant = ApexDarkOnSurfaceMuted,
    outline = ApexDarkBorder,
    error = Color(0xFFF87171),
    errorContainer = ApexExpenseContainerDark,
    onErrorContainer = Color(0xFFFEE2E2)
)

private val ApexLightColorScheme = lightColorScheme(
    primary = ApexPrimary,
    onPrimary = Color.White,
    primaryContainer = ApexPrimaryContainerLight,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = ApexSecondary,
    onSecondary = Color.White,
    secondaryContainer = ApexSecondaryContainerLight,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = ApexIncome,
    background = ApexLightBackground,
    onBackground = ApexLightOnSurface,
    surface = ApexLightSurface,
    onSurface = ApexLightOnSurface,
    surfaceVariant = ApexLightSurfaceVariant,
    onSurfaceVariant = ApexLightOnSurfaceMuted,
    outline = ApexLightBorder,
    error = ApexExpense,
    errorContainer = ApexExpenseContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemePreference { SYSTEM, LIGHT, DARK }

@Composable
fun ApexMoneyTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (darkTheme) ApexDarkColorScheme else ApexLightColorScheme
    val semanticColors = if (darkTheme) {
        ApexSemanticColors(
            income = Color(0xFF4ADE80),
            incomeContainer = ApexIncomeContainerDark,
            expense = Color(0xFFF87171),
            expenseContainer = ApexExpenseContainerDark,
            pending = Color(0xFFFBBF24),
            pendingContainer = ApexPendingContainerDark,
            cardBorder = ApexDarkBorder,
            heroStart = Color(0xFF111827),
            heroEnd = Color(0xFF1E3A8A)
        )
    } else {
        ApexSemanticColors(
            income = ApexIncome,
            incomeContainer = ApexIncomeContainerLight,
            expense = ApexExpense,
            expenseContainer = ApexExpenseContainerLight,
            pending = ApexPending,
            pendingContainer = ApexPendingContainerLight,
            cardBorder = ApexLightBorder,
            heroStart = Color(0xFF0F172A),
            heroEnd = Color(0xFF1D4ED8)
        )
    }

    CompositionLocalProvider(LocalApexColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApexTypography,
            shapes = ApexShapes,
            content = content
        )
    }
}
