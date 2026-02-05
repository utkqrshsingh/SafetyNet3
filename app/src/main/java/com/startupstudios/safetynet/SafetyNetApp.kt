package com.startupstudios.safetynet

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SafetyNetApp : Application() {

    companion object {
        const val SOS_CHANNEL_ID = "sos_alerts_channel"
        const val HELPER_CHANNEL_ID = "helper_alerts_channel"
        const val LOCATION_CHANNEL_ID = "location_service_channel"
        const val GENERAL_CHANNEL_ID = "general_channel"

        lateinit var instance: SafetyNetApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // SOS Alert Channel - Critical Priority
            val sosChannel = NotificationChannel(
                SOS_CHANNEL_ID,
                "SOS Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical emergency SOS alerts"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }

            // Helper Alert Channel - High Priority
            val helperChannel = NotificationChannel(
                HELPER_CHANNEL_ID,
                "Helper Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for nearby SOS requests when you're a helper"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                setShowBadge(true)
            }

            // Location Service Channel - Low Priority
            val locationChannel = NotificationChannel(
                LOCATION_CHANNEL_ID,
                "Location Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background location tracking for helper availability"
                setShowBadge(false)
            }

            // General Channel
            val generalChannel = NotificationChannel(
                GENERAL_CHANNEL_ID,
                "General",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General app notifications"
            }

            notificationManager.createNotificationChannels(
                listOf(sosChannel, helperChannel, locationChannel, generalChannel)
            )
        }
    }
}