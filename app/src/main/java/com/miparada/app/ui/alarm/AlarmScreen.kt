package com.miparada.app.ui.alarm

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.ui.components.PillButton
import com.miparada.app.ui.theme.Ink
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White
import com.miparada.core.Place
import com.miparada.core.formatDistance

@Composable
fun AlarmScreen(place: Place?, remainingM: Double?, onDismiss: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(1f, 1.35f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "scale")
    val alpha by pulse.animateFloat(0.45f, 0f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "alpha")
    Box(Modifier.fillMaxSize().background(Orange)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Mi Parada", style = MaterialTheme.typography.labelLarge, color = White.copy(alpha = 0.8f))
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(150.dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
                        .clip(CircleShape).background(White),
                )
                Box(Modifier.size(130.dp).clip(CircleShape).background(White), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_bus), null, tint = Orange, modifier = Modifier.size(64.dp))
                }
            }
            Spacer(Modifier.height(36.dp))
            Text("¡Tu parada!", style = MaterialTheme.typography.displayLarge, color = White)
            Spacer(Modifier.height(8.dp))
            Text(place?.name ?: "", style = MaterialTheme.typography.headlineMedium, color = White)
            remainingM?.let {
                Spacer(Modifier.height(6.dp))
                Text("Estás a ${formatDistance(it)}", style = MaterialTheme.typography.bodyLarge, color = White.copy(alpha = 0.85f))
            }
            Spacer(Modifier.weight(1f))
            PillButton("Ya voy", onClick = onDismiss, modifier = Modifier.fillMaxWidth(), container = Ink, content = White, height = 66.dp)
        }
    }
}
