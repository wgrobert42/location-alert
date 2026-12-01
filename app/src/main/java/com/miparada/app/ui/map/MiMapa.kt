package com.miparada.app.ui.map

import android.graphics.RectF
import android.util.Log
import android.view.Gravity
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.miparada.core.GeoJson
import com.miparada.core.LatLon
import com.miparada.core.MapStyle
import com.miparada.core.Place
import com.miparada.core.distanceMeters
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point
import kotlinx.coroutines.isActive

/**
 * The app's map. Draws the user (blue dot, or a live bus during a trip), the
 * destination, an animated alert radius and a dashed line between them. All
 * per-frame work (marker glide, pulse, radius) goes straight to the map, without
 * recomposing.
 */
@Composable
fun MiMapa(
    modifier: Modifier = Modifier,
    dark: Boolean,
    user: LatLon?,
    destination: LatLon? = null,
    radiusM: Double? = null,
    showRoute: Boolean = true,
    busMode: Boolean = false,
    interactive: Boolean = true,
    autoFrame: Boolean = true,
    frameKey: Any? = Unit,
    focusUserKey: Int = 0,
    paddingDp: Int = 56,
    bottomPaddingDp: Int = 0,
    onLongPress: ((LatLon) -> Unit)? = null,
    onBusStop: ((Place) -> Unit)? = null,
    onUserMovedMap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true) // so rounded corners, fades and scrolling clip the map correctly
            .logoEnabled(false)
            .compassEnabled(false)
        MapView(context, options).also { it.onCreate(null) }
    }
    val busImage = remember { busMarkerBitmap(context) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var framed by remember { mutableStateOf(false) }
    val longPress by rememberUpdatedState(onLongPress)
    val busStop by rememberUpdatedState(onBusStop)
    val userMoved by rememberUpdatedState(onUserMovedMap)

    val motion = remember { MarkerMotion() }
    val radius = remember { Animatable(0f) }
    val overlays = remember { MapOverlays() }
    motion.onFrame = overlays::pushUser

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            val state = lifecycle.currentState
            if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.setRotateGesturesEnabled(false)
            m.uiSettings.setTiltGesturesEnabled(false)
            m.uiSettings.setAttributionGravity(Gravity.BOTTOM or Gravity.START)
            m.addOnMapLongClickListener { ll ->
                val cb = longPress ?: return@addOnMapLongClickListener false
                cb(LatLon(ll.latitude, ll.longitude))
                true
            }
            m.addOnMapClickListener { ll ->
                val cb = busStop ?: return@addOnMapClickListener false
                val stop = runCatching { busStopAt(m, ll) }.getOrNull() ?: return@addOnMapClickListener false
                cb(stop)
                true
            }
            m.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) userMoved?.invoke()
            }
            map = m
        }
    }

    LaunchedEffect(map, dark) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromJson(MapStyle.build(dark)).withImage(MapStyle.BUS_IMAGE, busImage)) { s -> style = s }
    }

    LaunchedEffect(map, interactive) {
        map?.uiSettings?.setAllGesturesEnabled(interactive)
    }

    // Marker position glides between fixes.
    LaunchedEffect(user) {
        motion.moveTo(user)
    }

    // Radius grows from zero for a new destination and springs to new values.
    val lastDestination = remember { arrayOfNulls<LatLon>(1) }
    LaunchedEffect(destination, radiusM, showRoute) {
        overlays.destination = destination
        overlays.showRoute = showRoute
        if (radiusM == null || destination == null) {
            radius.snapTo(0f)
            lastDestination[0] = destination
            overlays.pushDestination(0f)
            return@LaunchedEffect
        }
        if (destination != lastDestination[0]) {
            radius.snapTo(0f)
            lastDestination[0] = destination
        }
        overlays.pushDestination(radius.value)
        radius.animateTo(radiusM.toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) {
            overlays.pushDestination(value)
        }
    }

    // When the style (re)loads, hand its sources to the overlay pusher and redraw everything.
    LaunchedEffect(style) {
        val s = style ?: run {
            overlays.detach() // a new style is loading; its sources come with it
            return@LaunchedEffect
        }
        overlays.attach(s)
        overlays.pushDestination(radius.value)
        overlays.pushUser(motion.current)
    }

    // Bus instead of the dot during a trip, with a pulsing orange halo.
    LaunchedEffect(style, busMode) {
        val s = style ?: return@LaunchedEffect
        Log.d(
            "MiParada",
            "busMode=$busMode layers: bus=${s.getLayer(MapStyle.BUS_LAYER) != null} dot=${s.getLayer(MapStyle.USER_DOT_LAYER) != null} " +
                "halo=${s.getLayer(MapStyle.USER_HALO_LAYER) != null} image=${s.getImage(MapStyle.BUS_IMAGE) != null}",
        )
        runCatching {
            s.getLayer(MapStyle.BUS_LAYER)?.setProperties(PropertyFactory.visibility(if (busMode) Property.VISIBLE else Property.NONE))
            s.getLayer(MapStyle.USER_DOT_LAYER)?.setProperties(PropertyFactory.visibility(if (busMode) Property.NONE else Property.VISIBLE))
        }
        val halo = s.getLayer(MapStyle.USER_HALO_LAYER) ?: return@LaunchedEffect
        if (!busMode) {
            runCatching {
                halo.setProperties(
                    PropertyFactory.circleRadius(18f),
                    PropertyFactory.circleOpacity(0.18f),
                    PropertyFactory.circleColor(if (dark) "#4C8DFF" else "#1A73E8"),
                )
            }
            return@LaunchedEffect
        }
        runCatching { halo.setProperties(PropertyFactory.circleColor("#FF6A00")) }
        // Pulse driven frame by frame: a ring that grows and fades every 1.7 s.
        while (isActive) {
            withFrameMillis { ms ->
                val t = FastOutSlowInEasing.transform((ms % 1_700L) / 1_700f)
                runCatching {
                    halo.setProperties(
                        PropertyFactory.circleRadius(22f + 24f * t),
                        PropertyFactory.circleOpacity(0.38f * (1f - t)),
                    )
                }
            }
        }
    }

    LaunchedEffect(map, frameKey, user != null, destination, autoFrame) {
        val m = map ?: return@LaunchedEffect
        if (!autoFrame) return@LaunchedEffect
        if (user == null && destination == null) {
            if (!framed) m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(40.4168, -3.7038), 5.0))
            return@LaunchedEffect
        }
        val animate = framed
        framed = true
        val u = motion.current ?: user
        mapView.post { frame(m, mapView, u, destination, paddingDp, bottomPaddingDp, animate) }
    }

    LaunchedEffect(map, focusUserKey) {
        val m = map ?: return@LaunchedEffect
        val u = motion.current ?: user
        if (focusUserKey == 0 || u == null) return@LaunchedEffect
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(u.lat, u.lon), 16.0), 700)
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private fun busStopAt(m: MapLibreMap, ll: LatLng): Place? {
    val pt = m.projection.toScreenLocation(ll)
    val r = 28f
    val feature = m.queryRenderedFeatures(RectF(pt.x - r, pt.y - r, pt.x + r, pt.y + r), MapStyle.BUS_STOP_LAYER)
        .firstOrNull() ?: return null
    val point = feature.geometry() as? Point ?: return null
    val name = listOf("name:es", "name").firstNotNullOfOrNull { key ->
        if (feature.hasProperty(key)) runCatching { feature.getStringProperty(key) }.getOrNull() else null
    }
    return Place(name ?: "Parada de autobús", "Parada de autobús", point.latitude(), point.longitude())
}

