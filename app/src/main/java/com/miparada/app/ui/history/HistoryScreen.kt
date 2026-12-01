package com.miparada.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miparada.app.ui.components.FilterPill
import com.miparada.app.ui.components.enterStaggered
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.formatWhen
import com.miparada.app.ui.theme.Orange
import com.miparada.core.Place
import com.miparada.core.TripFilter
import com.miparada.core.TripRecord
import com.miparada.core.TripStatus
import com.miparada.core.filterTrips
import com.miparada.core.formatDistance
import java.time.ZoneId

@Composable
fun HistoryScreen(trips: List<TripRecord>, contentPadding: PaddingValues, onRepeat: (Place) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(TripFilter.ALL) }
    val shown = filterTrips(trips, filter, System.currentTimeMillis(), ZoneId.systemDefault())
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp, top = 20.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Mis viajes", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.enterStaggered(0))
            Spacer(Modifier.height(4.dp))
            Text(
                if (trips.size == 1) "1 viaje en total" else "${trips.size} viajes en total",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Todos", filter == TripFilter.ALL) { filter = TripFilter.ALL }
                FilterPill("Este mes", filter == TripFilter.THIS_MONTH) { filter = TripFilter.THIS_MONTH }
                FilterPill("Completados", filter == TripFilter.COMPLETED) { filter = TripFilter.COMPLETED }
                FilterPill("Cancelados", filter == TripFilter.CANCELLED) { filter = TripFilter.CANCELLED }
            }
            Spacer(Modifier.height(6.dp))
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Aún no hay viajes aquí", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Cuando actives una alarma, tu viaje aparecerá en esta lista.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(shown, key = { it.id }) { trip ->
            TripCard(trip, Modifier.animateItem()) { onRepeat(trip.destination) }
        }
    }
}

@Composable
private fun TripCard(trip: TripRecord, modifier: Modifier, onClick: () -> Unit) {
    val completed = trip.status == TripStatus.COMPLETED
    Column(
        modifier
            .fillMaxWidth()
            .pressClickable(shape = RoundedCornerShape(24.dp), pressedScale = 0.97f, onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(18.dp),
    ) {
        Text(
            trip.favoriteLabel ?: if (completed) "Completado" else "Cancelado",
            style = MaterialTheme.typography.labelSmall,
            color = if (completed) Orange else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                trip.origin ?: "Tu ubicación",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            @Suppress("DEPRECATION")
            Icon(Icons.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 6.dp).width(16.dp))
            Text(
                trip.destination.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.weight(0.01f))
            Text(formatDistance(trip.distanceM), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(8.dp))
        Text(formatWhen(trip.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
