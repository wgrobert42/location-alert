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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miparada.app.alarm.AlarmController
import com.miparada.app.data.Repository
import com.miparada.app.trip.AppVisibility
import com.miparada.app.trip.TripController
import com.miparada.app.trip.TripState
import com.miparada.app.trip.TripUi
import com.miparada.app.ui.CollectLocationWhileVisible
import com.miparada.app.ui.PermissionStatus
import com.miparada.app.ui.alarm.AlarmScreen
import com.miparada.app.ui.components.pressClickable
import com.miparada.app.ui.favorites.FavoritesScreen
import com.miparada.app.ui.history.HistoryScreen
import com.miparada.app.ui.home.HomeScreen
import com.miparada.app.ui.home.Notice
import com.miparada.app.ui.openAppSettings
import com.miparada.app.ui.openFullScreenSettings
import com.miparada.app.ui.openLocationSettings
import com.miparada.app.ui.openOverlaySettings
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

    override fun onResume() {
        super.onResume()
        AppVisibility.foreground.value = true
    }

    override fun onPause() {
        AppVisibility.foreground.value = false
        super.onPause()
    }
}

enum class Tab { HOME, FAVORITES, TRIPS, SETTINGS }

private enum class Screen { MAIN, PICKER, TRIP, ALARM }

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
    // Keeps the last trip on screen while its screen animates away after the trip ends.
    val lastTrip = remember { mutableStateOf<TripUi?>(null) }
    if (trip != null) lastTrip.value = trip
    LaunchedEffect(trip == null) { if (trip == null) showTrip = false }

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
        Fixable.OVERLAY -> openOverlaySettings(context)
        Fixable.BATTERY -> requestBatteryExemption(context)
    }

    val notices = buildList {
        if (!perms.location) add(Notice("Activa tu ubicación", "La necesito para saber cuándo te acercas a tu parada.", "Permitir") { fix(Fixable.LOCATION) })
        else if (!perms.locationOn) add(Notice("La ubicación del móvil está apagada", "Enciéndela para que pueda seguir tu viaje.", "Abrir ajustes") { fix(Fixable.LOCATION_ON) })
        if (!perms.notifications) add(Notice("Permite las notificaciones", "Sin ellas no verás la alarma con la pantalla bloqueada.", "Permitir") { fix(Fixable.NOTIFICATIONS) })
        else if (!perms.overlay) add(Notice("Alarma a pantalla completa sobre otras apps", "Para que el aviso tape la pantalla aunque estés en YouTube, WhatsApp o cualquier app.", "Permitir") { fix(Fixable.OVERLAY) })
        else if (!perms.fullScreen) add(Notice("Permite la alarma a pantalla completa", "Así la alarma se ve aunque el móvil esté bloqueado.", "Activar") { fix(Fixable.FULL_SCREEN) })
        if (!perms.batteryUnrestricted) add(Notice("Evita que Android pare el aviso", "Algunos móviles cierran las apps para ahorrar batería. Quita la restricción para Mi Parada.", "Quitar restricción") { fix(Fixable.BATTERY) })
    }.take(2)

    val screen = when {
        trip?.ringing == true -> Screen.ALARM
        picking -> Screen.PICKER
        showTrip && trip != null -> Screen.TRIP
        else -> Screen.MAIN
    }

    MiParadaTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val soft = spring<IntOffset>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                    when (targetState) {
                        Screen.ALARM -> (fadeIn(tween(260)) + scaleIn(spring(0.7f, Spring.StiffnessMediumLow), initialScale = 1.12f)) togetherWith
                            fadeOut(tween(200))
                        Screen.PICKER -> (slideInVertically(soft) { it / 3 } + fadeIn(tween(240))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.95f))
                        Screen.TRIP -> (scaleIn(spring(0.85f, Spring.StiffnessMediumLow), initialScale = 0.9f) + fadeIn(tween(260))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 1.04f))
                        Screen.MAIN -> (fadeIn(tween(280)) + scaleIn(spring(0.85f, Spring.StiffnessMediumLow), initialScale = 0.96f)) togetherWith
                            (slideOutVertically(soft) { it / 4 } + fadeOut(tween(200)))
                    }.using(SizeTransform(clip = false))
                },
                label = "screen",
            ) { target ->
                val shown = lastTrip.value
                when (target) {
                    Screen.ALARM -> if (shown != null) {
                        AlarmScreen(shown.active.destination, shown.snapshot?.remainingM, shown.arrivedAt ?: System.currentTimeMillis()) {
                            TripController.dismissAlarm(context)
                        }
                    }
                    Screen.PICKER -> PickerScreen(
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
                    Screen.TRIP -> if (shown != null) {
                        TripScreen(
                            trip = shown,
                            dark = dark,
                            onBack = { showTrip = false },
                            onCancel = {
                                TripController.cancel(context)
                                showTrip = false
                            },
                        )
                    }
                    Screen.MAIN -> Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = { BottomBar(tab, onTab = { tab = it }, onPlus = { pick(null) }) },
                    ) { padding ->
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val forward = targetState.ordinal > initialState.ordinal
                                val dir = if (forward) 1 else -1
                                val slide = spring<IntOffset>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                                (slideInHorizontally(slide) { w -> dir * w / 6 } + fadeIn(tween(240, delayMillis = 40))) togetherWith
                                    (slideOutHorizontally(slide) { w -> -dir * w / 6 } + fadeOut(tween(160)))
                            },
                            label = "tab",
                        ) { t ->
                            when (t) {
                                Tab.HOME -> HomeScreen(
                                    data = data,
                                    trip = trip,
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

private val NavSlots = listOf(Tab.HOME, Tab.FAVORITES, null, Tab.TRIPS, Tab.SETTINGS)

/**
 * Bottom bar: an orange pill slides with a spring to the chosen item, the icon pops,
 * and the colours cross-fade. The pill's position is read at layout time only.
 */
@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onPlus: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(30.dp))
                .padding(vertical = 8.dp),
        ) {
            val slot = maxWidth / NavSlots.size
            val pillWidth = 58.dp
            val target = slot * NavSlots.indexOf(tab) + (slot - pillWidth) / 2
            val pillX by animateDpAsState(target, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow), label = "pill")
            Box(
                Modifier
                    .offset { IntOffset(pillX.roundToPx(), 2.dp.roundToPx()) }
                    .size(pillWidth, 34.dp)
                    .clip(CircleShape)
                    .background(Orange.copy(alpha = 0.14f)),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                for (item in NavSlots) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        when (item) {
                            null -> PlusButton(onPlus)
                            Tab.HOME -> NavItem(rememberVectorPainter(Icons.Filled.Home), "Inicio", tab == item) { onTab(item) }
                            Tab.FAVORITES -> NavItem(rememberVectorPainter(Icons.Filled.Star), "Favoritos", tab == item) { onTab(item) }
                            Tab.TRIPS -> NavItem(painterResource(R.drawable.ic_history), "Viajes", tab == item) { onTab(item) }
                            Tab.SETTINGS -> NavItem(rememberVectorPainter(Icons.Filled.Settings), "Ajustes", tab == item) { onTab(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlusButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(54.dp)
            .pressClickable(shape = CircleShape, pressedScale = 0.86f, onClick = onClick)
            .background(MaterialTheme.colorScheme.inverseSurface),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, "Nuevo destino", tint = White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun NavItem(icon: Painter, label: String, selected: Boolean, onClick: () -> Unit) {
    val color by animateColorAsState(
        if (selected) Orange else MaterialTheme.colorScheme.onSurface,
        tween(260), label = "navColor",
    )
    val pop by animateFloatAsState(
        if (selected) 1.14f else 1f,
        spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow), label = "navPop",
    )
    val lift by animateDpAsState(if (selected) (-1).dp else 0.dp, spring(dampingRatio = 0.6f), label = "navLift")
    Column(
        Modifier
            .height(54.dp)
            .pressClickable(shape = RoundedCornerShape(16.dp), pressedScale = 0.9f, onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Icon(
                icon, label, tint = color,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = pop
                        scaleY = pop
                        translationY = lift.toPx()
                    },
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
