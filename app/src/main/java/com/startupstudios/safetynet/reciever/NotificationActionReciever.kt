package com.startupstudios.safetynet.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.utils.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles notification action button clicks
 */
@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "NotificationAction"

        const val ACTION_DECLINE_SOS = "com.startupstudios.safetynet.action.DECLINE_SOS"
        const val ACTION_CANCEL_SOS = "com.startupstudios.safetynet.action.CANCEL_SOS_NOTIFICATION"
        const val ACTION_CALL_EMERGENCY = "com.startupstudios.safetynet.action.CALL_EMERGENCY"
    }

    @Inject
    lateinit var helperRepository: HelperRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val sosId = intent.getStringExtra(Constants.Extra.SOS_ID)

        Log.d(TAG, "Action received: $action, SOS ID: $sosId")

        when (action) {
            ACTION_DECLINE_SOS -> {
                sosId?.let { handleDeclineSOS(context, it) }
            }
            ACTION_CANCEL_SOS -> {
                sosId?.let { cancelNotification(context, it) }
            }
            ACTION_CALL_EMERGENCY -> {
                callEmergencyNumber(context)
            }
        }
    }

    private fun handleDeclineSOS(context: Context, sosId: String) {
        scope.launch {
            try {
                helperRepository.declineSOS(sosId).first()
                Log.d(TAG, "SOS declined: $sosId")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decline SOS", e)
            }
        }

        // Cancel the notification
        cancelNotification(context, sosId)
    }

    private fun cancelNotification(context: Context, sosId: String) {
        NotificationManagerCompat.from(context)
            .cancel(Constants.NotificationId.HELPER_ALERT + sosId.hashCode())
    }

    private fun callEmergencyNumber(context: Context) {
        val callIntent = Intent(Intent.ACTION_DIAL).apply {
            data = android.net.Uri.parse("tel:${Constants.EmergencyNumbers.EMERGENCY}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(callIntent)
    }
}