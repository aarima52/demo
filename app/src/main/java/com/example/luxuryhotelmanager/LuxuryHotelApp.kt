package com.example.luxuryhotelmanager

import android.app.Application
import com.example.luxuryhotelmanager.notification.NotificationHelper

class LuxuryHotelApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        NotificationHelper.scheduleDaily(this)
    }

    companion object {
        lateinit var instance: LuxuryHotelApp
            private set
    }
}
