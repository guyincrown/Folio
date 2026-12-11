package com.folio.gallery.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.folio.gallery.R
import com.folio.gallery.data.prefs.AppSettings

/**
 * Folio's design language follows Mochy-Music's own source (ui/theme/Theme.kt, Type.kt, SearchDesign.kt,
 * FrostedGlass.kt): a pure black canvas, neutral greys instead of tinted surfaces, Inter SemiBold at -0.05em for
 * every role, 20-28dp rounded cards, a floating 64dp stadium navigation bar and spring-driven press feedback.
 */
class Accent(val name: String, val dark: Color, val light: Color)

val Accents = listOf(
    Accent("Mono", Color(0xFFE0E0E0), Color(0xFF111111)),   // Mochy's own neutral primary
    Accent("Cobalt", Color(0xFF8FB4FF), Color(0xFF315FCB)),
    Accent("Moss", Color(0xFF9BD67A), Color(0xFF3F7D26)),
    Accent("Amber", Color(0xFFF2B35C), Color(0xFFA8620A)),
    Accent("Coral", Color(0xFFFF8A78), Color(0xFFC0432F)),
    Accent("Violet", Color(0xFFB79CFF), Color(0xFF6A47D6)),
    Accent("Teal", Color(0xFF5FD3C4), Color(0xFF0E7C70)),
)

