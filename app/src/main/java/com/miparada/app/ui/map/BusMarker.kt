package com.miparada.app.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.core.content.ContextCompat
import com.miparada.app.R
import com.miparada.core.LatLon
import com.miparada.core.distanceMeters
import com.miparada.core.lerp

/** The bus that replaces the blue dot during a trip: white bus on an orange disc with a white rim. */
fun busMarkerBitmap(context: Context): Bitmap {
    val d = context.resources.displayMetrics.density
    val size = (46 * d).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = size / 2f
    paint.color = 0x40000000
    canvas.drawCircle(r, r + 1.5f * d, r - 2f * d, paint)
    paint.color = 0xFFFFFFFF.toInt()
    canvas.drawCircle(r, r, r - 2.5f * d, paint)
    paint.color = 0xFFFF6A00.toInt()
    canvas.drawCircle(r, r, r - 5f * d, paint)
    val icon = ContextCompat.getDrawable(context, R.drawable.ic_bus)!!.mutate()
    icon.setTint(0xFFFFFFFF.toInt())
    val pad = (12.5f * d).toInt()
    icon.setBounds(pad, pad, size - pad, size - pad)
    icon.draw(canvas)
    return bitmap
}

/**
 * Smooth marker motion: each new fix starts a linear glide from where the marker is
 * now to the new position, lasting as long as the gap between fixes, so the bus never
 * jumps and never stops between readings. Every animation frame is pushed straight to
 * [onFrame] (no state observation in between), so the map moves on every frame.
 */
class MarkerMotion {
    var onFrame: ((LatLon?) -> Unit)? = null
    private var from: LatLon? = null
    private var to: LatLon? = null
    private val progress = Animatable(1f)
    private var lastAt = 0L

    val current: LatLon?
        get() {
            val b = to ?: return null
            val a = from ?: return b
            return lerp(a, b, progress.value.toDouble())
        }

    suspend fun moveTo(target: LatLon?) {
        if (target == null) {
            from = null
            to = null
            onFrame?.invoke(null)
            return
        }
        val now = SystemClock.uptimeMillis()
        val start = current
        // A big jump (first fix, GPS reset) is shown directly instead of sliding across the city.
        from = if (start == null || distanceMeters(start, target) > 1_500) target else start
        to = target
        val duration = (now - lastAt).coerceIn(250L, 1_500L).toInt()
        lastAt = now
        progress.snapTo(0f)
        onFrame?.invoke(current)
        progress.animateTo(1f, tween(duration, easing = LinearEasing)) { onFrame?.invoke(current) }
    }
}
