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
import com.miparada.core.TripRecord
import com.miparada.core.TripStatus
import com.miparada.core.TripTracker
import com.miparada.core.acceptFix
import com.miparada.core.distanceMeters
import com.miparada.core.updateIntervalMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** Foreground service that follows the user to the stop and fires the alarm. */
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
                finish(TripStatus.CANCELLED)
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                finish(TripStatus.COMPLETED)
                return START_NOT_STICKY
            }
        }
        val active = Repository.data.value.active
        if (active == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!promote(active)) {
            finish(TripStatus.CANCELLED)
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
            interval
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
            TripEvent.Arrived -> arrive(active)
        }
    }

    private fun arrive(active: ActiveTrip) {
        trackJob?.cancel()
        trackJob = null
        TripState.ui.update { it?.copy(ringing = true) }
        alarm.start(active.destination, Repository.data.value.settings)
    }

    private fun updateNotification(active: ActiveTrip, snapshot: com.miparada.core.TripSnapshot) {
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
        val place = Repository.data.value.active?.destination
        finish(TripStatus.COMPLETED)
        if (place != null) Notifications.post(this, Notifications.ID_ALERT + 1, Notifications.arrived(this, place))
    }

    private fun finish(status: TripStatus) {
        val covered = firstFix?.let { a -> lastFix?.let { b -> distanceMeters(a.pos, b.pos) } } ?: 0.0
        reset()
        tracker = null
        val active = Repository.data.value.active
        if (active != null) {
            val record = TripRecord(
                id = UUID.randomUUID().toString(),
                origin = active.origin,
                destination = active.destination,
                startedAt = active.startedAt,
                endedAt = System.currentTimeMillis(),
                distanceM = covered,
                status = status,
                favoriteLabel = active.favoriteLabel,
            )
            Repository.update { it.copy(active = null, trips = it.trips + record) }
        }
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
