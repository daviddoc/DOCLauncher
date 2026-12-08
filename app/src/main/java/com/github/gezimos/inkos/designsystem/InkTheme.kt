package com.github.gezimos.inkos.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

val LocalInkColors = staticCompositionLocalOf { InkColors.Light }
val LocalInkTypography = staticCompositionLocalOf { InkTypography.create(InkColors.Light.ink) }
val LocalInkShapes = staticCompositionLocalOf { InkShapes() }
val LocalInkSpacing = staticCompositionLocalOf { InkSpacing() }
val LocalInkScreenScale = staticCompositionLocalOf { 1f }

/**
 * Accessor for all Ink Design System tokens inside [InkDesignTheme].
 *
 * Example:
 * ```kotlin
 * InkDesignTheme {
 *     Text("Hello", style = InkTheme.typography.title, color = InkTheme.colors.ink)
 * }
 * ```
 */
object InkTheme {
    val colors: InkColors
        @Composable
        @ReadOnlyComposable
        get() = LocalInkColors.current

    val typography: InkTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalInkTypography.current

    val shapes: InkShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalInkShapes.current

    val spacing: InkSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalInkSpacing.current

    val screenScale: Float
        @Composable
        @ReadOnlyComposable
        get() = LocalInkScreenScale.current
}

/**
 * Portable Material 3 + Ink Design System wrapper.
 *
 * Automatically maps the monochrome ink/paper palette, typography, and shapes
 * into Material 3 so standard M3 components AND custom Ink components share
 * the exact same high-contrast visual language.
 */
@Composable
fun InkDesignTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    customInkColor: Color? = null,
    customPaperColor: Color? = null,
    fontFamily: FontFamily = FontFamily.Default,
    baseFontSizeSp: Float = 18f,
    shapeStyle: InkShapeStyle = InkShapeStyle.ROUNDED,
    scaleMode: InkScaleMode = InkScaleMode.AUTO,
    content: @Composable () -> Unit
) {
    val screenScale = rememberInkScreenScale(scaleMode)
    val inkColors = remember(darkTheme, customInkColor, customPaperColor) {
        val base = if (darkTheme) InkColors.Dark else InkColors.Light
        base.copy(
            ink = customInkColor ?: base.ink,
            paper = customPaperColor ?: base.paper
        )
    }
    val inkTypography = remember(inkColors.ink, fontFamily, baseFontSizeSp, screenScale) {
        InkTypography.create(
            inkColor = inkColors.ink,
            fontFamily = fontFamily,
            baseSizeSp = baseFontSizeSp,
            scale = screenScale
        )
    }
    val inkShapes = remember(shapeStyle) { InkShapes(style = shapeStyle) }
    val inkSpacing = remember(screenScale) { InkSpacing(scale = screenScale) }

    val materialColorScheme = remember(inkColors) {
        inkColors.toMaterialColorScheme()
    }
    val materialTypography = remember(inkTypography) {
        Typography(
            displayLarge = inkTypography.display,
            headlineMedium = inkTypography.pageTitle,
            titleMedium = inkTypography.title,
            titleSmall = inkTypography.sectionHeader,
            bodyLarge = inkTypography.body,
            bodyMedium = inkTypography.subtitle,
            labelLarge = inkTypography.button,
            labelSmall = inkTypography.caption
        )
    }
    val materialShapes = remember(inkShapes) {
        Shapes(
            small = inkShapes.badge(),
            medium = inkShapes.control(roundedRadius = 8.dp),
            large = inkShapes.container(roundedRadius = 12.dp)
        )
    }

    CompositionLocalProvider(
        LocalInkColors provides inkColors,
        LocalInkTypography provides inkTypography,
        LocalInkShapes provides inkShapes,
        LocalInkSpacing provides inkSpacing,
        LocalInkScreenScale provides screenScale
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = materialTypography,
            shapes = materialShapes,
            content = content
        )
    }
}

private fun InkColors.toMaterialColorScheme(): ColorScheme {
    return if (isDark) {
        darkColorScheme(
            primary = ink,
            onPrimary = paper,
            primaryContainer = paper,
            onPrimaryContainer = ink,
            secondary = ink,
            onSecondary = paper,
            secondaryContainer = paper,
            onSecondaryContainer = ink,
            tertiary = ink,
            onTertiary = paper,
            tertiaryContainer = paper,
            onTertiaryContainer = ink,
            error = error,
            onError = paper,
            errorContainer = paper,
            onErrorContainer = error,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = paper,
            onSurfaceVariant = ink,
            outline = ink,
            outlineVariant = ink.copy(alpha = 0.45f),
            scrim = paper.copy(alpha = 0.9f),
            inverseSurface = ink,
            inverseOnSurface = paper,
            inversePrimary = paper,
            surfaceTint = Color.Transparent
        )
    } else {
        lightColorScheme(
            primary = ink,
            onPrimary = paper,
            primaryContainer = paper,
            onPrimaryContainer = ink,
            secondary = ink,
            onSecondary = paper,
            secondaryContainer = paper,
            onSecondaryContainer = ink,
            tertiary = ink,
            onTertiary = paper,
            tertiaryContainer = paper,
            onTertiaryContainer = ink,
            error = error,
            onError = paper,
            errorContainer = paper,
            onErrorContainer = error,
            background = paper,
            onBackground = ink,
            surface = paper,
            onSurface = ink,
            surfaceVariant = paper,
            onSurfaceVariant = ink,
            outline = ink,
            outlineVariant = ink.copy(alpha = 0.45f),
            scrim = paper.copy(alpha = 0.9f),
            inverseSurface = ink,
            inverseOnSurface = paper,
            inversePrimary = paper,
            surfaceTint = Color.Transparent
        )
    }
}
