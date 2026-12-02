package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * Curvature-continuous G2 Squircle shape (Apple-style continuous corner smoothing)
 * where straight edges transition gradually into curved corners with zero sudden
 * curvature jumps.
 */
@Immutable
data class G2SquircleShape(
    val cornerRadius: Dp,
    val smoothing: Float = 0.6f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Generic(Path())

        val rPx = with(density) { cornerRadius.toPx() }.coerceAtLeast(0f)
        if (rPx <= 0.5f) {
            return Outline.Generic(Path().apply {
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            })
        }

        val maxR = min(w, h) * 0.5f
        val r = min(rPx, maxR)
        // G2 transition distance along the edge extends past r via smoothing factor
        val p = min(r * (1f + smoothing.coerceIn(0f, 0.85f)), maxR)
        val c1 = p * 0.55f
        val c2 = r * 0.42f
        val mid = r * 0.2929f // (1 - cos(45°)) * r

        val path = Path().apply {
            // Top edge start
            moveTo(p, 0f)
            lineTo(w - p, 0f)

            // Top-Right G2 corner
            cubicTo(w - c1, 0f, w - r + c2 * 0.45f, mid * 0.18f, w - mid, mid)
            cubicTo(w - mid * 0.18f, r - c2 * 0.45f, w, c1, w, p)

            // Right edge
            lineTo(w, h - p)

            // Bottom-Right G2 corner
            cubicTo(w, h - c1, w - mid * 0.18f, h - r + c2 * 0.45f, w - mid, h - mid)
            cubicTo(w - r + c2 * 0.45f, h - mid * 0.18f, w - c1, h, w - p, h)

            // Bottom edge
            lineTo(p, h)

            // Bottom-Left G2 corner
            cubicTo(c1, h, r - c2 * 0.45f, h - mid * 0.18f, mid, h - mid)
            cubicTo(mid * 0.18f, h - r + c2 * 0.45f, 0f, h - c1, 0f, h - p)

            // Left edge
            lineTo(0f, p)

            // Top-Left G2 corner
            cubicTo(0f, c1, mid * 0.18f, r - c2 * 0.45f, mid, mid)
            cubicTo(r - c2 * 0.45f, mid * 0.18f, c1, 0f, p, 0f)

            close()
        }
        return Outline.Generic(path)
    }
}

fun g2Squircle(radius: Dp = 20.dp): Shape = G2SquircleShape(radius)

@Immutable
data class NocturneExtendedColors(
    val isOled: Boolean,
    val canvas: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val hairlineBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val emerald: Color,
    val cyan: Color,
    val rose: Color,
    val seekTrackInactive: Color,
    val seekTrackBuffered: Color,
    val miniPlayerBg: Color,
    val navBarBg: Color
)

private val StudioExtendedColors = NocturneExtendedColors(
    isOled = false,
    canvas = StudioBackground,
    cardSurface = StudioSurfaceContainer,
    elevatedSurface = StudioSurfaceHigh,
    hairlineBorder = StudioBorder,
    textPrimary = StudioTextPrimary,
    textSecondary = StudioTextSecondary,
    textMuted = StudioTextMuted,
    accent = NocturneViolet,
    accentSoft = NocturneViolet.copy(alpha = 0.16f),
    emerald = NocturneEmerald,
    cyan = NocturneCyan,
    rose = NocturneRose,
    seekTrackInactive = Color(0xFF2D3348),
    seekTrackBuffered = Color(0xFF434C6B),
    miniPlayerBg = Color(0xFF191D2B),
    navBarBg = Color(0xFF10131C)
)

private val OledExtendedColors = NocturneExtendedColors(
    isOled = true,
    canvas = OledBackground,
    cardSurface = OledSurfaceContainer,
    elevatedSurface = OledSurfaceHigh,
    hairlineBorder = OledBorder,
    textPrimary = OledTextPrimary,
    textSecondary = OledTextSecondary,
    textMuted = OledTextMuted,
    accent = NocturneVioletBright,
    accentSoft = NocturneVioletBright.copy(alpha = 0.18f),
    emerald = NocturneEmerald,
    cyan = NocturneCyan,
    rose = NocturneRose,
    seekTrackInactive = Color(0xFF22222B),
    seekTrackBuffered = Color(0xFF393948),
    miniPlayerBg = Color(0xFF07070A),
    navBarBg = Color(0xFF000000)
)

val LocalNocturneColors = staticCompositionLocalOf { StudioExtendedColors }

private val StudioColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF232836),
    onPrimaryContainer = Color.White,
    secondary = NocturneEmerald,
    onSecondary = Color(0xFF032116),
    secondaryContainer = Color(0xFF0F382B),
    onSecondaryContainer = Color(0xFFA9F9D6),
    tertiary = NocturneCyan,
    onTertiary = Color(0xFF002026),
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceContainer,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioBackground,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceContainer,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.5f),
    error = NocturneRose
)

private val OledColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF16161C),
    onPrimaryContainer = Color.White,
    secondary = NocturneEmerald,
    onSecondary = Color(0xFF001C12),
    secondaryContainer = Color(0xFF08241B),
    onSecondaryContainer = Color(0xFFB5FCE0),
    tertiary = NocturneCyan,
    onTertiary = Color(0xFF001A20),
    background = OledBackground,
    onBackground = OledTextPrimary,
    surface = OledSurface,
    onSurface = OledTextPrimary,
    surfaceVariant = OledSurfaceContainer,
    onSurfaceVariant = OledTextSecondary,
    surfaceContainerLowest = OledBackground,
    surfaceContainerLow = OledBackground,
    surfaceContainer = OledSurfaceContainer,
    surfaceContainerHigh = OledSurfaceHigh,
    outline = OledBorder,
    outlineVariant = OledBorder,
    error = NocturneRose
)

val NocturneShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NocturneTheme(
    themeMode: NocturneThemeMode = NocturneThemeMode.STUDIO_DARK,
    content: @Composable () -> Unit
) {
    val isOled = themeMode == NocturneThemeMode.OLED_BLACK
    val colorScheme = if (isOled) OledColorScheme else StudioColorScheme
    val extendedColors = if (isOled) OledExtendedColors else StudioExtendedColors

    CompositionLocalProvider(LocalNocturneColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NocturneShapes,
            content = content
        )
    }
}
