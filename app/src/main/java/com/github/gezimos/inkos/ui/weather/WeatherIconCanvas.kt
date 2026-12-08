package com.github.gezimos.inkos.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.github.gezimos.inkos.data.weather.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Crisp monochrome vector weather glyph designed specifically for e-ink displays.
 * Zero gradients, zero shadows, uniform razor-sharp strokes in [inkColor].
 */
@Composable
fun WeatherConditionGlyph(
    condition: WeatherCondition,
    isDay: Boolean,
    inkColor: Color,
    backgroundColor: Color,
    contentDesc: String?,
    modifier: Modifier = Modifier
) {
    val semModifier = if (contentDesc != null) {
        modifier.semantics { contentDescription = contentDesc }
    } else {
        modifier
    }

    Canvas(modifier = semModifier) {
        val strokeW = (min(size.width, size.height) * 0.068f).coerceIn(1.8f, 5.5f)
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (condition) {
            WeatherCondition.CLEAR -> {
                if (isDay) drawSun(inkColor, stroke, center, size.minDimension * 0.22f, size.minDimension * 0.39f)
                else drawCrescentMoon(inkColor, backgroundColor, stroke, center, size.minDimension * 0.30f)
            }
            WeatherCondition.PARTLY_CLOUDY -> {
                val celestialCenter = Offset(size.width * 0.66f, size.height * 0.32f)
                if (isDay) {
                    drawSun(inkColor, stroke, celestialCenter, size.minDimension * 0.13f, size.minDimension * 0.23f)
                } else {
                    drawCrescentMoon(inkColor, backgroundColor, stroke, celestialCenter, size.minDimension * 0.17f)
                }
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.10f,
                    top = size.height * 0.38f,
                    width = size.width * 0.72f,
                    height = size.height * 0.42f
                )
            }
            WeatherCondition.OVERCAST -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.26f,
                    top = size.height * 0.20f,
                    width = size.width * 0.62f,
                    height = size.height * 0.34f
                )
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.10f,
                    top = size.height * 0.38f,
                    width = size.width * 0.76f,
                    height = size.height * 0.42f
                )
            }
            WeatherCondition.FOG -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.14f,
                    top = size.height * 0.16f,
                    width = size.width * 0.72f,
                    height = size.height * 0.38f
                )
                val y1 = size.height * 0.68f
                val y2 = size.height * 0.80f
                val y3 = size.height * 0.91f
                drawLine(inkColor, Offset(size.width * 0.16f, y1), Offset(size.width * 0.84f, y1), strokeW, StrokeCap.Round)
                drawLine(inkColor, Offset(size.width * 0.24f, y2), Offset(size.width * 0.76f, y2), strokeW, StrokeCap.Round)
                drawLine(inkColor, Offset(size.width * 0.18f, y3), Offset(size.width * 0.70f, y3), strokeW, StrokeCap.Round)
            }
            WeatherCondition.DRIZZLE -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.12f,
                    top = size.height * 0.14f,
                    width = size.width * 0.76f,
                    height = size.height * 0.42f
                )
                val xs = listOf(0.28f, 0.50f, 0.72f)
                xs.forEach { fx ->
                    val x = size.width * fx
                    drawLine(
                        color = inkColor,
                        start = Offset(x, size.height * 0.68f),
                        end = Offset(x - size.width * 0.05f, size.height * 0.80f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
            WeatherCondition.RAIN -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.12f,
                    top = size.height * 0.12f,
                    width = size.width * 0.76f,
                    height = size.height * 0.42f
                )
                val xs = listOf(0.26f, 0.44f, 0.62f, 0.78f)
                xs.forEachIndexed { idx, fx ->
                    val x = size.width * fx
                    val topY = if (idx % 2 == 0) size.height * 0.64f else size.height * 0.70f
                    val botY = if (idx % 2 == 0) size.height * 0.84f else size.height * 0.90f
                    drawLine(
                        color = inkColor,
                        start = Offset(x, topY),
                        end = Offset(x - size.width * 0.07f, botY),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
            WeatherCondition.SNOW -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.12f,
                    top = size.height * 0.12f,
                    width = size.width * 0.76f,
                    height = size.height * 0.42f
                )
                val centers = listOf(
                    Offset(size.width * 0.28f, size.height * 0.74f),
                    Offset(size.width * 0.50f, size.height * 0.82f),
                    Offset(size.width * 0.72f, size.height * 0.74f)
                )
                val r = size.minDimension * 0.07f
                centers.forEach { c ->
                    drawSnowflake(inkColor, strokeW * 0.85f, c, r)
                }
            }
            WeatherCondition.THUNDERSTORM -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.12f,
                    top = size.height * 0.12f,
                    width = size.width * 0.76f,
                    height = size.height * 0.40f
                )
                val bolt = Path().apply {
                    moveTo(size.width * 0.54f, size.height * 0.54f)
                    lineTo(size.width * 0.38f, size.height * 0.74f)
                    lineTo(size.width * 0.53f, size.height * 0.74f)
                    lineTo(size.width * 0.42f, size.height * 0.94f)
                }
                drawPath(bolt, color = inkColor, style = stroke)
            }
            WeatherCondition.UNKNOWN -> {
                drawCloud(
                    inkColor = inkColor,
                    fillColor = backgroundColor,
                    stroke = stroke,
                    left = size.width * 0.12f,
                    top = size.height * 0.28f,
                    width = size.width * 0.76f,
                    height = size.height * 0.44f
                )
            }
        }
    }
}

