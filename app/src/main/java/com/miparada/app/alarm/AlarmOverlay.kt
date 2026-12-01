package com.miparada.app.alarm

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.miparada.app.data.Repository
import com.miparada.app.ui.alarm.AlarmScreen
import com.miparada.app.ui.theme.MiParadaTheme
import com.miparada.core.Place

/**
 * The alarm drawn over whatever app the user is in ("Mostrar sobre otras apps"),
 * so it really fills the screen while the phone is in use.
 */
class AlarmOverlay(private val context: Context) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null

    fun show(place: Place, remainingM: Double?, arrivedAt: Long, onDismiss: () -> Unit): Boolean {
        if (view != null) return true
        return runCatching {
            val o = OverlayOwner().also { it.start() }
            val v = ComposeView(context).apply {
                setViewTreeLifecycleOwner(o)
                setViewTreeSavedStateRegistryOwner(o)
                setContent {
                    val dark = when (Repository.data.value.settings.theme) {
                        "light" -> false
                        "dark" -> true
                        else -> isSystemInDarkTheme()
                    }
                    MiParadaTheme(dark) { AlarmScreen(place, remainingM, arrivedAt, onDismiss) }
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                if (Build.VERSION.SDK_INT >= 28) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                // Draw under the status and navigation bars too: truly edge to edge.
                if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            }
            windowManager.addView(v, params)
            view = v
            owner = o
        }.isSuccess
    }

    fun hide() {
        view?.let { runCatching { windowManager.removeViewImmediate(it) } }
        owner?.stop()
        view = null
        owner = null
    }
}

/** Minimal lifecycle + saved-state owner so Compose can run in a window without an activity. */
private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    fun start() {
        controller.performAttach()
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
