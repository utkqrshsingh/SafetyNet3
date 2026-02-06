package com.startupstudios.safetynet.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.SafetyNetApp
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.firebase.FirestoreManager
import com.startupstudios.safetynet.data.remote.websocket.SocketManager
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.utils.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class LocationService : Service() {

    companion object {
        private const val TAG = "LocationService"

        const val ACTION_START = "com.startupstudios.safetynet.action.START_LOCATION_SERVICE"
        const val ACTION_STOP = "com.startupstudios.safetynet.action.STOP_LOCATION_SERVICE"

        var isRunning = false
            private set
    }

    @Inject
    lateinit var fusedLocationClient: FusedLocationProviderClient

    @Inject
    lateinit var helperRepository: HelperRepository

    @Inject
    lateinit var socketManager: SocketManager

    @Inject
    lateinit var preferenceManager: PreferenceManager

    @Inject
    lateinit var firestoreManager: FirestoreManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var currentLocation: Location? = null

    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
        Constants.Location.HELPER_UPDATE_INTERVAL
    ).apply {
        setMinUpdateIntervalMillis(15000L)
        setMaxUpdateDelayMillis(60000L)
        setWaitForAccurateLocation(false)
    }.build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                currentLocation = location
                onLocationUpdate(location)
            }
        }

        override fun onLocationAvailability(availability: LocationAvailability) {
            if (!availability.isLocationAvailable) {
                Log.w(TAG, "Location not available")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "LocationService created")
        connectSocket()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForegroundService()
                startLocationUpdates()
            }
        }
        return START_STICKY
    }

    private fun startForegroundService() {
        val notification = createNotification()
        startForeground(Constants.NotificationId.LOCATION_SERVICE, notification)
        isRunning = true
        Log.d(TAG, "LocationService started in foreground")
    }

    private fun createNotification(): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SafetyNetApp.LOCATION_CHANNEL_ID)
            .setContentTitle("🟢 SafetyNet Helper Active")
            .setContentText("You're available to help others nearby")
            .setSmallIcon(R.drawable.ic_helper_active)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_stop,
                "Go Offline",
                stopPendingIntent
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "Location permission not granted")
            stopSelf()
            return
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                currentLocation = it
                onLocationUpdate(it)
            }
        }

        Log.d(TAG, "Location updates started")
    }

    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        Log.d(TAG, "Location updates stopped")
    }

    private fun onLocationUpdate(location: Location) {
        serviceScope.launch {
            try {
                // Update via REST API
                helperRepository.updateHelperLocation(
                    latitude = location.latitude,
                    longitude = location.longitude
                )

                // Update via Firestore for real-time
                val userId = preferenceManager.getUserId() ?: return@launch
                firestoreManager.updateHelperLocation(
                    helperId = userId,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    isAvailable = true
                )

                // Also emit via socket for real-time updates
                socketManager.emitHelperLocation(location.latitude, location.longitude)

                Log.d(TAG, "Location updated: ${location.latitude}, ${location.longitude}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update location", e)
            }
        }
    }

    private fun connectSocket() {
        serviceScope.launch {
            try {
                socketManager.connect()
                Log.d(TAG, "Socket connected")
            } catch (e: Exception) {
                Log.e(TAG, "Socket connection failed", e)
            }
        }
    }

    private fun disconnectSocket() {
        socketManager.disconnect()
    }

    private fun updateAvailabilityOffline() {
        serviceScope.launch {
            try {
                currentLocation?.let { location ->
                    helperRepository.updateAvailability(
                        isAvailable = false,
                        latitude = location.latitude,
                        longitude = location.longitude
                    ).first()

                    // Update Firestore
                    val userId = preferenceManager.getUserId() ?: return@launch
                    firestoreManager.updateHelperLocation(
                        helperId = userId,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        isAvailable = false
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update availability", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        stopLocationUpdates()
        updateAvailabilityOffline()
        disconnectSocket()
        serviceScope.cancel()
        Log.d(TAG, "LocationService destroyed")
    }
}