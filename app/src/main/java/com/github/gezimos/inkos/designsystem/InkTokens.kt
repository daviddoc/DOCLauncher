package com.github.gezimos.inkos.designsystem

import android.content.Context
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Self-contained Ink Design System tokens.
 *
 * Portable across any Android / Jetpack Compose project:
 * zero dependencies on app-specific Prefs, ViewModels, or R resources.
 */
object InkPalette {
    val PureBlack = Color(0xFF000000)
    val PureWhite = Color(0xFFFFFFFF)
    val ErrorLight = Color(0xFFB00020)
    val ErrorDark = Color(0xFFCF6679)
}

/**
 * Two-color high-contrast ink & paper palette with derived alpha levels.
 */
@Immutable
data class InkColors(
    val ink: Color = InkPalette.PureBlack,
    val paper: Color = InkPalette.PureWhite,
    val error: Color = InkPalette.ErrorLight,
    val isDark: Boolean = false
) {
    /** Secondary readable body/label ink. */
    val inkSecondary: Color get() = ink.copy(alpha = 0.78f)

    /** Muted metadata, hints, timestamps, and subtle icons. */
    val inkMuted: Color get() = ink.copy(alpha = 0.58f)

    /** Disabled text & control tint. */
    val inkDisabled: Color get() = ink.copy(alpha = 0.40f)

    /** Hairline dividers and subtle card borders. */
    val hairline: Color get() = ink.copy(alpha = 0.24f)

    /** Medium borders for cards, chips, and inputs. */
    val border: Color get() = ink.copy(alpha = 0.45f)

    /** High-contrast borders for active/focused elements and primary outlines. */
    val borderStrong: Color get() = ink

    companion object {
        val Light = InkColors(
            ink = InkPalette.PureBlack,
            paper = InkPalette.PureWhite,
            error = InkPalette.ErrorLight,
            isDark = false
        )

        val Dark = InkColors(
            ink = InkPalette.PureWhite,
            paper = InkPalette.PureBlack,
            error = InkPalette.ErrorDark,
            isDark = true
        )
    }
}

/**
 * Global corner geometry matching InkOS island/button shape modes.
 */
enum class InkShapeStyle {
    /** Fully rounded pills and circles. */
    PILL,
    /** Crisp rounded rectangles (8.dp / 12.dp). */
    ROUNDED,
    /** Sharp editorial 0.dp corners. */
    SQUARE
}

@Immutable
data class InkShapes(
    val style: InkShapeStyle = InkShapeStyle.ROUNDED
) {
    fun container(roundedRadius: Dp = 12.dp, pillRadius: Dp = 20.dp): RoundedCornerShape =
        when (style) {
            InkShapeStyle.PILL -> RoundedCornerShape(pillRadius)
            InkShapeStyle.ROUNDED -> RoundedCornerShape(roundedRadius)
            InkShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
        }

    fun control(roundedRadius: Dp = 8.dp, pillRadius: Dp = 50.dp): RoundedCornerShape =
        when (style) {
            InkShapeStyle.PILL -> RoundedCornerShape(pillRadius)
            InkShapeStyle.ROUNDED -> RoundedCornerShape(roundedRadius)
            InkShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
        }

    fun badge(roundedRadius: Dp = 4.dp): RoundedCornerShape =
        when (style) {
            InkShapeStyle.PILL -> RoundedCornerShape(50.dp)
            InkShapeStyle.ROUNDED -> RoundedCornerShape(roundedRadius)
            InkShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
        }

    fun iconFrame(roundedRadius: Dp = 8.dp): Shape =
        when (style) {
            InkShapeStyle.PILL -> CircleShape
            InkShapeStyle.ROUNDED -> RoundedCornerShape(roundedRadius)
            InkShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
        }

    fun highlightCornerRadius(heightPx: Float, density: Density, roundedRadius: Dp = 8.dp): CornerRadius =
        when (style) {
            InkShapeStyle.PILL -> CornerRadius(heightPx / 2f, heightPx / 2f)
            InkShapeStyle.ROUNDED -> {
                val r = with(density) { roundedRadius.toPx() }
                CornerRadius(r, r)
            }
            InkShapeStyle.SQUARE -> CornerRadius(0f, 0f)
        }
}

/**
 * Responsive screen scale factors matching InkOS width breakpoints.
 */
enum class InkScaleMode(val scale: Float) {
    AUTO(0f),
    TINY(0.65f),
    SMALL(0.75f),
    MEDIUM(0.85f),
    NORMAL(0.92f),
    BIG(1.0f),
    LARGE(1.08f),
    EXTRA_LARGE(1.16f);

