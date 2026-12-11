package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(
    val wireId: String,
    val label: String,
    val subtitle: String,
    val isDark: Boolean,
    val canvasHex: Long,
    val surfaceHex: Long,
    val accentHex: Long,
) {
    LIGHT("light", "Evergreen", "Fresh mint-white with emerald", false, 0xFFF5FBF8, 0xFFFFFFFF, 0xFF006C45),
    DARK("dark", "Graphite", "Neutral charcoal, soft mint", true, 0xFF07090C, 0xFF171A1C, 0xFF6CCEA6),
    CREAM_BLUE("cream-blue", "Harbor", "Cool white, ink blue", false, 0xFFF6F9FD, 0xFFFFFFFF, 0xFF005BA6),
    MIDNIGHT_BLUE("midnight-blue", "Night Harbor", "Deep navy, sky blue", true, 0xFF030915, 0xFF111A26, 0xFF71C1F7),
    OBSIDIAN_AMBER("obsidian-amber", "Aubergine", "Plum dark, soft lavender", true, 0xFF0B0710, 0xFF1C1722, 0xFFC2A7F4),
    MULBERRY("mulberry", "Mulberry", "Bright white with rich plum", false, 0xFFFAF8FA, 0xFFFFFFFF, 0xFF4A154B);

    companion object {
        fun fromWire(value: String?, systemDark: Boolean): AppThemeMode {
            val matched = entries.firstOrNull { it.wireId == value }
            if (matched != null) return matched
            return if (systemDark) DARK else LIGHT
        }
    }
}

data class FinanceSemanticColors(
    val income: Color,
    val onIncome: Color,
    val incomeContainer: Color,
    val expense: Color,
    val onExpense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
)

val LightFinanceColors = FinanceSemanticColors(
    income = Color(0xFF006C45),
    onIncome = Color(0xFFFFFFFF),
    incomeContainer = Color(0xFFE6FBEF),
    expense = Color(0xFFB42318),
    onExpense = Color(0xFFFFFFFF),
    expenseContainer = Color(0xFFFEF3F2),
    warning = Color(0xFFB54708),
    warningContainer = Color(0xFFFEF0C7),
)

val DarkFinanceColors = FinanceSemanticColors(
    income = Color(0xFF6CCEA6),
    onIncome = Color(0xFF07090C),
    incomeContainer = Color(0xFF0A3324),
    expense = Color(0xFFF97066),
    onExpense = Color(0xFF1A0707),
    expenseContainer = Color(0xFF3E1414),
    warning = Color(0xFFFDB022),
    warningContainer = Color(0xFF3A2807),
)

