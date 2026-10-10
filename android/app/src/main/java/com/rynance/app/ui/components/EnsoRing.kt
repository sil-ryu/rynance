package com.rynance.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.SlateRaised
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val ENSO_GAP_DEGREES = 22f
private const val ENSO_START_DEGREES = -70f
private const val ENSO_SEGMENTS = 90

/**
 * Ensō (禅 circle) progress ring: a brush stroke that swells then tapers, with a small open gap.
 * [progress] 0..1 fills the available (360° − gap) sweep.
 */
@Composable
fun EnsoRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = Jade,
    trackColor: Color = SlateRaised,
    strokeWidth: Dp = 14.dp,
    animate: Boolean = true,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (animate) 1400 else 0, easing = FastOutSlowInEasing),
        label = "enso-progress",
    )
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Box(modifier.then(semanticsModifier), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawEnso(animated, color, trackColor, strokeWidth.toPx())
        }
        content()
    }
}

private fun DrawScope.drawEnso(progress: Float, color: Color, trackColor: Color, stroke: Float) {
    val diameter = size.minDimension - stroke * 1.6f
    if (diameter <= 0f) return
    val radius = diameter / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(diameter, diameter)
    val available = 360f - ENSO_GAP_DEGREES

    // Faint "rice paper" track.
    drawArc(
        color = trackColor,
        startAngle = ENSO_START_DEGREES,
        sweepAngle = available,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke * 0.32f, cap = StrokeCap.Round),
    )
    if (progress <= 0.001f) return

    val sweep = available * progress
    val segment = sweep / ENSO_SEGMENTS

    // Main brush body: width swells early and tapers toward the tail.
    for (i in 0 until ENSO_SEGMENTS) {
        val t = i / ENSO_SEGMENTS.toFloat()
        val swell = sin(PI * (0.12 + 0.88 * t)).toFloat() // 0.37 -> 1 -> 0
        val width = stroke * (0.42f + 0.58f * swell)
        drawArc(
            color = color,
            startAngle = ENSO_START_DEGREES + segment * i,
            sweepAngle = segment + 0.8f, // slight overlap hides seams
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = width, cap = StrokeCap.Butt),
        )
    }

    // Dry-brush bristle streaks along the edges.
    listOf(-0.32f, 0.3f).forEachIndexed { idx, offsetFactor ->
        val r = radius + stroke * offsetFactor
        drawArc(
            color = color.copy(alpha = if (idx == 0) 0.35f else 0.25f),
            startAngle = ENSO_START_DEGREES + 4f,
            sweepAngle = (sweep - 10f).coerceAtLeast(0f),
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = stroke * 0.12f, cap = StrokeCap.Round),
        )
    }

    // Ink pooled where the brush first touched the paper.
    val startRad = Math.toRadians(ENSO_START_DEGREES.toDouble())
    drawCircle(
        color = color,
        radius = stroke * 0.38f,
        center = Offset(
            x = center.x + radius * cos(startRad).toFloat(),
            y = center.y + radius * sin(startRad).toFloat(),
        ),
    )
}

/** Indeterminate loader: a slowly turning ensō. */
@Composable
fun EnsoSpinner(modifier: Modifier = Modifier, size: Dp = 56.dp, color: Color = Jade) {
    val transition = rememberInfiniteTransition(label = "enso-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "enso-angle",
    )
    EnsoRing(
        progress = 0.82f,
        color = color,
        strokeWidth = size / 9,
        animate = false,
        modifier = modifier
            .size(size)
            .rotate(angle),
        contentDescription = "Loading",
    )
}
