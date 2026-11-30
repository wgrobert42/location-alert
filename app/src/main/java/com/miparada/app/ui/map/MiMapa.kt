package com.miparada.app.ui.map

import android.graphics.RectF
import android.view.Gravity
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

/**
 * The app's map. Draws the user (blue dot), the destination (orange), the alert
 * radius and a dashed line between them. Re-frames only when [frameKey] changes,
 * on the first fix, or when [focusUserKey] changes (centre on the user).
 */
@Composable
fun MiMapa(
    modifier: Modifier = Modifier,
    dark: Boolean,
    user: LatLon?,
    destination: LatLon? = null,
    radiusM: Double? = null,
    showRoute: Boolean = true,
    interactive: Boolean = true,
    frameKey: Any? = Unit,
    focusUserKey: Int = 0,
    paddingDp: Int = 56,
    bottomPaddingDp: Int = 0,
    onLongPress: ((LatLon) -> Unit)? = null,
    onBusStop: ((Place) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true) // so rounded corners and scrolling clip the map correctly
            .logoEnabled(false)
            .compassEnabled(false)
        MapView(context, options).also { it.onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var framed by remember { mutableStateOf(false) }
    val longPress by rememberUpdatedState(onLongPress)
    val busStop by rememberUpdatedState(onBusStop)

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
            map = m
        }
    }

    LaunchedEffect(map, dark) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromJson(MapStyle.build(dark))) { s -> style = s }
    }

    LaunchedEffect(map, interactive) {
        map?.uiSettings?.setAllGesturesEnabled(interactive)
    }

    LaunchedEffect(style, user, destination, radiusM, showRoute) {
        val s = style ?: return@LaunchedEffect
        runCatching {
            (s.getSource(MapStyle.SOURCE_USER) as? GeoJsonSource)?.setGeoJson(GeoJson.point(user))
            (s.getSource(MapStyle.SOURCE_DEST) as? GeoJsonSource)?.setGeoJson(GeoJson.point(destination))
            (s.getSource(MapStyle.SOURCE_RADIUS) as? GeoJsonSource)?.setGeoJson(GeoJson.circle(destination, radiusM))
            (s.getSource(MapStyle.SOURCE_ROUTE) as? GeoJsonSource)
                ?.setGeoJson(if (showRoute) GeoJson.line(user, destination) else GeoJson.line(null, null))
        }
    }

    LaunchedEffect(map, frameKey, user != null, destination) {
        val m = map ?: return@LaunchedEffect
        if (user == null && destination == null) {
            if (!framed) m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(40.4168, -3.7038), 5.0))
            return@LaunchedEffect
        }
        val animate = framed
        framed = true
        mapView.post { frame(m, mapView, user, destination, paddingDp, bottomPaddingDp, animate) }
    }

    LaunchedEffect(map, focusUserKey) {
        val m = map ?: return@LaunchedEffect
        if (focusUserKey == 0 || user == null) return@LaunchedEffect
        m.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(user.lat, user.lon), 16.0), 600)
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
    if (animate) m.easeCamera(update, 700) else m.moveCamera(update)
}
