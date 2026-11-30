package com.miparada.app

import android.app.Application
import com.miparada.app.data.Repository
import com.miparada.app.trip.Notifications
import org.maplibre.android.MapLibre

class MiParadaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repository.init(this)
        MapLibre.getInstance(this)
        Notifications.createChannels(this)
    }
}
