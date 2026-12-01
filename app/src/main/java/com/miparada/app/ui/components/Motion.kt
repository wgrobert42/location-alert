package com.miparada.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miparada.core.formatDistance
import kotlinx.coroutines.delay

/** Springs that every animation in the app shares, so motion feels consistent. */
object Motion {
    val gentle = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
    val bouncy = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
    val press = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
}

/**
 * Clickable that shrinks slightly while pressed and springs back. The scale is read
 * in the graphics layer, so pressing never recomposes the content. Put background and
 * content modifiers after it so they scale and clip with it.
 */
fun Modifier.pressClickable(
    shape: Shape = RectangleShape,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, Motion.press, label = "press")
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.shape = shape
            clip = true
        }
        .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled, onClick = onClick)
}

/** Fades and slides content up when it first appears; [index] staggers siblings. */
fun Modifier.enterStaggered(index: Int, stepMs: Long = 55L, distance: Dp = 26.dp): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * stepMs)
        progress.animateTo(1f, Motion.gentle)
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * distance.toPx()
    }
}

/** A number that counts up or down to its new value. */
@Composable
fun AnimatedCount(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val shown by animateIntAsState(value, tween(800, easing = FastOutSlowInEasing), label = "count")
    Text("$shown", style = style, color = color, modifier = modifier, maxLines = 1)
}

/** A distance that rolls smoothly between readings ("1,2 km" → "1,1 km"). */
@Composable
fun AnimatedDistance(meters: Double, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(meters.toFloat(), tween(900, easing = FastOutSlowInEasing), label = "distance")
    Text(formatDistance(shown.toDouble()), style = style, color = color, modifier = modifier, maxLines = 1)
}

/** Rounded progress bar whose fill springs to new values; drawn without relayout. */
@Composable
fun AnimatedProgressBar(progress: Float, track: Color, fill: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), Motion.gentle, label = "progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val r = CornerRadius(size.height / 2, size.height / 2)
                drawRoundRect(track, cornerRadius = r)
                val w = size.width * p.coerceIn(0f, 1f)
                if (w > 0f) drawRoundRect(fill, size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
            },
    )
}
