package com.rynance.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate

/**
 * Soft neon halo drawn behind a shape: several widening, fading strokes of the outline.
 * Cheap, works on every API level (unlike colored elevation shadows).
 */
fun Modifier.runeGlow(
    color: Color,
    shape: Shape,
    spread: Dp = 7.dp,
    intensity: Float = 1f,
    layers: Int = 4,
): Modifier = if (intensity <= 0f) this else this.drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val spreadPx = spread.toPx()
    for (i in layers downTo 1) {
        val width = spreadPx * i / layers * 2f
        val alpha = (0.07f * (layers - i + 1) * intensity).coerceIn(0f, 1f)
        drawOutline(outline = outline, color = color.copy(alpha = alpha), style = Stroke(width = width))
    }
}

/** Cut-corner plate with a brass hairline border and an optional neon glow. */
@Composable
fun RuneCard(
    modifier: Modifier = Modifier,
    glow: Color? = null,
    borderColor: Color = BrassDim,
    containerColor: Color = Slate,
    shape: Shape = RuneShapes.Plate,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val decorated = if (glow != null) modifier.runeGlow(glow, shape) else modifier
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = decorated,
            shape = shape,
            color = containerColor,
            border = border,
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = decorated,
            shape = shape,
            color = containerColor,
            border = border,
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

