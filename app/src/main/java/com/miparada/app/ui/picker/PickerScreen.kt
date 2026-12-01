package com.miparada.app.ui.picker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miparada.app.R
import com.miparada.app.search.PlaceSearch
import com.miparada.app.trip.LiveLocation
import com.miparada.app.ui.components.CircleIconButton
import com.miparada.app.ui.components.FilterPill
import com.miparada.app.ui.components.PillButton
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.map.MiMapa
import com.miparada.app.ui.theme.Orange
import com.miparada.core.Favorite
import com.miparada.core.Place
import com.miparada.core.distanceMeters
import com.miparada.core.formatDistance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

fun Place.sameSpot(other: Place) = abs(lat - other.lat) < 1e-5 && abs(lon - other.lon) < 1e-5

@Composable
fun PickerScreen(
    dark: Boolean,
    initial: Place?,
    defaultRadiusM: Int,
    favorites: List<Favorite>,
    onClose: () -> Unit,
    onStart: (place: Place, radiusM: Int) -> Unit,
    onSaveFavorite: (place: Place, label: String, icon: String) -> Unit,
    onRemoveFavorite: (Favorite) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val fix by LiveLocation.fix.collectAsState()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(initial) }
    var kind by remember { mutableStateOf(if (initial != null) "Destino" else "") }
    var radius by remember { mutableIntStateOf(defaultRadiusM.coerceIn(150, 1000)) }
    var focusUser by remember { mutableIntStateOf(0) }
    var askFavorite by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.trim().length < 3) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(450)
        results = PlaceSearch.search(context, query, fix?.pos)
        searching = false
    }

    fun choose(place: Place, label: String) {
        selected = place
        kind = label
        query = ""
        results = emptyList()
        focus.clearFocus()
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        MiMapa(
            modifier = Modifier.fillMaxSize(),
            dark = dark,
            user = fix?.pos,
            destination = selected?.latLon,
            radiusM = selected?.let { radius.toDouble() },
            frameKey = selected?.let { it.lat to it.lon },
            focusUserKey = focusUser,
            bottomPaddingDp = if (selected != null) 300 else 0,
            onLongPress = { p ->
                val pending = Place("Punto en el mapa", "Buscando dirección…", p.lat, p.lon)
                choose(pending, "Punto en el mapa")
                scope.launch {
                    val found = PlaceSearch.reverse(context, p)
                    if (selected?.sameSpot(pending) == true) {
                        selected = found?.copy(lat = p.lat, lon = p.lon) ?: pending.copy(address = "")
                    }
                }
            },
            onBusStop = { choose(it, "Parada de autobús") },
        )

        Column(Modifier.statusBarsPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                @Suppress("DEPRECATION")
                CircleIconButton(
                    painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Filled.ArrowBack),
                    contentDescription = "Volver",
                    onClick = onClose,
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier
                        .weight(1f)
                        .height(50.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Buscar parada o dirección", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(Orange),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Filled.Close, "Borrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).clip(CircleShape).clickable { query = "" },
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = query.trim().length >= 3,
                enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200)),
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .animateContentSize(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)),
                    ) {
                        when {
                            results.isEmpty() -> Text(
                                if (searching) "Buscando…" else "Sin resultados. Prueba con otra dirección o mantén pulsado el mapa.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                            else -> LazyColumn(Modifier.heightIn(max = 340.dp)) {
                                items(results) { place ->
                                    Row(
                                        Modifier.animateItem().fillMaxWidth().clickable { choose(place, "Dirección") }.padding(horizontal = 18.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(painterResource(R.drawable.ic_pin), null, tint = Orange, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(place.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (place.address.isNotEmpty()) {
                                                Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        fix?.let {
                                            Spacer(Modifier.width(8.dp))
                                            Text(formatDistance(distanceMeters(it.pos, place.latLon)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = query.trim().length < 3 && selected == null,
                enter = fadeIn(tween(220)) + slideInVertically(spring(dampingRatio = 0.8f)) { -it / 2 },
                exit = fadeOut(tween(150)),
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Busca arriba, mantén pulsado el mapa o toca una parada azul",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding()) {
            CircleIconButton(
                painter = painterResource(R.drawable.ic_my_location),
                contentDescription = "Mi ubicación",
                onClick = { focusUser++ },
                modifier = Modifier.align(Alignment.End).padding(16.dp),
                tint = Orange,
            )
            AnimatedVisibility(
                visible = selected != null,
                enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200)),
            ) {
                val place = selected ?: return@AnimatedVisibility
                val favorite = favorites.firstOrNull { it.place.sameSpot(place) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .padding(22.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(kind.ifEmpty { "Destino" }, style = MaterialTheme.typography.labelMedium, color = Orange)
                            Text(place.name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val info = listOfNotNull(
                                place.address.takeIf { it.isNotEmpty() },
                                fix?.let { "a ${formatDistance(distanceMeters(it.pos, place.latLon))} de ti" },
                            ).joinToString(" · ")
                            if (info.isNotEmpty()) {
                                Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.size(44.dp)
                                .pressClickable(shape = CircleShape, pressedScale = 0.85f) { if (favorite != null) onRemoveFavorite(favorite) else askFavorite = true }
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = favorite != null,
                                transitionSpec = { (scaleIn(spring(0.4f, Spring.StiffnessMedium)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                                label = "star",
                            ) { isFav ->
                                if (isFav) Icon(Icons.Filled.Star, "Quitar de favoritos", tint = Orange, modifier = Modifier.size(22.dp))
                                else Icon(painterResource(R.drawable.ic_star_border), "Guardar en favoritos", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Avisarme a", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Text(formatDistance(radius.toDouble()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Slider(
                        value = radius.toFloat(),
                        onValueChange = { radius = ((it / 50f).roundToInt() * 50).coerceIn(150, 1000) },
                        valueRange = 150f..1000f,
                        steps = 16,
                        colors = SliderDefaults.colors(
                            thumbColor = Orange,
                            activeTrackColor = Orange,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            activeTickColor = Orange,
                            inactiveTickColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    PillButton("Activar alarma", onClick = { onStart(place, radius) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (askFavorite) {
        val place = selected
        if (place == null) {
            askFavorite = false
        } else {
            FavoriteDialog(
                suggested = place.name,
                onDismiss = { askFavorite = false },
                onSave = { label, icon ->
                    onSaveFavorite(place, label, icon)
                    askFavorite = false
                },
            )
        }
    }
}

@Composable
private fun FavoriteDialog(suggested: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var icon by remember { mutableStateOf("star") }
    var label by remember { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardar en favoritos", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Casa", icon == "home") { icon = "home"; label = "Casa" }
                    FilterPill("Trabajo", icon == "work") { icon = "work"; label = "Trabajo" }
                    FilterPill("Otro", icon == "star") { icon = "star"; label = suggested }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    label = { Text("Nombre") },
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(label.trim().ifEmpty { suggested }, icon) }) { Text("Guardar", color = Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
    )
}
