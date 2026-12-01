package com.miparada.app.ui.alarm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.alarm.AlarmController
import com.miparada.app.ui.components.enterStaggered
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.theme.Ink
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White
import com.miparada.core.Place
import com.miparada.core.formatDistance
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin

private val Amber = Color(0xFFFF9A2E)
private val Ember = Color(0xFFE8480C)

/**
 * Full-screen arrival alert: shifting orange gradient, waves rippling out of the bus,
 * the bus gently bobbing, text arriving in sequence, and a bar showing when it closes
 * by itself. "Ya voy" stops it sooner — the trip is already saved either way.
 */
@Composable
fun AlarmScreen(place: Place?, remainingM: Double?, arrivedAt: Long, onDismiss: () -> Unit) {
    val loop = rememberInfiniteTransition(label = "alarm")
    val wave = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    val bob = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart), label = "bob")
    val shift = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "shift")

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }

    val total = AlarmController.AUTO_STOP_MS
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val left = (total - (now - arrivedAt)).coerceIn(0L, total)
    val closeProgress = remember { Animatable(1f) }
    LaunchedEffect(arrivedAt) {
        val remaining = (total - (System.currentTimeMillis() - arrivedAt)).coerceIn(0L, total)
        closeProgress.snapTo(remaining.toFloat() / total)
        closeProgress.animateTo(0f, tween(remaining.toInt(), easing = LinearEasing))
    }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val t = shift.value
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Amber, Orange, Ember),
                        start = Offset(size.width * (0.0f + 0.3f * t), 0f),
                        end = Offset(size.width * (1.0f - 0.3f * t), size.height),
                    ),
                )
            },
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().enterStaggered(0), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_bus), null, tint = White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Mi Parada", style = MaterialTheme.typography.labelLarge, color = White)
                Spacer(Modifier.weight(1f))
                Text(
                    LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
                    style = MaterialTheme.typography.labelLarge,
                    color = White.copy(alpha = 0.85f),
                )
            }

            Spacer(Modifier.weight(1f))

            // Waves rippling out from the bus.
            Box(
                Modifier
                    .size(300.dp)
                    .graphicsLayer {
                        val e = entrance.value
                        scaleX = 0.6f + 0.4f * e
                        scaleY = 0.6f + 0.4f * e
                        alpha = e
                    }
                    .drawBehind {
                        val maxR = size.minDimension / 2
                        val minR = 66.dp.toPx()
                        for (i in 0 until 3) {
                            val p = (wave.value + i / 3f) % 1f
                            val r = minR + (maxR - minR) * p
                            drawCircle(White.copy(alpha = 0.42f * (1f - p)), radius = r, style = Stroke(width = (3f - 2f * p).dp.toPx()))
                        }
                        drawCircle(White.copy(alpha = 0.16f), radius = minR + 14.dp.toPx())
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(132.dp)
                        .graphicsLayer {
                            val a = (bob.value * 2 * PI).toFloat()
                            translationY = sin(a) * 6.dp.toPx()
                            rotationZ = sin(a + 0.6f) * 3f
                        }
                        .clip(CircleShape)
                        .background(White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_bus), null, tint = Orange, modifier = Modifier.size(66.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "¡Tu parada!",
                style = MaterialTheme.typography.displayLarge,
                color = White,
                textAlign = TextAlign.Center,
                modifier = Modifier.enterStaggered(2, stepMs = 90),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                place?.name ?: "",
                style = MaterialTheme.typography.headlineMedium,
                color = White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.enterStaggered(3, stepMs = 90),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .enterStaggered(4, stepMs = 90)
                    .clip(CircleShape)
                    .background(White.copy(alpha = 0.18f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    listOfNotNull(remainingM?.let { "A ${formatDistance(it)}" }, "Viaje completado").joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = White,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Prepárate para bajar",
                style = MaterialTheme.typography.bodyLarge,
                color = White.copy(alpha = 0.9f),
                modifier = Modifier.enterStaggered(5, stepMs = 90),
            )

            Spacer(Modifier.weight(1f))

            // How long until it closes by itself.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .drawBehind {
                        drawRoundRect(White.copy(alpha = 0.25f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                        drawRoundRect(
                            White,
                            size = androidx.compose.ui.geometry.Size(size.width * closeProgress.value, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height),
                        )
                    },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Se cerrará sola en ${(left + 999) / 1000} s",
                style = MaterialTheme.typography.labelMedium,
                color = White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .enterStaggered(6, stepMs = 90)
                    .height(66.dp)
                    .pressClickable(shape = CircleShape, onClick = onDismiss)
                    .background(Ink),
                contentAlignment = Alignment.Center,
            ) {
                Text("Ya voy", style = MaterialTheme.typography.titleMedium, color = White)
            }
        }
    }
}
