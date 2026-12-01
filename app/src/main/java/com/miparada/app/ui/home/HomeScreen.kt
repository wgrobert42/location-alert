package com.miparada.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.trip.LiveLocation
import com.miparada.app.trip.TripUi
import com.miparada.app.ui.components.ActionCard
import com.miparada.app.ui.components.AnimatedCount
import com.miparada.app.ui.components.enterStaggered
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.components.IconBadge
import com.miparada.app.ui.components.NoticeCard
import com.miparada.app.ui.components.favoriteIcon
import com.miparada.app.ui.greeting
import com.miparada.app.ui.map.MiMapa
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White
import com.miparada.core.AppData
import com.miparada.core.Favorite
import com.miparada.core.formatDistance
import com.miparada.core.formatDuration
import com.miparada.core.formatEta
import com.miparada.core.stats

data class Notice(val title: String, val text: String, val action: String, val onClick: () -> Unit)

@Composable
fun HomeScreen(
    data: AppData,
    trip: TripUi?,
    dark: Boolean,
    notices: List<Notice>,
    contentPadding: PaddingValues,
    onPickDestination: () -> Unit,
    onOpenTrip: () -> Unit,
    onStartFavorite: (Favorite) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val fix by LiveLocation.fix.collectAsState()
    val s = stats(data.trips)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.enterStaggered(0), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                val name = data.settings.name.trim()
                Text(
                    if (name.isEmpty()) "${greeting()}" else "${greeting()},\n$name",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (name.isEmpty()) {
                    Text("¿A dónde vas hoy?", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(
                Modifier.size(48.dp).pressClickable(shape = CircleShape, pressedScale = 0.88f, onClick = onOpenSettings).background(Orange),
                contentAlignment = Alignment.Center,
            ) {
                val initial = data.settings.name.trim().firstOrNull()?.uppercase()
                if (initial != null) Text(initial, style = MaterialTheme.typography.titleLarge, color = White)
                else Icon(painterResource(R.drawable.ic_bus), null, tint = White, modifier = Modifier.size(22.dp))
            }
        }

        for ((i, n) in notices.withIndex()) {
            Spacer(Modifier.height(14.dp))
            NoticeCard(n.title, n.text, n.action, n.onClick, Modifier.enterStaggered(1 + i))
        }

        Spacer(Modifier.height(22.dp))
        Text(
            if (trip != null) "Tu viaje en directo" else "Tu ubicación",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.enterStaggered(2),
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .enterStaggered(3)
                .fillMaxWidth()
                .height(230.dp)
                .shadow(2.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp)),
        ) {
            MiMapa(
                modifier = Modifier.fillMaxSize(),
                dark = dark,
                user = (trip?.fix ?: fix)?.pos,
                destination = trip?.active?.destination?.latLon,
                radiusM = trip?.active?.radiusM?.toDouble(),
                busMode = trip != null,
                interactive = false,
                frameKey = trip?.snapshot?.let { (it.remainingM / 150).toInt() },
                paddingDp = 36,
            )
            // Tapping the card opens the full map.
            Box(Modifier.fillMaxSize().clickable { if (trip != null) onOpenTrip() else onPickDestination() })
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .shadow(4.dp, CircleShape)
                    .pressClickable(shape = CircleShape) { if (trip != null) onOpenTrip() else onPickDestination() }
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(if (trip != null) "Ver viaje" else "Elegir destino", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }

        Spacer(Modifier.height(12.dp))
        if (trip != null) {
            val snap = trip.snapshot
            val subtitle = when {
                snap == null -> "Buscando tu ubicación…"
                else -> "Faltan ${formatDistance(snap.remainingM)}" + (snap.etaSeconds?.let { " · ${formatEta(it)}" } ?: "")
            }
            ActionCard("Hacia ${trip.active.destination.name}", subtitle, onOpenTrip, Modifier.enterStaggered(4))
        } else {
            ActionCard("Elegir mi parada", "Te aviso antes de llegar", onPickDestination, Modifier.enterStaggered(4))
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.enterStaggered(5), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(18.dp),
            ) {
                AnimatedCount(s.trips, MaterialTheme.typography.headlineLarge, MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(18.dp))
                Text("Viajes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = Orange, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(6.dp))
                    AnimatedCount(s.onTime, MaterialTheme.typography.headlineLarge, Orange)
                }
                Spacer(Modifier.height(18.dp))
                Text("Paradas a tiempo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f))
            }
        }

        if (data.favorites.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("Favoritos", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.enterStaggered(6))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((i, f) in data.favorites.withIndex()) {
                    Row(
                        Modifier
                            .enterStaggered(7 + i)
                            .width(200.dp)
                            .pressClickable(shape = RoundedCornerShape(22.dp), pressedScale = 0.96f) { onStartFavorite(f) }
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(favoriteIcon(f.icon))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(f.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(f.place.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}
