package com.myhisab.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.myhisab.app.domain.model.ThemeMode

val EmeraldDeep = Color(0xFF176343)
val EmeraldPrimary = Color(0xFF1E7A52)
val EmeraldSoft = Color(0xFFE7F5EE)
val EmeraldTint = Color(0xFFF3FAF6)
val EmeraldBorder = Color(0xFFD5E6DC)
val ExpenseRed = Color(0xFFC62828)
val ExpenseRedBg = Color(0xFFFDECEC)
val DebtAmber = Color(0xFFB45309)
val DebtAmberBg = Color(0xFFFEF3C7)
val TransferBlue = Color(0xFF1565C0)

private val HisabLightColors = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = Color(0xFF0B3B26),
    secondary = Color(0xFF287C5B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF1E7),
    onSecondaryContainer = Color(0xFF103827),
    tertiary = Color(0xFF0F766E),
    background = Color(0xFFF6FAF7),
    onBackground = Color(0xFF121C16),
    surface = Color.White,
    onSurface = Color(0xFF121C16),
    surfaceVariant = Color(0xFFEBF3EE),
    onSurfaceVariant = Color(0xFF4C5F54),
    outline = Color(0xFFC5D8CD),
    error = ExpenseRed
)

private val HisabDarkColors = darkColorScheme(
    primary = Color(0xFF6CD4A0),
    onPrimary = Color(0xFF073822),
    primaryContainer = Color(0xFF164A32),
    onPrimaryContainer = Color(0xFFB9F2D4),
    secondary = Color(0xFF81C7A4),
    onSecondary = Color(0xFF0B3321),
    secondaryContainer = Color(0xFF1E3B2D),
    onSecondaryContainer = Color(0xFFCBEBD9),
    background = Color(0xFF0D1410),
    onBackground = Color(0xFFE5EFE9),
    surface = Color(0xFF141E18),
    onSurface = Color(0xFFE5EFE9),
    surfaceVariant = Color(0xFF1F2D25),
    onSurfaceVariant = Color(0xFF9EB3A7),
    outline = Color(0xFF33493C),
    error = Color(0xFFF28B82)
)

private val HisabTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun MyHisabTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (isDark) HisabDarkColors else HisabLightColors,
        typography = HisabTypography,
        content = content
    )
}
