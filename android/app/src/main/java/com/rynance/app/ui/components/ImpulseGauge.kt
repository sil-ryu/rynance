package com.rynance.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rynance.app.domain.model.ImpulseLevel
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonCyan
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.SlateRaised
import kotlin.math.cos
import kotlin.math.sin

/** Color along the calm → impulsive spectrum (jade → cyan → magenta). */
fun impulseColor(fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return if (f < 0.5f) lerp(Jade, NeonCyan, f / 0.5f) else lerp(NeonCyan, NeonMagenta, (f - 0.5f) / 0.5f)
}

/** Semicircular 0..100 impulse gauge with a brass needle. */
@Composable
fun ImpulseGauge(score: Int, modifier: Modifier = Modifier) {
    val clamped = score.coerceIn(0, 100)
    val level = ImpulseLevel.from(clamped)
    val animated by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "impulse",
    )
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Impulse score $clamped of 100, ${level.label}"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val stroke = size.width * 0.07f
                val diameter = (size.width - stroke).coerceAtMost((size.height - stroke / 2f) * 2f)
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, size.height - stroke / 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arc = Size(diameter, diameter)
                drawArc(
                    color = SlateRaised,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arc,
                    style = Stroke(stroke, cap = StrokeCap.Butt),
                )
                val segments = 60
                val filled = (segments * animated).toInt()
                for (i in 0 until filled) {
                    val t = i / segments.toFloat()
                    drawArc(
                        color = impulseColor(t),
                        startAngle = 180f + 180f * t,
                        sweepAngle = 180f / segments + 0.6f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arc,
                        style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                }
                // Needle
                val angle = Math.toRadians((180.0 + 180.0 * animated))
                val needleLen = radius - stroke * 1.1f
                val tip = Offset(
                    x = center.x + needleLen * cos(angle).toFloat(),
                    y = center.y + needleLen * sin(angle).toFloat(),
                )
                drawLine(Brass, center, tip, strokeWidth = stroke * 0.18f, cap = StrokeCap.Round)
                drawCircle(Brass, radius = stroke * 0.32f, center = center)
            }
            Text(
                text = clamped.toString(),
                style = NumberStyles.Large,
                color = impulseColor(clamped / 100f),
                modifier = Modifier.padding(bottom = 18.dp),
            )
        }
        Text(level.label.uppercase(), style = MaterialTheme.typography.titleSmall, color = impulseColor(clamped / 100f))
        Text(level.advice, style = MaterialTheme.typography.bodySmall, color = MutedInk)
    }
}
