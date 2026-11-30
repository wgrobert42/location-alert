package com.miparada.app.ui.trip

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.trip.TripUi
import com.miparada.app.ui.components.CircleIconButton
import com.miparada.app.ui.components.PillButton
import com.miparada.app.ui.map.MiMapa
import com.miparada.app.ui.theme.Orange
import com.miparada.core.AlertPlan
import com.miparada.core.SoundRoute
import com.miparada.core.formatDistance
import com.miparada.core.formatDuration
import kotlin.math.roundToInt

fun alertModeText(plan: AlertPlan?): Pair<Int, String> = when {
    plan == null -> R.drawable.ic_vibration to "Comprobando el modo de sonido…"
    plan.sound == SoundRoute.HEADPHONES -> R.drawable.ic_headset to "Auriculares: sonido suave solo en tus oídos"
    plan.sound == SoundRoute.SPEAKER -> R.drawable.ic_volume to "Sonido suave y vibración"
    plan.vibrate -> R.drawable.ic_vibration to "Solo vibrará (modo vibración o silencio)"
    else -> R.drawable.ic_vibration to "Silencio total: solo aviso en pantalla"
}

@Composable
fun TripScreen(trip: TripUi, dark: Boolean, onBack: () -> Unit, onCancel: () -> Unit) {
    val snap = trip.snapshot
    val dest = trip.active.destination
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        MiMapa(
            modifier = Modifier.fillMaxSize(),
            dark = dark,
            user = trip.fix?.pos,
            destination = dest.latLon,
            radiusM = trip.active.radiusM.toDouble(),
            frameKey = snap?.let { (it.remainingM / 300).toInt() },
            bottomPaddingDp = 330,
        )
        @Suppress("DEPRECATION")
        CircleIconButton(
            painter = rememberVectorPainter(Icons.Filled.ArrowBack),
            contentDescription = "Volver",
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(16.dp),
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(22.dp),
        ) {
            Text("En camino a", style = MaterialTheme.typography.labelMedium, color = Orange)
            Text(dest.name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    snap?.let { formatDistance(it.remainingM) } ?: "—",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (snap == null) "buscando señal GPS…" else "restantes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(snap?.progress ?: 0f).height(8.dp).clip(CircleShape).background(Orange))
            }
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(18.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat(formatDistance(trip.active.radiusM.toDouble()), "Aviso", Modifier.weight(1f))
                    Stat(snap?.etaSeconds?.let { "~${formatDuration(it)}" } ?: "—", "Llegada", Modifier.weight(1f))
                    Stat(
                        trip.fix?.speedMps?.takeIf { it > 0.5f }?.let { "${(it * 3.6f).roundToInt()} km/h" } ?: "—",
                        "Velocidad",
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                val (icon, text) = alertModeText(trip.plan)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(icon), null, tint = Orange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f))
                }
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                "Cancelar alarma",
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                container = MaterialTheme.colorScheme.surfaceVariant,
                content = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.6f))
    }
}
