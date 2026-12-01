package com.miparada.app.alarm

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.miparada.app.trip.AppVisibility
import com.miparada.app.trip.Notifications
import com.miparada.app.trip.TripService
import com.miparada.core.AlertPlan
import com.miparada.core.Place
import com.miparada.core.RingerMode
import com.miparada.core.Settings
import com.miparada.core.SoundRoute
import com.miparada.core.planAlert

/** Sound + vibration for the pre-alert and the arrival alarm, following [planAlert]. */
class AlarmController(private val context: Context, private val onAutoStop: () -> Unit = {}) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var player: ChimePlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val overlay = AlarmOverlay(context)
    private val autoStop = Runnable {
        stop()
        onAutoStop()
    }

    fun ringerMode(): RingerMode = when (audio.ringerMode) {
        AudioManager.RINGER_MODE_NORMAL -> RingerMode.NORMAL
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        else -> RingerMode.SILENT
    }

    fun headphones(): AudioDeviceInfo? {
        val types = mutableSetOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
        if (Build.VERSION.SDK_INT >= 31) types += AudioDeviceInfo.TYPE_BLE_HEADSET
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in types }
    }

    fun plan(settings: Settings): AlertPlan = planAlert(ringerMode(), headphones() != null, settings.vibrateWhenSilent)

    fun preAlert(place: Place, settings: Settings) {
        if (plan(settings).vibrate) vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE))
        Notifications.post(context, Notifications.ID_ALERT, Notifications.preAlert(context, place))
    }

    fun start(place: Place, settings: Settings, remainingM: Double?, arrivedAt: Long) {
        stop()
        val plan = plan(settings)
        acquireWakeLock()
        // In another app: draw the alarm over it (no banner on top of it).
        // Locked or screen off: the notification's full-screen intent shows the alarm.
        // App open: the app shows it.
        val overlaid = shouldOverlay() && overlay.show(place, remainingM, arrivedAt) {
            context.startService(TripService.intent(context, TripService.ACTION_DISMISS))
        }
        if (!overlaid) Notifications.post(context, Notifications.ID_ALERT, Notifications.alarm(context, place))
        if (plan.vibrate) vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 1))
        player = ChimePlayer(context, plan.sound, if (plan.sound == SoundRoute.HEADPHONES) headphones() else null)
            .also { it.start() }
        handler.postDelayed(autoStop, AUTO_STOP_MS)
    }

    /** "Probar sonido" in settings: one short run of exactly what the alarm would do now. */
    fun test(settings: Settings): AlertPlan {
        stop()
        val plan = plan(settings)
        if (plan.vibrate) vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 400, 500), -1))
        player = ChimePlayer(context, plan.sound, if (plan.sound == SoundRoute.HEADPHONES) headphones() else null)
            .also { it.start(loops = 2) }
        return plan
    }

    private fun shouldOverlay(): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return android.provider.Settings.canDrawOverlays(context) &&
            power.isInteractive && !keyguard.isKeyguardLocked && !AppVisibility.foreground.value
    }

    fun stop() {
        handler.removeCallbacks(autoStop)
        overlay.hide()
        vibrator.cancel()
        player?.stop()
        player = null
        Notifications.cancel(context, Notifications.ID_ALERT)
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun vibrate(effect: VibrationEffect) {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    private fun acquireWakeLock() {
        val pm = context.getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MiParada:alarm").apply {
            setReferenceCounted(false)
            acquire(AUTO_STOP_MS + 10_000)
        }
    }

    companion object {
        const val AUTO_STOP_MS = 60_000L
    }
}