fun colorSchemeFor(mode: AppThemeMode): ColorScheme = when (mode) {
    AppThemeMode.LIGHT -> lightColorScheme(
        primary = Color(0xFF006C45),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD0F6E0),
        onPrimaryContainer = Color(0xFF002716),
        secondary = Color(0xFF183E2B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE6FBEF),
        onSecondaryContainer = Color(0xFF035637),
        tertiary = Color(0xFF25855B),
        background = Color(0xFFF5FBF8),
        onBackground = Color(0xFF171A19),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF171A19),
        surfaceVariant = Color(0xFFEEF3F0),
        onSurfaceVariant = Color(0xFF3C413F),
        outline = Color(0xFFB7C0BB),
        outlineVariant = Color(0xFFE0E5E3),
        error = Color(0xFFB42318),
        onError = Color(0xFFFFFFFF),
    )

    AppThemeMode.DARK -> darkColorScheme(
        primary = Color(0xFF6CCEA6),
        onPrimary = Color(0xFF07090C),
        primaryContainer = Color(0xFF00402C),
        onPrimaryContainer = Color(0xFFCEF6E3),
        secondary = Color(0xFF79DBB2),
        onSecondary = Color(0xFF07090C),
        secondaryContainer = Color(0xFF03553C),
        onSecondaryContainer = Color(0xFFCEF6E3),
        tertiary = Color(0xFF3CA17B),
        background = Color(0xFF07090C),
        onBackground = Color(0xFFF6F9FD),
        surface = Color(0xFF171A1C),
        onSurface = Color(0xFFF6F9FD),
        surfaceVariant = Color(0xFF282A2D),
        onSurfaceVariant = Color(0xFFCFD2D5),
        outline = Color(0xFF535659),
        outlineVariant = Color(0xFF282A2D),
        error = Color(0xFFF97066),
        onError = Color(0xFF1A0707),
    )

    AppThemeMode.CREAM_BLUE -> lightColorScheme(
        primary = Color(0xFF005BA6),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDEEDFE),
        onPrimaryContainer = Color(0xFF001F42),
        secondary = Color(0xFF14375A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEFF6FE),
        onSecondaryContainer = Color(0xFF004885),
        tertiary = Color(0xFF1C73C5),
        background = Color(0xFFF6F9FD),
        onBackground = Color(0xFF151A1F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF151A1F),
        surfaceVariant = Color(0xFFECF3FA),
        onSurfaceVariant = Color(0xFF3B4046),
        outline = Color(0xFFB4BECA),
        outlineVariant = Color(0xFFDEE5EC),
        error = Color(0xFFB42318),
        onError = Color(0xFFFFFFFF),
    )

    AppThemeMode.MIDNIGHT_BLUE -> darkColorScheme(
        primary = Color(0xFF71C1F7),
        onPrimary = Color(0xFF030915),
        primaryContainer = Color(0xFF022439),
        onPrimaryContainer = Color(0xFFD9EFFF),
        secondary = Color(0xFF96D3FE),
        onSecondary = Color(0xFF030915),
        secondaryContainer = Color(0xFF0B2E48),
        onSecondaryContainer = Color(0xFFD9EFFF),
        tertiary = Color(0xFF4CA8E6),
        background = Color(0xFF030915),
        onBackground = Color(0xFFF6F9FE),
        surface = Color(0xFF111A26),
        onSurface = Color(0xFFF6F9FE),
        surfaceVariant = Color(0xFF1C2736),
        onSurfaceVariant = Color(0xFFC8D3E0),
        outline = Color(0xFF3B4A5E),
        outlineVariant = Color(0xFF1F2B3C),
        error = Color(0xFFF97066),
        onError = Color(0xFF1A0707),
    )

    AppThemeMode.OBSIDIAN_AMBER -> darkColorScheme(
        primary = Color(0xFFC2A7F4),
        onPrimary = Color(0xFF0B0710),
        primaryContainer = Color(0xFF261B38),
        onPrimaryContainer = Color(0xFFEEE7FE),
        secondary = Color(0xFFD4BDFF),
        onSecondary = Color(0xFF0B0710),
        secondaryContainer = Color(0xFF33244B),
        onSecondaryContainer = Color(0xFFEEE7FE),
        tertiary = Color(0xFF9D7ED9),
        background = Color(0xFF0B0710),
        onBackground = Color(0xFFFBF8FF),
        surface = Color(0xFF1C1722),
        onSurface = Color(0xFFFBF8FF),
        surfaceVariant = Color(0xFF292233),
        onSurfaceVariant = Color(0xFFD8D0E5),
        outline = Color(0xFF4A3F5C),
        outlineVariant = Color(0xFF2D253A),
        error = Color(0xFFF97066),
        onError = Color(0xFF1A0707),
    )

    AppThemeMode.MULBERRY -> lightColorScheme(
        primary = Color(0xFF4A154B),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFF5ECF5),
        onPrimaryContainer = Color(0xFF310B32),
        secondary = Color(0xFF611F69),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF6F2F6),
        onSecondaryContainer = Color(0xFF4A154B),
        tertiary = Color(0xFF7D2E85),
        background = Color(0xFFFAF8FA),
        onBackground = Color(0xFF1D1C1D),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1D1C1D),
        surfaceVariant = Color(0xFFF6F2F6),
        onSurfaceVariant = Color(0xFF474247),
        outline = Color(0xFFCBAACE),
        outlineVariant = Color(0xFFECE3ED),
        error = Color(0xFFB42318),
        onError = Color(0xFFFFFFFF),
    )
}
