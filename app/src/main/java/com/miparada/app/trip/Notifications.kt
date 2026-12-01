package com.miparada.app.trip

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.miparada.app.MainActivity
import com.miparada.app.R
import com.miparada.app.alarm.AlarmActivity
import com.miparada.core.ActiveTrip
import com.miparada.core.Place
import com.miparada.core.TripSnapshot
import com.miparada.core.formatDistance
import com.miparada.core.formatDuration
import com.miparada.core.formatEta

object Notifications {
    const val CH_TRIP = "trip"
    const val CH_ALERT = "alert"
    const val ID_TRIP = 1
    const val ID_ALERT = 2

    private const val ORANGE = 0xFFFF6A00.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_TRIP, "Viaje en curso", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Distancia que falta hasta tu parada"
                setShowBadge(false)
            },
        )
        // The app plays its own sound and vibration (respecting the phone's mode), so the channel stays mute.
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "Avisos de parada", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Preaviso y alarma al llegar a tu parada"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    fun canPost(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, id: Int, notification: Notification) {
        if (canPost(context)) context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    fun cancel(context: Context, id: Int) = context.getSystemService(NotificationManager::class.java).cancel(id)

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceAction(context: Context, action: String, code: Int) = PendingIntent.getService(
        context, code, TripService.intent(context, action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun trip(context: Context, active: ActiveTrip, snapshot: TripSnapshot?): Notification {
        val title = "Te aviso a ${formatDistance(active.radiusM.toDouble())} de ${active.destination.name}"
        val text = when {
            snapshot == null -> "Buscando tu ubicación…"
            snapshot.arrived -> "¡Has llegado! Viaje completado"
            else -> buildString {
                append("Faltan ${formatDistance(snapshot.remainingM)}")
                snapshot.etaSeconds?.let { append(" · ${formatEta(it)}") }
            }
        }
        return NotificationCompat.Builder(context, CH_TRIP)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setColor(ORANGE)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context))
            .setProgress(100, ((snapshot?.progress ?: 0f) * 100).toInt(), snapshot == null)
            .addAction(0, "Cancelar", serviceAction(context, TripService.ACTION_CANCEL, 11))
            .build()
    }

    fun preAlert(context: Context, place: Place): Notification =
        NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setColor(ORANGE)
            .setContentTitle("Prepárate, ya casi llegas")
            .setContentText("${place.name} en aproximadamente un minuto")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setTimeoutAfter(90_000)
            .setContentIntent(openApp(context))
            .build()

    fun alarm(context: Context, place: Place): Notification {
        val fullScreen = PendingIntent.getActivity(
            context, 21,
            Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setColor(ORANGE)
            .setContentTitle("¡Tu parada!")
            .setContentText("Estás llegando a ${place.name}")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .addAction(0, "Ya voy", serviceAction(context, TripService.ACTION_DISMISS, 12))
            .build()
    }

    fun arrived(context: Context, place: Place): Notification =
        NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setColor(ORANGE)
            .setContentTitle("Has llegado a ${place.name}")
            .setContentText("Viaje completado. La alarma se apagó sola.")
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
}
