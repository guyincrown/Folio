package com.folio.gallery.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.folio.gallery.data.prefs.AppSettings

class Accent(val name: String, val dark: Color, val light: Color)

val Accents = listOf(
    Accent("Cobalt", Color(0xFF7C9BFF), Color(0xFF2F55D4)),
    Accent("Moss", Color(0xFF9BD67A), Color(0xFF3F7D26)),
    Accent("Amber", Color(0xFFF2B35C), Color(0xFFA8620A)),
    Accent("Coral", Color(0xFFFF8A78), Color(0xFFC0432F)),
    Accent("Violet", Color(0xFFB79CFF), Color(0xFF6A47D6)),
    Accent("Teal", Color(0xFF5FD3C4), Color(0xFF0E7C70)),
)

val LocalSettings = staticCompositionLocalOf { AppSettings() }
val LocalMessage = staticCompositionLocalOf<(String) -> Unit> { {} }
val LocalIsDark = staticCompositionLocalOf { true }

private val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val FolioType = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
)

@Composable
fun FolioTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        0 -> isSystemInDarkTheme()
        2 -> false
        else -> true
    }
    val accent = Accents[settings.accent.coerceIn(0, Accents.lastIndex)]
    val scheme = if (dark) darkColorScheme(
        primary = accent.dark, onPrimary = Color(0xFF0D0E11),
        primaryContainer = accent.dark.copy(alpha = 0.18f), onPrimaryContainer = accent.dark,
        background = Color(0xFF0D0E11), onBackground = Color(0xFFE9EAEC),
        surface = Color(0xFF0D0E11), onSurface = Color(0xFFE9EAEC),
        surfaceVariant = Color(0xFF1B1E23), onSurfaceVariant = Color(0xFF9AA0AB),
        surfaceContainer = Color(0xFF15171B), surfaceContainerHigh = Color(0xFF1B1E23), surfaceContainerHighest = Color(0xFF23262C),
        surfaceContainerLow = Color(0xFF111316), surfaceContainerLowest = Color(0xFF0A0B0D),
        outline = Color(0xFF3A3E46), outlineVariant = Color(0xFF262A30),
        error = Color(0xFFFF7A70),
    ) else lightColorScheme(
        primary = accent.light, onPrimary = Color.White,
        primaryContainer = accent.light.copy(alpha = 0.12f), onPrimaryContainer = accent.light,
        background = Color(0xFFF6F6F3), onBackground = Color(0xFF16171A),
        surface = Color(0xFFF6F6F3), onSurface = Color(0xFF16171A),
        surfaceVariant = Color(0xFFECECE8), onSurfaceVariant = Color(0xFF626670),
        surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFEFEFEB), surfaceContainerHighest = Color(0xFFE6E6E1),
        surfaceContainerLow = Color(0xFFFAFAF8), surfaceContainerLowest = Color(0xFFFFFFFF),
        outline = Color(0xFFBDBEB8), outlineVariant = Color(0xFFDEDED9),
        error = Color(0xFFB3261E),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalSettings provides settings, LocalIsDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = FolioType, shapes = FolioShapes, content = content)
    }
}
