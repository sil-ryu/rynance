package com.rynance.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.FaintInk
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonCyan
import com.rynance.app.ui.theme.Obsidian
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate
import com.rynance.app.ui.theme.SlateRaised

/** Primary action: filled cut-corner button with a soft neon halo. */
@Composable
fun GlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    color: Color = Jade,
    icon: ImageVector? = null,
) {
    val active = enabled && !loading
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(400), label = "glow")
    Button(
        onClick = onClick,
        enabled = active,
        shape = RuneShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Obsidian,
            disabledContainerColor = SlateRaised,
            disabledContentColor = MutedInk,
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .runeGlow(color, RuneShapes.Button, spread = 6.dp, intensity = glow),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(18.dp)
                    .semantics { contentDescription = "Working" },
                strokeWidth = 2.dp,
                color = color,
            )
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Secondary action: brass/neon outline. */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Brass,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RuneShapes.Button,
        border = BorderStroke(1.dp, if (enabled) color.copy(alpha = 0.85f) else FaintInk),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = color,
            disabledContentColor = FaintInk,
        ),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Themed outlined text field. */
@Composable
fun RuneTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    prefix: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val prefixSlot: (@Composable () -> Unit)? =
        if (prefix == null) null else ({ Text(prefix, color = MutedInk) })
    val supportingSlot: (@Composable () -> Unit)? =
        if (supportingText == null) null else ({ Text(supportingText) })
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        prefix = prefixSlot,
        trailingIcon = trailing,
        visualTransformation = visualTransformation,
        supportingText = supportingSlot,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        shape = RuneShapes.Pill,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Parchment,
            unfocusedTextColor = Parchment,
            focusedContainerColor = Slate,
            unfocusedContainerColor = Slate,
            cursorColor = Jade,
            focusedBorderColor = Jade,
            unfocusedBorderColor = BrassDim,
            focusedLabelColor = Jade,
            unfocusedLabelColor = MutedInk,
            focusedSupportingTextColor = MutedInk,
            unfocusedSupportingTextColor = MutedInk,
            errorBorderColor = Crimson,
            errorLabelColor = Crimson,
            errorSupportingTextColor = Crimson,
            errorCursorColor = Crimson,
        ),
    )
}

/** Thin horizontal meter (0..1). */
@Composable
fun RuneMeter(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = Jade,
    trackColor: Color = SlateRaised,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "meter")
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RuneShapes.Pill)
            .background(trackColor),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .background(color),
        )
    }
}

/** Actual weight bar (cyan) with a brass marker at the target weight. Inputs in percent 0..100. */
@Composable
fun WeightBar(
    actualPct: Double,
    targetPct: Double,
    modifier: Modifier = Modifier,
    color: Color = NeonCyan,
) {
    val actual by animateFloatAsState((actualPct / 100.0).toFloat().coerceIn(0f, 1f), tween(900), label = "weight")
    val target = (targetPct / 100.0).toFloat().coerceIn(0f, 1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(12.dp)
            .semantics {
                contentDescription = "Weight ${"%.1f".format(actualPct)} percent, target ${"%.1f".format(targetPct)} percent"
            },
    ) {
        val barH = size.height * 0.5f
        val top = (size.height - barH) / 2f
        drawRect(SlateRaised, topLeft = Offset(0f, top), size = Size(size.width, barH))
        drawRect(color, topLeft = Offset(0f, top), size = Size(size.width * actual, barH))
        val x = size.width * target
        drawLine(Brass, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
    }
}