private fun DrawScope.drawSun(
    inkColor: Color,
    stroke: Stroke,
    c: Offset,
    coreRadius: Float,
    rayOuterRadius: Float
) {
    drawCircle(color = inkColor, radius = coreRadius, center = c, style = stroke)
    val rayInner = coreRadius + (rayOuterRadius - coreRadius) * 0.42f
    for (i in 0 until 8) {
        val rad = i * (PI / 4.0)
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        drawLine(
            color = inkColor,
            start = Offset(c.x + dx * rayInner, c.y + dy * rayInner),
            end = Offset(c.x + dx * rayOuterRadius, c.y + dy * rayOuterRadius),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCrescentMoon(
    inkColor: Color,
    backgroundColor: Color,
    stroke: Stroke,
    c: Offset,
    radius: Float
) {
    drawCircle(color = inkColor, radius = radius, center = c)
    drawCircle(
        color = backgroundColor,
        radius = radius * 0.82f,
        center = Offset(c.x + radius * 0.36f, c.y - radius * 0.18f)
    )
    drawCircle(color = inkColor, radius = radius, center = c, style = Stroke(width = stroke.width * 0.45f))
}

private fun DrawScope.drawCloud(
    inkColor: Color,
    fillColor: Color,
    stroke: Stroke,
    left: Float,
    top: Float,
    width: Float,
    height: Float
) {
    val bottom = top + height
    val right = left + width
    val path = Path().apply {
        moveTo(left + width * 0.22f, bottom)
        cubicTo(
            left + width * 0.02f, bottom,
            left, bottom - height * 0.48f,
            left + width * 0.20f, bottom - height * 0.56f
        )
        cubicTo(
            left + width * 0.22f, top + height * 0.05f,
            left + width * 0.58f, top - height * 0.05f,
            left + width * 0.66f, bottom - height * 0.62f
        )
        cubicTo(
            right + width * 0.02f, bottom - height * 0.60f,
            right + width * 0.02f, bottom,
            left + width * 0.78f, bottom
        )
        close()
    }
    drawPath(path = path, color = fillColor)
    drawPath(path = path, color = inkColor, style = stroke)
}

private fun DrawScope.drawSnowflake(color: Color, strokeWidth: Float, c: Offset, r: Float) {
    for (i in 0 until 3) {
        val rad = i * (PI / 3.0)
        val dx = cos(rad).toFloat() * r
        val dy = sin(rad).toFloat() * r
        drawLine(
            color = color,
            start = Offset(c.x - dx, c.y - dy),
            end = Offset(c.x + dx, c.y + dy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

/** Rotated monochrome wind direction arrow (points in wind travel direction). */
@Composable
fun WindDirectionArrow(
    degrees: Int,
    inkColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeW = (size.minDimension * 0.11f).coerceIn(1.5f, 3.2f)
        rotate(degrees = (degrees + 180).toFloat(), pivot = center) {
            val topY = size.height * 0.14f
            val botY = size.height * 0.86f
            val cx = size.width * 0.5f
            val headW = size.width * 0.28f
            val headY = size.height * 0.42f
            drawLine(inkColor, Offset(cx, botY), Offset(cx, topY), strokeW, StrokeCap.Round)
            drawLine(inkColor, Offset(cx, topY), Offset(cx - headW, headY), strokeW, StrokeCap.Round)
            drawLine(inkColor, Offset(cx, topY), Offset(cx + headW, headY), strokeW, StrokeCap.Round)
        }
    }
}

/** Monochrome Sun trajectory arc diagram (horizon line + semicircular arc + current sun marker). */
@Composable
fun SunArcDiagram(
    progress: Float?,
    inkColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val padX = size.width * 0.08f
        val horizonY = size.height * 0.82f
        val arcWidth = size.width - padX * 2f
        val arcHeight = (size.height * 0.68f) * 2f
        val topLeft = Offset(padX, horizonY - arcHeight / 2f)

        // Horizon baseline
        drawLine(
            color = inkColor.copy(alpha = 0.35f),
            start = Offset(0f, horizonY),
            end = Offset(size.width, horizonY),
            strokeWidth = 1.5f
        )

        // Full dashed daylight arc
        drawArc(
            color = inkColor.copy(alpha = 0.45f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcWidth, arcHeight),
            style = Stroke(
                width = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
        )

        if (size.width <= 0f || size.height <= 0f) return@Canvas
        if (progress != null && progress.isFinite()) {
            val clamped = progress.coerceIn(0f, 1f)
            // Solid elapsed daylight arc
            drawArc(
                color = inkColor,
                startAngle = 180f,
                sweepAngle = 180f * clamped,
                useCenter = false,
                topLeft = topLeft,
                size = Size(arcWidth, arcHeight),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )

            // Current sun position dot
            val angleRad = PI * (1.0 - clamped)
            val rx = arcWidth / 2f
            val ry = arcHeight / 2f
            val cx = padX + rx + (cos(angleRad) * rx).toFloat()
            val cy = horizonY - (sin(angleRad) * ry).toFloat()
            drawCircle(color = backgroundColor, radius = 8.5f, center = Offset(cx, cy))
            drawCircle(color = inkColor, radius = 5.5f, center = Offset(cx, cy))
            drawCircle(color = inkColor, radius = 8.5f, center = Offset(cx, cy), style = Stroke(width = 2f))
        }
    }
}

/** Monochrome Moon phase disc glyph. */
@Composable
fun MoonPhaseGlyph(
    phaseFraction: Double,
    inkColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val r = size.minDimension * 0.42f
        val c = center
        val strokeW = (size.minDimension * 0.065f).coerceIn(1.8f, 3.5f)
        val safeFraction = if (phaseFraction.isFinite()) phaseFraction else 0.0
        val p = ((safeFraction % 1.0) + 1.0) % 1.0

        // Base dark circle (outline only)
        drawCircle(color = backgroundColor, radius = r, center = c)

        // Lit half / crescent approximation in strict monochrome
        val isWaxing = p < 0.5
        val sweepStart = if (isWaxing) -90f else 90f
        if (p in 0.04..0.96) {
            drawArc(
                color = inkColor,
                startAngle = sweepStart,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f)
            )
            // Terminator ellipse
            val termFactor = cos(2.0 * PI * p).toFloat() // +1 near new, 0 quarter, -1 full
            val ovalHalfW = kotlin.math.abs(termFactor) * r
            val terminatorColor = if (termFactor > 0f) backgroundColor else inkColor
            if (ovalHalfW > 0.5f) {
                drawOval(
                    color = terminatorColor,
                    topLeft = Offset(c.x - ovalHalfW, c.y - r),
                    size = Size(ovalHalfW * 2f, r * 2f)
                )
            }
        }

        // Crisp outer rim
        drawCircle(color = inkColor, radius = r, center = c, style = Stroke(width = strokeW))
    }
}

/** Compact monochrome hourly trend sparkline (temperature, precipitation %, or wind). */
@Composable
fun MonochromeSparkline(
    values: List<Double>,
    inkColor: Color,
    isBarStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val safeValues = values.map { if (it.isFinite()) it else 0.0 }
        if (safeValues.size < 2) return@Canvas
        val minVal = safeValues.minOrNull() ?: 0.0
        val maxVal = safeValues.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it.isFinite() && it > 0.001 } ?: 1.0
        val padY = size.height * 0.16f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

        // Subtle baseline
        drawLine(
            color = inkColor.copy(alpha = 0.22f),
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1.2f
        )

        if (isBarStyle) {
            val maxBarRef = maxOf(maxVal, 1.0)
            val slotW = size.width / safeValues.size
            val barW = (slotW * 0.55f).coerceAtLeast(3f)
            safeValues.forEachIndexed { idx, v ->
                val norm = (v / maxBarRef).coerceIn(0.0, 1.0).toFloat()
                val h = (norm * (size.height - padY)).coerceAtLeast(if (v > 0) 3f else 0f)
                val x = idx * slotW + (slotW - barW) / 2f
                if (h > 0f) {
                    drawRect(
                        color = inkColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h)
                    )
                }
            }
        } else {
            val stepX = size.width / (safeValues.size - 1).coerceAtLeast(1)
            val path = Path()
            safeValues.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = size.height - padY - (((v - minVal) / range).toFloat() * usableH)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = inkColor,
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // First & peak dots for crisp e-ink legibility
            val firstY = size.height - padY - (((safeValues.first() - minVal) / range).toFloat() * usableH)
            drawCircle(color = inkColor, radius = 4.5f, center = Offset(0f, firstY))
        }
    }
}
