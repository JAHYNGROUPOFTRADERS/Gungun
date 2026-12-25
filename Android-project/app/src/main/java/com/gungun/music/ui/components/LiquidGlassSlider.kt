package com.gungun.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.gungun.music.ui.theme.GungunTheme

/**
 * Liquid Glass slider: frosted glass track, luminous gradient fill and a glossy
 * glass thumb with ambient glow. Supports tap-to-set and horizontal dragging.
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val palette = GungunTheme.palette
    val showSections = GungunTheme.sliderSections
    val coarse = androidx.compose.ui.platform.LocalHapticFeedback.current

    val coerced = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val range = valueRange.endInclusive - valueRange.start
    val fraction = if (range > 0f) ((coerced - valueRange.start) / range).coerceIn(0f, 1f) else 0f

    var latestFraction by remember { mutableFloatStateOf(fraction) }
    var dragging by remember { mutableStateOf(false) }
    val shownFraction = if (dragging) latestFraction else fraction

    fun fractionAt(x: Float, width: Int): Float =
        if (width > 0) (x / width.toFloat()).coerceIn(0f, 1f) else 0f

    fun emit(f: Float) {
        latestFraction = f
        onValueChange(valueRange.start + range * f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    emit(fractionAt(offset.x, size.width))
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        emit(fractionAt(offset.x, size.width))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = fractionAt(change.position.x, size.width)
                        if (showSections) {
                            val prevStep = (latestFraction * 4f).toInt()
                            val nextStep = (next * 4f).toInt()
                            if (prevStep != nextStep) coarse.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }
                        emit(next)
                    },
                    onDragEnd = {
                        dragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = {
                        dragging = false
                        onValueChangeFinished?.invoke()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
            val trackHeight = 20.dp.toPx()
            val trackTop = size.height / 2f - trackHeight / 2f
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val pad = 18.dp.toPx()
            val usableWidth = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbCenterX = pad + usableWidth * shownFraction
            val centerY = size.height / 2f
            val isDark = palette.isDark

            // Outer soft shadow / glass base
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.10f else 0.70f),
                        if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF15161A).copy(alpha = 0.08f)
                    )
                ),
                topLeft = Offset(pad, trackTop),
                size = Size(usableWidth, trackHeight),
                cornerRadius = radius
            )
            // Inner frosted slab
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.55f),
                        if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF15161A).copy(alpha = 0.05f)
                    )
                ),
                topLeft = Offset(pad + 1.5.dp.toPx(), trackTop + 1.5.dp.toPx()),
                size = Size(usableWidth - 3.dp.toPx(), trackHeight - 3.dp.toPx()),
                cornerRadius = radius
            )
            // Hairline glass rim
            drawRoundRect(
                color = Color.White.copy(alpha = if (isDark) 0.20f else 0.85f),
                topLeft = Offset(pad, trackTop),
                size = Size(usableWidth, trackHeight),
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx())
            )
            // Luminous active fill
            val fillWidth = (thumbCenterX - pad).coerceAtLeast(trackHeight)
            val fillHeight = trackHeight - 6.dp.toPx()
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.95f),
                        palette.orbSecondary.copy(alpha = 0.95f)
                    )
                ),
                topLeft = Offset(pad + 2.dp.toPx(), trackTop + 3.dp.toPx()),
                size = Size((fillWidth - 4.dp.toPx()).coerceAtLeast(0f), fillHeight),
                cornerRadius = CornerRadius(fillHeight / 2f, fillHeight / 2f)
            )
            // Top specular line on the fill
            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(pad + 7.dp.toPx(), trackTop + 5.dp.toPx()),
                size = Size((fillWidth - 16.dp.toPx()).coerceAtLeast(0f), 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )

            // Four-section glass notches (25%, 50%, 75%) so the track reads as 4 clear parts
            if (showSections) {
                for (i in 1..3) {
                    val x = pad + usableWidth * (i / 4f)
                    val passed = shownFraction >= (i / 4f)
                    drawRoundRect(
                        color = if (passed) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.34f),
                        topLeft = Offset(x - 0.75.dp.toPx(), trackTop + 4.dp.toPx()),
                        size = Size(1.5.dp.toPx(), trackHeight - 8.dp.toPx()),
                        cornerRadius = CornerRadius(0.75.dp.toPx(), 0.75.dp.toPx())
                    )
                    drawCircle(
                        color = if (passed) palette.accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.30f),
                        radius = 2.dp.toPx(),
                        center = Offset(x, centerY + trackHeight / 2f + 4.5.dp.toPx())
                    )
                }
            }

            // Thumb ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(thumbCenterX, centerY),
                    radius = 24.dp.toPx()
                ),
                radius = 24.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )
            // Glass thumb body
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f),
                        Color.White.copy(alpha = 0.78f),
                        palette.accent.copy(alpha = 0.70f)
                    ),
                    start = Offset(thumbCenterX - 14.dp.toPx(), centerY - 14.dp.toPx()),
                    end = Offset(thumbCenterX + 14.dp.toPx(), centerY + 14.dp.toPx())
                ),
                radius = 15.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.90f),
                radius = 15.dp.toPx(),
                center = Offset(thumbCenterX, centerY),
                style = Stroke(width = 2.dp.toPx())
            )
            // Gloss highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = 4.5.dp.toPx(),
                center = Offset(thumbCenterX - 4.dp.toPx(), centerY - 4.5.dp.toPx())
            )
            // Accent core
            drawCircle(
                color = palette.accent,
                radius = 6.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 2.dp.toPx(),
                center = Offset(thumbCenterX - 1.5.dp.toPx(), centerY - 1.5.dp.toPx())
            )
        }
    }
}
