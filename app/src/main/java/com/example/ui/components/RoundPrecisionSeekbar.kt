package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneTimeTextStyle
import kotlin.math.roundToInt

/**
 * Flagship custom seekbar with a crisp ROUND circular thumb/pointer,
 * buffered progress bar, tactile drag expansion halo, and floating time preview.
 */
@Composable
fun RoundPrecisionSeekbar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showTimeLabels: Boolean = true,
    accentColor: Color? = null
) {
    val colors = LocalNocturneColors.current
    val activeAccent = accentColor ?: colors.accent
    val safeDuration = durationMs.coerceAtLeast(1L)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val bufferedFraction = (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val displayTimeMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 7.dp,
        animationSpec = spring(stiffness = 500f),
        label = "thumbRadius"
    )
    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 5.5.dp else 4.dp,
        animationSpec = spring(stiffness = 500f),
        label = "trackHeight"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .testTag("round_precision_seekbar")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekTo((fraction * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val targetMs = (dragFraction * safeDuration).toLong()
                            isDragging = false
                            onSeekTo(targetMs)
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val thumbPx = with(density) { thumbRadiusDp.toPx() }
            val usableWidthPx = (widthPx - thumbPx * 2f).coerceAtLeast(1f)
            val thumbCenterXPx = thumbPx + displayFraction * usableWidthPx

            // Floating timestamp bubble while scrubbing
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val bubbleWidthApprox = 54.dp.toPx()
                        val x = (thumbCenterXPx - bubbleWidthApprox / 2f)
                            .coerceIn(0f, (widthPx - bubbleWidthApprox).coerceAtLeast(0f))
                        IntOffset(x.roundToInt(), (-30).dp.roundToPx())
                    }
            ) {
                Box(
                    modifier = Modifier
                        .background(colors.elevatedSurface, RoundedCornerShape(10.dp))
                        .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = formatTimeMs(displayTimeMs),
                        style = NocturneTimeTextStyle,
                        color = colors.textPrimary
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                val centerY = size.height / 2f
                val trackH = trackHeightDp.toPx()
                val corner = CornerRadius(trackH / 2f, trackH / 2f)
                val startX = thumbPx
                val endX = size.width - thumbPx
                val trackSpan = (endX - startX).coerceAtLeast(1f)
                val activeEndX = startX + displayFraction * trackSpan
                val bufferedEndX = startX + bufferedFraction * trackSpan

                // Inactive background track
                drawRoundRect(
                    color = colors.seekTrackInactive,
                    topLeft = Offset(startX, centerY - trackH / 2f),
                    size = Size(trackSpan, trackH),
                    cornerRadius = corner
                )

                // Buffered progress track
                if (bufferedFraction > 0.005f) {
                    drawRoundRect(
                        color = colors.seekTrackBuffered,
                        topLeft = Offset(startX, centerY - trackH / 2f),
                        size = Size((bufferedEndX - startX).coerceAtLeast(0f), trackH),
                        cornerRadius = corner
                    )
                }

                // Active white glow track
                if (displayFraction > 0.001f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), Color.White),
                            startX = startX,
                            endX = endX
                        ),
                        topLeft = Offset(startX, centerY - trackH / 2f),
                        size = Size((activeEndX - startX).coerceAtLeast(0f), trackH),
                        cornerRadius = corner
                    )
                }

                // Soft glow halo when dragging
                if (isDragging) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = thumbPx * 1.95f,
                        center = Offset(activeEndX, centerY)
                    )
                }

                // Outer crisp round pointer ring
                drawCircle(
                    color = Color.White,
                    radius = thumbPx,
                    center = Offset(activeEndX, centerY)
                )

                // Inner precision dot inside round pointer
                drawCircle(
                    color = Color(0xFF10131A),
                    radius = thumbPx * 0.36f,
                    center = Offset(activeEndX, centerY)
                )
            }
        }

        if (showTimeLabels) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTimeMs(displayTimeMs),
                    style = NocturneTimeTextStyle,
                    color = if (isDragging) colors.textPrimary else colors.textSecondary
                )
                Text(
                    text = formatTimeMs(durationMs),
                    style = NocturneTimeTextStyle,
                    color = colors.textSecondary
                )
            }
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format("%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
