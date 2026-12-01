package com.miparada.app.ui.map

import android.graphics.RectF
import android.util.Log
import android.view.Gravity
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
    val currentDestination by rememberUpdatedState(destination)
    val currentShowRoute by rememberUpdatedState(showRoute)

    val motion = remember { MarkerMotion() }
    val radius = remember { Animatable(0f) }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseT = pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_700, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulseT",
    )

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
    LaunchedEffect(destination, radiusM) {
        if (radiusM == null || destination == null) {
            radius.snapTo(0f)
            lastDestination[0] = destination
            return@LaunchedEffect
        }
        if (destination != lastDestination[0]) {
            radius.snapTo(0f)
            lastDestination[0] = destination
        }
        radius.animateTo(radiusM.toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow))
    }

    // Per-frame map updates, outside composition.
    LaunchedEffect(style) {
        val s = style ?: return@LaunchedEffect
        val userSrc = s.getSource(MapStyle.SOURCE_USER) as? GeoJsonSource
        val routeSrc = s.getSource(MapStyle.SOURCE_ROUTE) as? GeoJsonSource
        var n = 0
        Log.d("MiParada", "overlay collector start: userSrc=${userSrc != null} routeSrc=${routeSrc != null}")
        snapshotFlow { Triple(motion.current, currentDestination, currentShowRoute) }.collect { (u, d, route) ->
            // Synchronous: these change every frame, and async updates would keep replacing
            // each other before any is applied, so the bus would never be drawn.
            runCatching {
                userSrc?.setGeoJsonSync(GeoJson.point(u))
                routeSrc?.setGeoJsonSync(if (route) GeoJson.line(u, d) else GeoJson.line(null, null))
            }.onFailure { Log.w("MiParada", "user overlay update failed", it) }
            if (n++ % 60 == 0) {
                val uf = runCatching { userSrc?.querySourceFeatures(null)?.size }.getOrNull()
                val rf = runCatching { routeSrc?.querySourceFeatures(null)?.size }.getOrNull()
                Log.d("MiParada", "overlay #$n u=$u d=$d route=$route busMode=$busMode userFeatures=$uf routeFeatures=$rf")
            }
        }
    }
    LaunchedEffect(style) {
        val s = style ?: return@LaunchedEffect
        val destSrc = s.getSource(MapStyle.SOURCE_DEST) as? GeoJsonSource
        val radiusSrc = s.getSource(MapStyle.SOURCE_RADIUS) as? GeoJsonSource
        snapshotFlow { currentDestination to radius.value }.collect { (d, r) ->
            runCatching {
                destSrc?.setGeoJsonSync(GeoJson.point(d))
                radiusSrc?.setGeoJsonSync(GeoJson.circle(d, if (r > 1f) r.toDouble() else null))
            }.onFailure { Log.w("MiParada", "destination overlay update failed", it) }
        }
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
        snapshotFlow { pulseT.value }.collect { t ->
            runCatching {
                halo.setProperties(
                    PropertyFactory.circleRadius(22f + 24f * t),
                    PropertyFactory.circleOpacity(0.38f * (1f - t)),
                )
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
