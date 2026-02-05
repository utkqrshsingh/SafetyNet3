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
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.SafetyNetApp
import com.startupstudios.safetynet.data.remote.websocket.LocationUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSStatusEvent
import com.startupstudios.safetynet.data.remote.websocket.SocketManager
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.ui.helper.RespondToSOSActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.LocationUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import javax.inject.Inject

/**
 * Foreground service that runs when a helper is responding to an SOS.
 * Tracks the helper's location and sends updates to the victim.
 */
@AndroidEntryPoint
class HelperResponseService : Service() {

    companion object {
        private const val TAG = "HelperResponseService"

        const val ACTION_START_RESPONSE = "com.startupstudios.safetynet.action.START_HELPER_RESPONSE"
        const val ACTION_STOP_RESPONSE = "com.startupstudios.safetynet.action.STOP_HELPER_RESPONSE"
        const val ACTION_MARK_ARRIVED = "com.startupstudios.safetynet.action.MARK_ARRIVED"

        var isRunning = false
            private set
        var activeSosId: String? = null
            private set
    }

    @Inject
    lateinit var fusedLocationClient: FusedLocationProviderClient

    @Inject
    lateinit var helperRepository: HelperRepository

    @Inject
    lateinit var socketManager: SocketManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sosId: String? = null
    private var victimLatitude: Double = 0.0
    private var victimLongitude: Double = 0.0
    private var currentLocation: Location? = null
    private var hasArrived = false

    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        Constants.Location.UPDATE_INTERVAL
    ).apply {
        setMinUpdateIntervalMillis(Constants.Location.FASTEST_INTERVAL)
        setWaitForAccurateLocation(true)
    }.build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                currentLocation = location
                onLocationUpdate(location)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "HelperResponseService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RESPONSE -> {
                sosId = intent.getStringExtra(Constants.Extra.SOS_ID)
                victimLatitude = intent.getDoubleExtra(Constants.Extra.LATITUDE, 0.0)
                victimLongitude = intent.getDoubleExtra(Constants.Extra.LONGITUDE, 0.0)

                if (sosId.isNullOrEmpty()) {
                    Log.e(TAG, "SOS ID is required")
                    stopSelf()
                    return START_NOT_STICKY
                }

                activeSosId = sosId
                startResponseService()
            }
            ACTION_STOP_RESPONSE -> {
                stopResponseService()
            }
            ACTION_MARK_ARRIVED -> {
                markAsArrived()
            }
        }
        return START_STICKY
    }

    private fun startResponseService() {
        val notification = createNotification()
        startForeground(Constants.NotificationId.HELPER_ALERT, notification)
        isRunning = true

        // Connect and join room
        serviceScope.launch {
            if (!socketManager.isConnected()) {
                socketManager.connect()
            }
            sosId?.let { socketManager.joinSOSRoom(it) }
        }

        startLocationUpdates()
        observeUpdates()

        Log.d(TAG, "Helper response started for SOS: $sosId")
    }

    private fun stopResponseService() {
        sosId?.let { socketManager.leaveSOSRoom(it) }
        stopLocationUpdates()
        stopForeground(STOP_FOREGROUND_REMOVE)
        isRunning = false
        activeSosId = null
        stopSelf()
        Log.d(TAG, "Helper response service stopped")
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, RespondToSOSActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(Constants.Extra.SOS_ID, sosId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val arrivedIntent = Intent(this, HelperResponseService::class.java).apply {
            action = ACTION_MARK_ARRIVED
        }
        val arrivedPendingIntent = PendingIntent.getService(
            this,
            1,
            arrivedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val distance = currentLocation?.let { loc ->
            LocationUtils.calculateDistance(
                loc.latitude, loc.longitude,
                victimLatitude, victimLongitude
            )
        } ?: 0.0

        val distanceText = if (distance > 0) {
            "${String.format("%.1f", distance)} km away"
        } else {
            "Calculating distance..."
        }

        val builder = NotificationCompat.Builder(this, SafetyNetApp.HELPER_CHANNEL_ID)
            .setContentTitle("🚗 Responding to SOS")
            .setContentText(if (hasArrived) "You have arrived!" else distanceText)
            .setSmallIcon(R.drawable.ic_navigation)
            .setColor(ContextCompat.getColor(this, R.color.helper_blue))
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)

        if (!hasArrived) {
            builder.addAction(
                R.drawable.ic_check_circle,
                "I've Arrived",
                arrivedPendingIntent
            )
        }

        return builder.build()
    }

    private fun updateNotification() {
        val notification = createNotification()
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(Constants.NotificationId.HELPER_ALERT, notification)
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "Location permission not granted")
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
    }

    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    private fun onLocationUpdate(location: Location) {
        serviceScope.launch {
            try {
                sosId?.let { id ->
                    helperRepository.updateHelperLocation(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        sosId = id
                    )
                }

                // Update notification with new distance
                updateNotification()

                // Check if arrived (within 50 meters)
                val distance = LocationUtils.calculateDistance(
                    location.latitude, location.longitude,
                    victimLatitude, victimLongitude
                )
                if (distance < 0.05 && !hasArrived) { // 50 meters
                    markAsArrived()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update location", e)
            }
        }
    }

    private fun markAsArrived() {
        if (hasArrived) return

        hasArrived = true
        serviceScope.launch {
            try {
                sosId?.let { id ->
                    helperRepository.markArrived(id).collect { result ->
                        // Handle result if needed
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to mark arrived", e)
            }
        }
        updateNotification()
    }

    private fun observeUpdates() {
        // Observe victim location updates
        serviceScope.launch {
            helperRepository.victimLocationUpdates.collectLatest { event ->
                if (event.sosId == sosId) {
                    victimLatitude = event.latitude
                    victimLongitude = event.longitude
                    updateNotification()
                }
            }
        }

        // Observe SOS status updates
        serviceScope.launch {
            helperRepository.sosStatusUpdates.collectLatest { event ->
                if (event.sosId == sosId) {
                    when (event.status) {
                        "cancelled", "resolved" -> {
                            Log.d(TAG, "SOS ${event.status}")
                            stopResponseService()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        stopLocationUpdates()
        isRunning = false
        activeSosId = null
        Log.d(TAG, "HelperResponseService destroyed")
    }
}