private fun frame(
    m: MapLibreMap,
    view: View,
    user: LatLon?,
    dest: LatLon?,
    paddingDp: Int,
    bottomPaddingDp: Int,
    animate: Boolean,
) {
    if (view.width == 0 || view.height == 0) return
    val density = view.resources.displayMetrics.density
    val pad = (paddingDp * density).toInt()
    val bottom = pad + (bottomPaddingDp * density).toInt()
    val update = when {
        user != null && dest != null && distanceMeters(user, dest) > 80 && pad * 2 < view.width && pad + bottom < view.height -> {
            val bounds = LatLngBounds.Builder()
                .include(LatLng(user.lat, user.lon))
                .include(LatLng(dest.lat, dest.lon))
                .build()
            CameraUpdateFactory.newLatLngBounds(bounds, pad, pad, pad, bottom)
        }
        dest != null -> CameraUpdateFactory.newLatLngZoom(LatLng(dest.lat, dest.lon), 15.5)
        user != null -> CameraUpdateFactory.newLatLngZoom(LatLng(user.lat, user.lon), 15.0)
        else -> return
    }
    if (animate) m.animateCamera(update, 900) else m.moveCamera(update)
}

/**
 * Writes the overlay sources directly. Called on every animation frame (bus glide,
 * radius spring), so it uses synchronous updates and never waits for recomposition.
 */
private class MapOverlays {
    private var user: GeoJsonSource? = null
    private var route: GeoJsonSource? = null
    private var dest: GeoJsonSource? = null
    private var radius: GeoJsonSource? = null
    private var userPos: LatLon? = null
    var destination: LatLon? = null
    var showRoute: Boolean = true

    fun attach(style: Style) {
        user = style.getSource(MapStyle.SOURCE_USER) as? GeoJsonSource
        route = style.getSource(MapStyle.SOURCE_ROUTE) as? GeoJsonSource
        dest = style.getSource(MapStyle.SOURCE_DEST) as? GeoJsonSource
        radius = style.getSource(MapStyle.SOURCE_RADIUS) as? GeoJsonSource
    }

    fun detach() {
        user = null
        route = null
        dest = null
        radius = null
    }

    fun pushUser(u: LatLon?) {
        userPos = u
        runCatching {
            user?.setGeoJsonSync(GeoJson.point(u))
            route?.setGeoJsonSync(if (showRoute) GeoJson.line(u, destination) else GeoJson.line(null, null))
        }.onFailure { Log.w("MiParada", "user overlay update failed", it) }
    }

    fun pushDestination(radiusM: Float) {
        runCatching {
            dest?.setGeoJsonSync(GeoJson.point(destination))
            radius?.setGeoJsonSync(GeoJson.circle(destination, if (radiusM > 1f) radiusM.toDouble() else null))
        }.onFailure { Log.w("MiParada", "destination overlay update failed", it) }
        pushUser(userPos)
    }
}
