package com.miparada.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miparada.app.alarm.AlarmController
import com.miparada.app.data.Repository
import com.miparada.app.trip.TripController
import com.miparada.app.trip.TripState
import com.miparada.app.ui.CollectLocationWhileVisible
import com.miparada.app.ui.PermissionStatus
import com.miparada.app.ui.alarm.AlarmScreen
import com.miparada.app.ui.favorites.FavoritesScreen
import com.miparada.app.ui.history.HistoryScreen
import com.miparada.app.ui.home.HomeScreen
import com.miparada.app.ui.home.Notice
import com.miparada.app.ui.openAppSettings
import com.miparada.app.ui.openFullScreenSettings
import com.miparada.app.ui.openLocationSettings
import com.miparada.app.ui.picker.PickerScreen
import com.miparada.app.ui.requestBatteryExemption
import com.miparada.app.ui.settings.Fixable
import com.miparada.app.ui.settings.SettingsScreen
import com.miparada.app.ui.theme.MiParadaTheme
import com.miparada.app.ui.theme.Orange
import com.miparada.app.ui.theme.White
import com.miparada.app.ui.trip.TripScreen
import com.miparada.app.ui.trip.alertModeText
import com.miparada.core.Favorite
import com.miparada.core.Place
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MiParadaRoot() }
    }
}

enum class Tab { HOME, FAVORITES, TRIPS, SETTINGS }