/** Inter, the exact files Mochy-Music bundles (res/font), Light through ExtraBold. */
val Inter = FontFamily(
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

val LocalSettings = staticCompositionLocalOf { AppSettings() }
val LocalMessage = staticCompositionLocalOf<(String) -> Unit> { {} }
val LocalIsDark = staticCompositionLocalOf { true }

/** Surface roles that Material's scheme does not name, taken from Mochy's SearchColors / GlassKit. */
@Immutable
data class FolioColors(
    val field: Color,        // search fields, settings cards
    val fieldFocused: Color,
    val tile: Color,         // thumbnail placeholders, album tiles
    val tileHigh: Color,     // nested pills inside cards
    val divider: Color,
    val muted: Color,
    val placeholder: Color,
    val chrome: Color,       // floating bars (nav, selection, viewer controls)
    val chromeOutline: Color,
    val chromeHighlight: Color,
    val scrim: Color,
)

private val DarkFolio = FolioColors(
    field = Color(0xFF141416), fieldFocused = Color(0xFF1E1E21), tile = Color(0xFF121214), tileHigh = Color(0xFF1C1C1F),
    divider = Color(0xFF232326), muted = Color(0xFF9A9AA0), placeholder = Color(0xFF77777D),
    chrome = Color(0xF2131313), chromeOutline = Color.White.copy(alpha = 0.06f), chromeHighlight = Color.White.copy(alpha = 0.10f),
    scrim = Color.Black.copy(alpha = 0.55f),
)
private val LightFolio = FolioColors(
    field = Color(0xFFF1F1F3), fieldFocused = Color(0xFFE8E8EB), tile = Color(0xFFEDEDEF), tileHigh = Color(0xFFE3E3E6),
    divider = Color(0xFFE2E2E5), muted = Color(0xFF66666C), placeholder = Color(0xFF8E8E94),
    chrome = Color(0xF2FAFAFA), chromeOutline = Color.Black.copy(alpha = 0.07f), chromeHighlight = Color.Black.copy(alpha = 0.07f),
    scrim = Color.Black.copy(alpha = 0.40f),
)
val LocalFolioColors = staticCompositionLocalOf { DarkFolio }

object Folio {
    val colors: FolioColors @Composable @ReadOnlyComposable get() = LocalFolioColors.current
}

/** Corner radii used across screens (Mochy: 16 nav tiles, 20 settings cards, 22 pills, 28 grouped cards). */
object FolioShape {
    val tile = RoundedCornerShape(12.dp)
    val card = RoundedCornerShape(20.dp)
    val cardLarge = RoundedCornerShape(28.dp)
    val pill = RoundedCornerShape(50)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

private val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val Spacing = (-0.05).em
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = Spacing)

/** Mochy's appTypography(): SemiBold at -0.05em on every role, identical sizes and line heights. */
private val FolioType = Typography(
    displayLarge = style(57, 64), displayMedium = style(45, 52), displaySmall = style(36, 44),
    headlineLarge = style(32, 40), headlineMedium = style(28, 36), headlineSmall = style(24, 32),
    titleLarge = style(22, 28), titleMedium = style(16, 24), titleSmall = style(14, 20),
    bodyLarge = style(16, 24), bodyMedium = style(14, 20), bodySmall = style(12, 16),
    labelLarge = style(14, 20), labelMedium = style(12, 16), labelSmall = style(11, 16),
)

@Composable
private fun animate(target: Color, spec: AnimationSpec<Color>): Color = animateColorAsState(target, spec, label = "theme").value

/** Animates every role so switching dark/light or accent crossfades instead of flashing. */
@Composable
private fun ColorScheme.animated(enabled: Boolean): ColorScheme {
    if (!enabled) return this
    val s = tween<Color>(380)
    return copy(
        primary = animate(primary, s), onPrimary = animate(onPrimary, s),
        primaryContainer = animate(primaryContainer, s), onPrimaryContainer = animate(onPrimaryContainer, s),
        secondaryContainer = animate(secondaryContainer, s), onSecondaryContainer = animate(onSecondaryContainer, s),
        background = animate(background, s), onBackground = animate(onBackground, s),
        surface = animate(surface, s), onSurface = animate(onSurface, s),
        surfaceVariant = animate(surfaceVariant, s), onSurfaceVariant = animate(onSurfaceVariant, s),
        surfaceContainer = animate(surfaceContainer, s), surfaceContainerHigh = animate(surfaceContainerHigh, s),
        surfaceContainerHighest = animate(surfaceContainerHighest, s), surfaceContainerLow = animate(surfaceContainerLow, s),
        outline = animate(outline, s), outlineVariant = animate(outlineVariant, s),
    )
}

@Composable
fun FolioTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) { 0 -> isSystemInDarkTheme(); 2 -> false; else -> true }
    val accent = Accents[settings.accent.coerceIn(0, Accents.lastIndex)]
    val target = if (dark) darkColorScheme(
        primary = accent.dark, onPrimary = Color.Black,
        primaryContainer = Color(0xFF2A2A2D), onPrimaryContainer = Color.White,
        secondary = Color(0xFFB0B0B0), onSecondary = Color.Black,
        secondaryContainer = Color(0xFF2C2C2C), onSecondaryContainer = Color.White,
        background = Color.Black, onBackground = Color.White,
        surface = Color.Black, onSurface = Color.White,
        surfaceVariant = Color(0xFF1A1A1A), onSurfaceVariant = Color(0xFF9A9AA0),
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0E0E10),
        surfaceContainer = Color(0xFF141416), surfaceContainerHigh = Color(0xFF1C1C1F),
        surfaceContainerHighest = Color(0xFF26262A),
        outline = Color(0xFF3A3A3E), outlineVariant = Color(0xFF232326),
        surfaceTint = Color.Black, error = Color(0xFFFF7A70),
    ) else lightColorScheme(
        primary = accent.light, onPrimary = Color.White,
        primaryContainer = Color(0xFFE4E4E7), onPrimaryContainer = Color.Black,
        secondary = Color(0xFF333333), onSecondary = Color.White,
        secondaryContainer = Color(0xFFDADADD), onSecondaryContainer = Color.Black,
        background = Color.White, onBackground = Color.Black,
        surface = Color.White, onSurface = Color.Black,
        surfaceVariant = Color(0xFFF0F0F0), onSurfaceVariant = Color(0xFF66666C),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F7F8),
        surfaceContainer = Color(0xFFF1F1F3), surfaceContainerHigh = Color(0xFFEAEAED),
        surfaceContainerHighest = Color(0xFFE0E0E3),
        outline = Color(0xFFBDBDC2), outlineVariant = Color(0xFFE2E2E5),
        surfaceTint = Color.White, error = Color(0xFFB3261E),
    )
    val scheme = target.animated(settings.animations)
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    CompositionLocalProvider(
        LocalSettings provides settings,
        LocalIsDark provides dark,
        LocalFolioColors provides if (dark) DarkFolio else LightFolio,
    ) {
        MaterialTheme(colorScheme = scheme, typography = FolioType, shapes = FolioShapes) {
            ProvideTextStyle(FolioType.bodyLarge, content)
        }
    }
}
