package com.startupstudios.safetynet.service

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.SafetyNetApp
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.api.AuthApi
import com.startupstudios.safetynet.data.remote.dto.request.FcmTokenRequest
import com.startupstudios.safetynet.ui.helper.RespondToSOSActivity
import com.startupstudios.safetynet.ui.main.MainActivity
import com.startupstudios.safetynet.ui.sos.SOSActiveActivity
import com.startupstudios.safetynet.utils.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "FCMService"

        // Notification Types
        const val TYPE_SOS_ALERT = "sos_alert"
        const val TYPE_HELPER_ACCEPTED = "helper_accepted"
        const val TYPE_HELPER_ARRIVED = "helper_arrived"
        const val TYPE_HELPER_LOCATION = "helper_location"
        const val TYPE_SOS_CANCELLED = "sos_cancelled"
        const val TYPE_SOS_RESOLVED = "sos_resolved"
        const val TYPE_GENERAL = "general"
    }

    @Inject
    lateinit var preferenceManager: PreferenceManager

    @Inject
    lateinit var authApi: AuthApi

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM token received")

        serviceScope.launch {
            try {
                preferenceManager.saveFcmToken(token)

                // Update token on server if logged in
                try {
                    authApi.updateFcmToken(FcmTokenRequest(token))
                    Log.d(TAG, "FCM token updated on server")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to update FCM token on server", e)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error saving FCM token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        Log.d(TAG, "FCM message received from: ${message.from}")

        val data = message.data
        val notificationType = data["type"] ?: TYPE_GENERAL

        Log.d(TAG, "Notification type: $notificationType")

        when (notificationType) {
            TYPE_SOS_ALERT -> handleSOSAlert(data)
            TYPE_HELPER_ACCEPTED -> handleHelperAccepted(data)
            TYPE_HELPER_ARRIVED -> handleHelperArrived(data)
            TYPE_SOS_CANCELLED -> handleSOSCancelled(data)
            TYPE_SOS_RESOLVED -> handleSOSResolved(data)
            TYPE_GENERAL -> handleGeneralNotification(message)
            else -> handleGeneralNotification(message)
        }
    }

    // ==================== SOS Alert (For Helpers) ====================

    private fun handleSOSAlert(data: Map<String, String>) {
        val sosId = data["sos_id"] ?: return
        val sosType = data["sos_type"] ?: "emergency"
        val userName = data["user_name"] ?: "Someone"
        val distance = data["distance_km"] ?: "?"
        val address = data["address"] ?: ""
        val latitude = data["latitude"]
        val longitude = data["longitude"]

        Log.d(TAG, "SOS Alert: $sosId, Type: $sosType, Distance: ${distance}km")

        // Create intent to open respond activity
        val intent = Intent(this, RespondToSOSActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(Constants.Extra.SOS_ID, sosId)
            putExtra(Constants.Extra.SOS_TYPE, sosType)
            latitude?.let { putExtra(Constants.Extra.LATITUDE, it.toDouble()) }
            longitude?.let { putExtra(Constants.Extra.LONGITUDE, it.toDouble()) }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            sosId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Full screen intent for critical alerts
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            sosId.hashCode() + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sosTypeEmoji = getSOSTypeEmoji(sosType)
        val sosTypeName = getSOSTypeName(sosType)

        val notification = NotificationCompat.Builder(this, SafetyNetApp.HELPER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sos_alert)
            .setContentTitle("$sosTypeEmoji SOS Alert - $sosTypeName")
            .setContentText("$userName needs help! ($distance km away)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("$sosTypeEmoji EMERGENCY - $sosTypeName")
                    .bigText("$userName needs help!\n📍 Distance: $distance km\n📌 $address")
            )
            .setColor(ContextCompat.getColor(this, R.color.sos_red))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .setSound(getSOSAlertSound())
            .setVibrate(longArrayOf(0, 500, 200, 500, 200, 500, 200, 500))
            .addAction(
                R.drawable.ic_accept,
                "Respond Now",
                pendingIntent
            )
            .addAction(
                R.drawable.ic_decline,
                "Decline",
                createDeclineIntent(sosId)
            )
            .setTimeoutAfter(5 * 60 * 1000) // Auto dismiss after 5 minutes
            .build()

        showNotification(Constants.NotificationId.HELPER_ALERT + sosId.hashCode(), notification)
    }

    // ==================== Helper Accepted (For Victims) ====================

    private fun handleHelperAccepted(data: Map<String, String>) {
        val sosId = data["sos_id"] ?: return
        val helperName = data["helper_name"] ?: "A helper"
        val helperPhone = data["helper_phone"]
        val eta = data["eta_minutes"] ?: "?"
        val distance = data["distance_km"] ?: "?"

        Log.d(TAG, "Helper accepted: $helperName for SOS: $sosId")

        val intent = Intent(this, SOSActiveActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(Constants.Extra.SOS_ID, sosId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            sosId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Call helper action
        val callIntent = helperPhone?.let { phone ->
            Intent(Intent.ACTION_DIAL).apply {
                this.data = Uri.parse("tel:$phone")
            }
        }

        val callPendingIntent = callIntent?.let {
            PendingIntent.getActivity(
                this,
                sosId.hashCode() + 100,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notificationBuilder = NotificationCompat.Builder(this, SafetyNetApp.SOS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_helper_coming)
            .setContentTitle("✅ Help is on the way!")
            .setContentText("$helperName is coming. ETA: $eta min ($distance km away)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$helperName has accepted your SOS and is on the way.\n\n⏱️ ETA: $eta minutes\n📍 Distance: $distance km")
            )
            .setColor(ContextCompat.getColor(this, R.color.success_green))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 300, 150, 300))

        callPendingIntent?.let {
            notificationBuilder.addAction(
                R.drawable.ic_call,
                "Call Helper",
                it
            )
        }

        showNotification(Constants.NotificationId.SOS_ACTIVE + 1, notificationBuilder.build())
    }

    // ==================== Helper Arrived (For Victims) ====================

    private fun handleHelperArrived(data: Map<String, String>) {
        val sosId = data["sos_id"] ?: return
        val helperName = data["helper_name"] ?: "Your helper"

        Log.d(TAG, "Helper arrived: $helperName for SOS: $sosId")

        val intent = Intent(this, SOSActiveActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(Constants.Extra.SOS_ID, sosId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            sosId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, SafetyNetApp.SOS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_helper_arrived)
            .setContentTitle("🎉 Helper Has Arrived!")
            .setContentText("$helperName has arrived at your location")
            .setColor(ContextCompat.getColor(this, R.color.success_green))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()

        showNotification(Constants.NotificationId.SOS_ACTIVE + 2, notification)
    }

    // ==================== SOS Cancelled (For Helpers) ====================

    private fun handleSOSCancelled(data: Map<String, String>) {
        val sosId = data["sos_id"] ?: return
        val reason = data["reason"] ?: "The person cancelled the SOS"

        Log.d(TAG, "SOS cancelled: $sosId")

        // Cancel any existing notifications for this SOS
        NotificationManagerCompat.from(this).cancel(Constants.NotificationId.HELPER_ALERT + sosId.hashCode())

        val notification = NotificationCompat.Builder(this, SafetyNetApp.GENERAL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_info)
            .setContentTitle("SOS Cancelled")
            .setContentText(reason)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        showNotification(System.currentTimeMillis().toInt(), notification)
    }

    // ==================== SOS Resolved (For Helpers) ====================

    private fun handleSOSResolved(data: Map<String, String>) {
        val sosId = data["sos_id"] ?: return

        Log.d(TAG, "SOS resolved: $sosId")

        // Cancel notifications
        NotificationManagerCompat.from(this).cancel(Constants.NotificationId.HELPER_ALERT + sosId.hashCode())

        val notification = NotificationCompat.Builder(this, SafetyNetApp.GENERAL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_check_circle)
            .setContentTitle("✅ SOS Resolved")
            .setContentText("The emergency has been resolved. Thank you for your help!")
            .setColor(ContextCompat.getColor(this, R.color.success_green))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        showNotification(System.currentTimeMillis().toInt(), notification)
    }

    // ==================== General Notification ====================

    private fun handleGeneralNotification(message: RemoteMessage) {
        val notification = message.notification

        val title = notification?.title ?: message.data["title"] ?: "SafetyNet"
        val body = notification?.body ?: message.data["body"] ?: ""

        if (body.isEmpty()) return

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(this, SafetyNetApp.GENERAL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        showNotification(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }

    // ==================== Helper Functions ====================

    private fun showNotification(notificationId: Int, notification: android.app.Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        this,
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    NotificationManagerCompat.from(this).notify(notificationId, notification)
                }
            } else {
                NotificationManagerCompat.from(this).notify(notificationId, notification)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Notification permission not granted", e)
        }
    }

    private fun createDeclineIntent(sosId: String): PendingIntent {
        val intent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DECLINE_SOS
            putExtra(Constants.Extra.SOS_ID, sosId)
        }
        return PendingIntent.getBroadcast(
            this,
            sosId.hashCode() + 200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getSOSTypeEmoji(type: String): String {
        return when (type) {
            Constants.SOSType.MEDICAL -> "🏥"
            Constants.SOSType.ACCIDENT -> "🚗"
            Constants.SOSType.HARASSMENT -> "🚨"
            Constants.SOSType.FIRE -> "🔥"
            Constants.SOSType.THEFT -> "🦹"
            Constants.SOSType.VIOLENCE -> "⚠️"
            Constants.SOSType.NATURAL_DISASTER -> "🌊"
            else -> "🆘"
        }
    }

    private fun getSOSTypeName(type: String): String {
        return when (type) {
            Constants.SOSType.MEDICAL -> "Medical Emergency"
            Constants.SOSType.ACCIDENT -> "Accident"
            Constants.SOSType.HARASSMENT -> "Harassment"
            Constants.SOSType.FIRE -> "Fire"
            Constants.SOSType.THEFT -> "Theft"
            Constants.SOSType.VIOLENCE -> "Violence"
            Constants.SOSType.NATURAL_DISASTER -> "Natural Disaster"
            else -> "Emergency"
        }
    }

    private fun getSOSAlertSound(): Uri {
        // Use custom SOS alert sound if available, otherwise default alarm
        return try {
            Uri.parse("android.resource://${packageName}/${R.raw.sos_alert}")
        } catch (e: Exception) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }
    }
}