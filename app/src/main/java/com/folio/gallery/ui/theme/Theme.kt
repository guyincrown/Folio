package com.folio.gallery.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.folio.gallery.R
import com.folio.gallery.data.prefs.AppSettings

class Accent(val name: String, val dark: Color, val light: Color)
val Accents = listOf(
    Accent("Cobalt", Color(0xFF8FB4FF), Color(0xFF315FCB)),
    Accent("Moss", Color(0xFF9BD67A), Color(0xFF3F7D26)),
    Accent("Amber", Color(0xFFF2B35C), Color(0xFFA8620A)),
    Accent("Coral", Color(0xFFFF8A78), Color(0xFFC0432F)),
    Accent("Violet", Color(0xFFB79CFF), Color(0xFF6A47D6)),
    Accent("Teal", Color(0xFF5FD3C4), Color(0xFF0E7C70)),
)

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val LocalSettings = staticCompositionLocalOf { AppSettings() }
val LocalMessage = staticCompositionLocalOf<(String) -> Unit> { {} }
val LocalIsDark = staticCompositionLocalOf { true }

private val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(13.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)
private val FolioType = Typography(
    displayLarge = TextStyle(fontFamily = Inter, fontSize = 57.sp, lineHeight = 64.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    displayMedium = TextStyle(fontFamily = Inter, fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    displaySmall = TextStyle(fontFamily = Inter, fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    headlineLarge = TextStyle(fontFamily = Inter, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    headlineMedium = TextStyle(fontFamily = Inter, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    headlineSmall = TextStyle(fontFamily = Inter, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    titleLarge = TextStyle(fontFamily = Inter, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    titleMedium = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    titleSmall = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    bodyLarge = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.05).em),
    bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.05).em),
    bodySmall = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.05).em),
    labelLarge = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    labelMedium = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
    labelSmall = TextStyle(fontFamily = Inter, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em),
)

@Composable
fun FolioTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) { 0 -> isSystemInDarkTheme(); 2 -> false; else -> true }
    val accent = Accents[settings.accent.coerceIn(0, Accents.lastIndex)]
    val scheme = if (dark) darkColorScheme(
        primary = accent.dark, onPrimary = Color.Black,
        primaryContainer = Color(0xFF333333), onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFFB0B0B0), onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFF2C2C2C), onSecondaryContainer = Color.White,
        background = Color(0xFF000000), onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF000000), onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF1A1A1A), onSurfaceVariant = Color(0xFFB0B0B0),
        surfaceContainer = Color(0xFF111111), surfaceContainerHigh = Color(0xFF1A1A1A),
        surfaceContainerHighest = Color(0xFF262626), surfaceContainerLow = Color(0xFF0D0D0D),
        surfaceContainerLowest = Color(0xFF050505), outline = Color(0xFF404040), outlineVariant = Color(0xFF292929),
        error = Color(0xFFFF7A70),
    ) else lightColorScheme(
        primary = accent.light, onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E0E0), onPrimaryContainer = Color.Black,
        secondary = Color(0xFF333333), onSecondary = Color.White,
        secondaryContainer = Color(0xFFCCCCCC), onSecondaryContainer = Color.Black,
        background = Color.White, onBackground = Color.Black,
        surface = Color.White, onSurface = Color.Black,
        surfaceVariant = Color(0xFFF0F0F0), onSurfaceVariant = Color(0xFF555555),
        surfaceContainer = Color(0xFFF7F7F7), surfaceContainerHigh = Color(0xFFEFEFEF),
        surfaceContainerHighest = Color(0xFFE5E5E5), surfaceContainerLow = Color(0xFFFAFAFA),
        surfaceContainerLowest = Color.White, outline = Color(0xFFBDBDBD), outlineVariant = Color(0xFFDEDEDE),
        error = Color(0xFFB3261E),
    )
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.BLACK
    }
    CompositionLocalProvider(LocalSettings provides settings, LocalIsDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = FolioType, shapes = FolioShapes, content = content)
    }
}
