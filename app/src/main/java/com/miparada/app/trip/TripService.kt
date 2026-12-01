package com.miparada.app.trip

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.miparada.app.alarm.AlarmController
import com.miparada.app.data.Repository
import com.miparada.app.location.LocationSource
import com.miparada.app.search.PlaceSearch
import com.miparada.core.ActiveTrip
import com.miparada.core.Fix
import com.miparada.core.TripEvent
import com.miparada.core.TripSnapshot
import com.miparada.core.TripStatus
import com.miparada.core.TripTracker
import com.miparada.core.acceptFix
import com.miparada.core.distanceMeters
import com.miparada.core.finishTrip
import com.miparada.core.updateIntervalMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.min

/**
 * Foreground service that follows the user to the stop. On arrival the trip is saved
 * as completed straight away (nothing to tap) and the alarm plays for up to a minute.
 */
class TripService : LifecycleService() {
    private lateinit var location: LocationSource
    private lateinit var alarm: AlarmController
    private var trackJob: Job? = null
    private var tracker: TripTracker? = null
    private var firstFix: Fix? = null
    private var lastFix: Fix? = null
    private val interval = MutableStateFlow(5_000L)
    private var lastNotificationText: String? = null

    override fun onCreate() {
        super.onCreate()
        location = LocationSource(this)
        alarm = AlarmController(this) { onAlarmTimedOut() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelTrip()
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                endAlarm()
                return START_NOT_STICKY
            }
        }
        val active = Repository.data.value.active
        if (active == null) {
            if (TripState.ui.value?.ringing != true) stopSelf()
            return START_NOT_STICKY
        }
        if (!promote(active)) {
            cancelTrip()
            return START_NOT_STICKY
        }
        // A fresh start (new destination) resets everything; a system restart resumes.
        if (intent?.action == ACTION_START || trackJob == null) {
            reset()
            begin(active)
        }
        return START_STICKY
    }

    private fun promote(active: ActiveTrip): Boolean = runCatching {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, Notifications.ID_TRIP, Notifications.trip(this, active, null), type)
    }.isSuccess

    private fun reset() {
        trackJob?.cancel()
        trackJob = null
        alarm.stop()
        tracker = null
        firstFix = null
        lastFix = null
        lastNotificationText = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun begin(active: ActiveTrip) {
        val settings = Repository.data.value.settings
        tracker = TripTracker(active.destination.latLon, active.radiusM.toDouble(), settings.preAlert)
        TripState.ui.value = TripUi(active, plan = alarm.plan(settings))
        interval.value = 5_000L
        trackJob = lifecycleScope.launch {
            // While a screen is showing the trip, ask for a fix every second so the bus moves live.
            combine(interval, AppVisibility.foreground) { policy, visible -> if (visible) min(policy, LIVE_INTERVAL_MS) else policy }
                .distinctUntilChanged()
                .flatMapLatest { location.updates(it) }
                .filter { acceptFix(it, lastFix, System.currentTimeMillis()) }
                .collect { onFix(active, it) }
        }
    }

    private fun onFix(active: ActiveTrip, fix: Fix) {
        val t = tracker ?: return
        if (firstFix == null) {
            firstFix = fix
            resolveOrigin(fix)
        }
        lastFix = fix
        LiveLocation.fix.value = fix
        val events = t.onFix(fix)
        val snapshot = t.snapshot ?: return
        val settings = Repository.data.value.settings
        TripState.ui.update { it?.copy(snapshot = snapshot, fix = fix, plan = alarm.plan(settings)) }
        interval.value = updateIntervalMs(snapshot.remainingM)
        updateNotification(active, snapshot)
        for (event in events) when (event) {
            TripEvent.PreAlert -> alarm.preAlert(active.destination, settings)
            TripEvent.Arrived -> arrive(active, snapshot)
        }
    }

    /** Inside the radius: the trip is over. Save it, stop tracking, ring. */
    private fun arrive(active: ActiveTrip, snapshot: TripSnapshot) {
        val now = System.currentTimeMillis()
        val covered = coveredMeters()
        trackJob?.cancel()
        trackJob = null
        Repository.update { finishTrip(it, TripStatus.COMPLETED, now, covered, UUID.randomUUID().toString()) }
        TripState.ui.update { it?.copy(ringing = true, arrivedAt = now) }
        Notifications.post(this, Notifications.ID_TRIP, Notifications.trip(this, active, snapshot))
        alarm.start(active.destination, Repository.data.value.settings, snapshot.remainingM, now)
    }

    private fun coveredMeters(): Double =
        firstFix?.let { a -> lastFix?.let { b -> distanceMeters(a.pos, b.pos) } } ?: 0.0

    private fun updateNotification(active: ActiveTrip, snapshot: TripSnapshot) {
        val n = Notifications.trip(this, active, snapshot)
        val text = n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString()
        if (text != lastNotificationText) {
            lastNotificationText = text
            Notifications.post(this, Notifications.ID_TRIP, n)
        }
    }

    private fun resolveOrigin(fix: Fix) {
        lifecycleScope.launch {
            val place = runCatching { PlaceSearch.reverse(this@TripService, fix.pos) }.getOrNull() ?: return@launch
            Repository.update { d -> d.active?.let { d.copy(active = it.copy(origin = place.name)) } ?: d }
        }
    }

    private fun onAlarmTimedOut() {
        val place = TripState.ui.value?.active?.destination
        endAlarm()
        if (place != null) Notifications.post(this, Notifications.ID_ALERT + 1, Notifications.arrived(this, place))
    }

    /** User cancelled before arriving (or the trip could not start). */
    private fun cancelTrip() {
        val covered = coveredMeters()
        Repository.update { finishTrip(it, TripStatus.CANCELLED, System.currentTimeMillis(), covered, UUID.randomUUID().toString()) }
        stopEverything()
    }

    /** The alarm is over (dismissed or timed out); the trip was already saved on arrival. */
    private fun endAlarm() = stopEverything()

    private fun stopEverything() {
        reset()
        TripState.ui.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        alarm.stop()
        trackJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.miparada.app.action.START"
        const val ACTION_CANCEL = "com.miparada.app.action.CANCEL"
        const val ACTION_DISMISS = "com.miparada.app.action.DISMISS"
        private const val LIVE_INTERVAL_MS = 1_000L

        fun intent(context: Context, action: String) = Intent(context, TripService::class.java).setAction(action)

        fun start(context: Context) = ContextCompat.startForegroundService(context, intent(context, ACTION_START))

        fun cancel(context: Context) {
            context.startService(intent(context, ACTION_CANCEL))
        }

        fun dismiss(context: Context) {
            context.startService(intent(context, ACTION_DISMISS))
        }
    }
}