    companion object {
        fun detectForWidthDp(widthDp: Int): InkScaleMode = when {
            widthDp < 250 -> TINY
            widthDp < 300 -> SMALL
            widthDp < 360 -> MEDIUM
            widthDp < 400 -> NORMAL
            widthDp < 600 -> BIG
            widthDp < 800 -> LARGE
            else -> EXTRA_LARGE
        }

        fun detect(context: Context): InkScaleMode =
            detectForWidthDp(context.resources.configuration.screenWidthDp)
    }
}

@Composable
fun rememberInkScreenScale(mode: InkScaleMode = InkScaleMode.AUTO): Float {
    if (mode != InkScaleMode.AUTO) return mode.scale
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp) { InkScaleMode.detectForWidthDp(widthDp).scale }
}

fun Dp.inkScaled(scale: Float): Dp = (this.value * scale).dp

fun TextUnit.inkScaled(scale: Float): TextUnit = (this.value * scale).sp

/**
 * 8.dp grid spacing & stroke tokens adapted by screen scale.
 */
@Immutable
data class InkSpacing(
    val scale: Float = 1f
) {
    val xxs: Dp get() = 4.dp.inkScaled(scale)
    val xs: Dp get() = 8.dp.inkScaled(scale)
    val sm: Dp get() = 12.dp.inkScaled(scale)
    val md: Dp get() = 16.dp.inkScaled(scale)
    val lg: Dp get() = 24.dp.inkScaled(scale)
    val xl: Dp get() = 32.dp.inkScaled(scale)

    /** Standard screen horizontal margin matching InkOS settings & content pages. */
    val screenHorizontal: Dp get() = 24.dp.inkScaled(scale)

    /** Minimum accessible interactive touch target. */
    val minTouchTarget: Dp get() = 48.dp

    val strokeHairline: Dp get() = 0.75.dp
    val strokeDefault: Dp get() = 1.dp
    val strokeStrong: Dp get() = 1.5.dp
    val strokeAccentBar: Dp get() = 2.dp
}

/**
 * Editorial monochrome typographic scale.
 */
@Immutable
data class InkTypography(
    val display: TextStyle,
    val pageTitle: TextStyle,
    val sectionHeader: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val subtitle: TextStyle,
    val caption: TextStyle,
    val badge: TextStyle,
    val button: TextStyle,
    val buttonDisabled: TextStyle
) {
    companion object {
        fun create(
            inkColor: Color,
            fontFamily: FontFamily = FontFamily.Default,
            baseSizeSp: Float = 18f,
            scale: Float = 1f
        ): InkTypography {
            val itemSp = (baseSizeSp * scale).coerceIn(13f, 28f)
            val sectionSp = (itemSp * 0.76f).coerceIn(11f, 20f)
            val subtitleSp = (itemSp * 0.72f).coerceIn(11f, 18f)
            val captionSp = (itemSp * 0.66f).coerceIn(10f, 16f)
            val badgeSp = (itemSp * 0.62f).coerceIn(9.5f, 14f)
            val displaySp = (itemSp * 1.9f).coerceIn(26f, 52f)

            return InkTypography(
                display = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = displaySp.sp,
                    lineHeight = (displaySp * 1.15f).sp,
                    color = inkColor
                ),
                pageTitle = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (itemSp * 0.85f).sp,
                    letterSpacing = 1.sp,
                    color = inkColor
                ),
                sectionHeader = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = sectionSp.sp,
                    letterSpacing = 0.8.sp,
                    color = inkColor
                ),
                title = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = itemSp.sp,
                    lineHeight = (itemSp * 1.28f).sp,
                    color = inkColor
                ),
                body = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = (itemSp * 0.92f).sp,
                    lineHeight = (itemSp * 1.35f).sp,
                    color = inkColor
                ),
                subtitle = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = subtitleSp.sp,
                    lineHeight = (subtitleSp * 1.3f).sp,
                    color = inkColor.copy(alpha = 0.72f)
                ),
                caption = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = captionSp.sp,
                    color = inkColor.copy(alpha = 0.62f)
                ),
                badge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = badgeSp.sp,
                    letterSpacing = 0.8.sp,
                    color = inkColor
                ),
                button = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (itemSp * 0.88f).sp,
                    letterSpacing = 0.4.sp,
                    color = inkColor
                ),
                buttonDisabled = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (itemSp * 0.88f).sp,
                    letterSpacing = 0.4.sp,
                    color = inkColor.copy(alpha = 0.4f)
                )
            )
        }
    }
}