@Composable
fun MiParadaRoot() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val data by Repository.data.collectAsStateWithLifecycle()
    val trip by TripState.ui.collectAsStateWithLifecycle()
    val dark = when (data.settings.theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    LaunchedEffect(dark) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity.enableEdgeToEdge(style, style)
    }

    var perms by remember { mutableStateOf(PermissionStatus.read(context)) }
    var asked by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        perms = PermissionStatus.read(context)
    }
    fun askPermissions() {
        if (asked >= 2) openAppSettings(context) else launcher.launch(PermissionStatus.runtimeRequest())
        asked++
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) perms = PermissionStatus.read(context) }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { if (!perms.location || !perms.notifications) askPermissions() }
    CollectLocationWhileVisible(enabled = trip == null && perms.location)

    val tester = remember { AlarmController(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { tester.stop() } }

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var pickerPreset by remember { mutableStateOf<Place?>(null) }
    var showTrip by rememberSaveable { mutableStateOf(false) }

    fun startTrip(place: Place, radiusM: Int, label: String?) {
        if (!perms.location) {
            Toast.makeText(context, "Necesito tu ubicación para avisarte", Toast.LENGTH_LONG).show()
            askPermissions()
            return
        }
        if (!perms.locationOn) {
            Toast.makeText(context, "Activa la ubicación del móvil", Toast.LENGTH_LONG).show()
            openLocationSettings(context)
            return
        }
        TripController.start(context, place, radiusM, label)
        picking = false
        showTrip = true
    }

    fun pick(preset: Place?) {
        pickerPreset = preset
        picking = true
    }

    fun fix(what: Fixable) = when (what) {
        Fixable.LOCATION, Fixable.NOTIFICATIONS -> askPermissions()
        Fixable.LOCATION_ON -> openLocationSettings(context)
        Fixable.FULL_SCREEN -> openFullScreenSettings(context)
        Fixable.BATTERY -> requestBatteryExemption(context)
    }

    val notices = buildList {
        if (!perms.location) add(Notice("Activa tu ubicación", "La necesito para saber cuándo te acercas a tu parada.", "Permitir") { fix(Fixable.LOCATION) })
        else if (!perms.locationOn) add(Notice("La ubicación del móvil está apagada", "Enciéndela para que pueda seguir tu viaje.", "Abrir ajustes") { fix(Fixable.LOCATION_ON) })
        if (!perms.notifications) add(Notice("Permite las notificaciones", "Sin ellas no verás la alarma con la pantalla bloqueada.", "Permitir") { fix(Fixable.NOTIFICATIONS) })
        else if (!perms.fullScreen) add(Notice("Permite la alarma a pantalla completa", "Así la alarma se ve aunque el móvil esté bloqueado.", "Activar") { fix(Fixable.FULL_SCREEN) })
        if (!perms.batteryUnrestricted) add(Notice("Evita que Android pare el aviso", "Algunos móviles cierran las apps para ahorrar batería. Quita la restricción para Mi Parada.", "Quitar restricción") { fix(Fixable.BATTERY) })
    }.take(2)

    MiParadaTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val current = trip
            when {
                current?.ringing == true -> AlarmScreen(current.active.destination, current.snapshot?.remainingM) {
                    TripController.dismissAlarm(context)
                }
                picking -> PickerScreen(
                    dark = dark,
                    initial = pickerPreset,
                    defaultRadiusM = data.settings.defaultRadiusM,
                    favorites = data.favorites,
                    onClose = { picking = false },
                    onStart = { place, radius ->
                        val label = data.favorites.firstOrNull { it.place.lat == place.lat && it.place.lon == place.lon }?.label
                        startTrip(place, radius, label)
                    },
                    onSaveFavorite = { place, label, icon ->
                        Repository.update { it.copy(favorites = it.favorites + Favorite(UUID.randomUUID().toString(), label, icon, place)) }
                    },
                    onRemoveFavorite = { f -> Repository.update { it.copy(favorites = it.favorites - f) } },
                )
                showTrip && current != null -> TripScreen(
                    trip = current,
                    dark = dark,
                    onBack = { showTrip = false },
                    onCancel = {
                        TripController.cancel(context)
                        showTrip = false
                    },
                )
                else -> Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = { BottomBar(tab, onTab = { tab = it }, onPlus = { pick(null) }) },
                ) { padding ->
                    when (tab) {
                        Tab.HOME -> HomeScreen(
                            data = data,
                            trip = current,
                            dark = dark,
                            notices = notices,
                            contentPadding = padding,
                            onPickDestination = { pick(null) },
                            onOpenTrip = { showTrip = true },
                            onStartFavorite = { f -> startTrip(f.place, data.settings.defaultRadiusM, f.label) },
                            onOpenSettings = { tab = Tab.SETTINGS },
                        )
                        Tab.FAVORITES -> FavoritesScreen(
                            favorites = data.favorites,
                            contentPadding = padding,
                            onStart = { f -> startTrip(f.place, data.settings.defaultRadiusM, f.label) },
                            onDelete = { f -> Repository.update { it.copy(favorites = it.favorites - f) } },
                            onAdd = { pick(null) },
                        )
                        Tab.TRIPS -> HistoryScreen(data.trips, padding) { place -> pick(place) }
                        Tab.SETTINGS -> SettingsScreen(
                            data = data,
                            perms = perms,
                            contentPadding = padding,
                            onUpdate = { transform -> Repository.update { it.copy(settings = transform(it.settings)) } },
                            onTestSound = { alertModeText(tester.test(data.settings)).second },
                            onFix = { fix(it) },
                        )
                    }
                }
            }
        }
    }

    BackHandler(enabled = trip?.ringing == true || picking || showTrip || tab != Tab.HOME) {
        when {
            trip?.ringing == true -> Unit
            picking -> picking = false
            showTrip -> showTrip = false
            else -> tab = Tab.HOME
        }
    }
}

@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onPlus: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(30.dp))
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(rememberVectorPainter(Icons.Filled.Home), "Inicio", tab == Tab.HOME) { onTab(Tab.HOME) }
            NavItem(rememberVectorPainter(Icons.Filled.Star), "Favoritos", tab == Tab.FAVORITES) { onTab(Tab.FAVORITES) }
            Box(
                Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.inverseSurface).clickable(onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Add, "Nuevo destino", tint = White, modifier = Modifier.size(26.dp))
            }
            NavItem(painterResource(R.drawable.ic_history), "Viajes", tab == Tab.TRIPS) { onTab(Tab.TRIPS) }
            NavItem(rememberVectorPainter(Icons.Filled.Settings), "Ajustes", tab == Tab.SETTINGS) { onTab(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun NavItem(icon: Painter, label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Orange else MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (selected) Orange.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
