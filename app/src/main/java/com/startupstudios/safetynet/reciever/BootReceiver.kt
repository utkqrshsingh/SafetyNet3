package com.startupstudios.safetynet.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.service.LocationService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receiver that starts the LocationService after device boot
 * if the user was previously set as an active helper.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    @Inject
    lateinit var preferenceManager: PreferenceManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.d(TAG, "Device boot completed")

            scope.launch {
                try {
                    val isLoggedIn = preferenceManager.isLoggedIn.first()
                    val isHelper = preferenceManager.isHelper.first()
                    val wasHelperActive = preferenceManager.isHelperActive.first()

                    Log.d(TAG, "User state - LoggedIn: $isLoggedIn, IsHelper: $isHelper, WasActive: $wasHelperActive")

                    if (isLoggedIn && isHelper && wasHelperActive) {
                        // Restart location service
                        val serviceIntent = Intent(context, LocationService::class.java).apply {
                            action = LocationService.ACTION_START
                        }

                        try {
                            context.startForegroundService(serviceIntent)
                            Log.d(TAG, "LocationService started after boot")
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to start LocationService", e)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error checking user state", e)
                }
            }
        }
    }
}