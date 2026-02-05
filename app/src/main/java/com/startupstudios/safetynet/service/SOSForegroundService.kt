package com.startupstudios.safetynet.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.SafetyNetApp
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.websocket.HelperUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSStatusEvent
import com.startupstudios.safetynet.data.remote.websocket.SocketManager
import com.startupstudios.safetynet.data.repository.SOSRepository
import com.startupstudios.safetynet.ui.sos.SOSActiveActivity
import com.startupstudios.safetynet.utils.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Foreground service that runs during an active SOS alert.
 * Handles:
 * - Continuous location tracking and updates
 * - Audio recording for evidence (optional)
 * - Real-time communication via WebSocket
 * - Keeps the app alive and visible to user
 */
@AndroidEntryPoint
class SOSForegroundService : Service() {

    companion object {
        private const val TAG = "SOSForegroundService"

        // Actions
        const val ACTION_START_SOS = "com.startupstudios.safetynet.action.START_SOS"
        const val ACTION_STOP_SOS = "com.startupstudios.safetynet.action.STOP_SOS"
        const val ACTION_CANCEL_SOS = "com.startupstudios.safetynet.action.CANCEL_SOS"
        const val ACTION_START_RECORDING = "com.startupstudios.safetynet.action.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.startupstudios.safetynet.action.STOP_RECORDING"

        // Service state
        var isRunning = false
            private set
        var activeSosId: String? = null
            private set
    }

    @Inject
    lateinit var fusedLocationClient: FusedLocationProviderClient

    @Inject
    lateinit var sosRepository: SOSRepository

    @Inject
    lateinit var socketManager: SocketManager

    @Inject
    lateinit var preferenceManager: PreferenceManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sosId: String? = null
    private var sosType: String = ""
    private var currentLocation: Location? = null
    private var mediaRecorder: MediaRecorder? = null
    private var audioFilePath: String? = null
    private var isRecording = false

    private var helpersAccepted = 0
    private var helperArrived = false

    // High accuracy location for SOS
    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        Constants.Location.UPDATE_INTERVAL // 5 seconds
    ).apply {
        setMinUpdateIntervalMillis(Constants.Location.FASTEST_INTERVAL) // 2 seconds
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
        Log.d(TAG, "SOSForegroundService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SOS -> {
                sosId = intent.getStringExtra(Constants.Extra.SOS_ID)
                sosType = intent.getStringExtra(Constants.Extra.SOS_TYPE) ?: ""

                if (sosId.isNullOrEmpty()) {
                    Log.e(TAG, "SOS ID is required")
                    stopSelf()
                    return START_NOT_STICKY
                }

                activeSosId = sosId
                startSOSService()
            }
            ACTION_STOP_SOS, ACTION_CANCEL_SOS -> {
                stopSOSService()
            }
            ACTION_START_RECORDING -> {
                startAudioRecording()
            }
            ACTION_STOP_RECORDING -> {
                stopAudioRecording()
            }
        }
        return START_STICKY
    }

    private fun startSOSService() {
        val notification = createNotification()
        startForeground(Constants.NotificationId.SOS_ACTIVE, notification)
        isRunning = true

        // Connect socket and join SOS room
        connectAndJoinRoom()

        // Start location updates
        startLocationUpdates()

        // Observe real-time updates
        observeUpdates()

        // Vibrate to confirm SOS is active
        vibrateDevice()

        Log.d(TAG, "SOS Service started for SOS: $sosId")
    }

    private fun stopSOSService() {
        sosId?.let { socketManager.leaveSOSRoom(it) }
        stopLocationUpdates()
        stopAudioRecording()
        stopForeground(STOP_FOREGROUND_REMOVE)
        isRunning = false
        activeSosId = null
        stopSelf()
        Log.d(TAG, "SOS Service stopped")
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, SOSActiveActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(Constants.Extra.SOS_ID, sosId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, SOSForegroundService::class.java).apply {
            action = ACTION_CANCEL_SOS
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = when {
            helperArrived -> "Helper has arrived!"
            helpersAccepted > 0 -> "$helpersAccepted helper(s) on the way"
            else -> "Waiting for helpers..."
        }

        return NotificationCompat.Builder(this, SafetyNetApp.SOS_CHANNEL_ID)
            .setContentTitle("🚨 SOS Active - ${getSOSTypeDisplay()}")
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_sos_active)
            .setColor(ContextCompat.getColor(this, R.color.sos_red))
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_cancel,
                "Cancel SOS",
                cancelPendingIntent
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun updateNotification() {
        val notification = createNotification()
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(Constants.NotificationId.SOS_ACTIVE, notification)
    }

    private fun getSOSTypeDisplay(): String {
        return when (sosType) {
            Constants.SOSType.MEDICAL -> "Medical"
            Constants.SOSType.ACCIDENT -> "Accident"
            Constants.SOSType.HARASSMENT -> "Harassment"
            Constants.SOSType.FIRE -> "Fire"
            Constants.SOSType.THEFT -> "Theft"
            Constants.SOSType.VIOLENCE -> "Violence"
            else -> "Emergency"
        }
    }

    private fun connectAndJoinRoom() {
        serviceScope.launch {
            try {
                if (!socketManager.isConnected()) {
                    socketManager.connect()
                }
                sosId?.let { socketManager.joinSOSRoom(it) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect socket", e)
            }
        }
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

        // Get immediate location
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                currentLocation = it
                onLocationUpdate(it)
            }
        }

        Log.d(TAG, "High-accuracy location updates started")
    }

    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        Log.d(TAG, "Location updates stopped")
    }

    private fun onLocationUpdate(location: Location) {
        serviceScope.launch {
            try {
                sosId?.let { id ->
                    sosRepository.updateSOSLocation(
                        sosId = id,
                        latitude = location.latitude,
                        longitude = location.longitude
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update SOS location", e)
            }
        }
    }

    private fun observeUpdates() {
        // Observe helper updates
        serviceScope.launch {
            sosRepository.helperUpdates.collectLatest { event ->
                handleHelperUpdate(event)
            }
        }

        // Observe SOS status updates
        serviceScope.launch {
            sosRepository.sosStatusUpdates.collectLatest { event ->
                handleSOSStatusUpdate(event)
            }
        }
    }

    private fun handleHelperUpdate(event: HelperUpdateEvent) {
        if (event.sosId != sosId) return

        when (event.status) {
            "accepted" -> {
                helpersAccepted++
                updateNotification()
                vibrateDevice(pattern = longArrayOf(0, 200, 100, 200))
                showHelperAcceptedNotification(event)
                Log.d(TAG, "Helper accepted: ${event.helperName}")
            }
            "arrived" -> {
                helperArrived = true
                updateNotification()
                vibrateDevice(pattern = longArrayOf(0, 500, 200, 500))
                showHelperArrivedNotification(event)
                Log.d(TAG, "Helper arrived: ${event.helperName}")
            }
            "declined" -> {
                Log.d(TAG, "Helper declined: ${event.helperId}")
            }
        }
    }

    private fun handleSOSStatusUpdate(event: SOSStatusEvent) {
        if (event.sosId != sosId) return

        when (event.status) {
            "cancelled", "resolved" -> {
                Log.d(TAG, "SOS ${event.status}: ${event.sosId}")
                stopSOSService()
            }
        }
    }

    private fun showHelperAcceptedNotification(event: HelperUpdateEvent) {
        val notification = NotificationCompat.Builder(this, SafetyNetApp.SOS_CHANNEL_ID)
            .setContentTitle("✅ Help is Coming!")
            .setContentText("${event.helperName} is on the way. ETA: ${event.etaMinutes ?: "?"} min")
            .setSmallIcon(R.drawable.ic_helper_coming)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(Constants.NotificationId.HELPER_INCOMING + event.helperId.hashCode(), notification)
    }

    private fun showHelperArrivedNotification(event: HelperUpdateEvent) {
        val notification = NotificationCompat.Builder(this, SafetyNetApp.SOS_CHANNEL_ID)
            .setContentTitle("🎉 Helper Arrived!")
            .setContentText("${event.helperName} has arrived at your location")
            .setSmallIcon(R.drawable.ic_helper_arrived)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(Constants.NotificationId.HELPER_INCOMING + event.helperId.hashCode(), notification)
    }

    // ==================== Audio Recording ====================

    private fun startAudioRecording() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "Audio permission not granted")
            return
        }

        if (isRecording) {
            Log.w(TAG, "Already recording")
            return
        }

        try {
            val audioDir = File(cacheDir, "sos_audio")
            if (!audioDir.exists()) audioDir.mkdirs()

            audioFilePath = "${audioDir.absolutePath}/sos_${sosId}_${System.currentTimeMillis()}.m4a"

            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(audioFilePath)
                setMaxDuration(5 * 60 * 1000) // 5 minutes max

                prepare()
                start()
            }

            isRecording = true
            Log.d(TAG, "Audio recording started: $audioFilePath")

        } catch (e: IOException) {
            Log.e(TAG, "Failed to start audio recording", e)
            mediaRecorder?.release()
            mediaRecorder = null
        }
    }

    private fun stopAudioRecording() {
        if (!isRecording) return

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false
            Log.d(TAG, "Audio recording stopped: $audioFilePath")

            // TODO: Upload audio file to server if needed
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping audio recording", e)
        }
    }

    fun getAudioFilePath(): String? = audioFilePath

    // ==================== Vibration ====================

    private fun vibrateDevice(pattern: LongArray = longArrayOf(0, 500, 200, 500, 200, 500)) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vibration error", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        stopAudioRecording()
        stopLocationUpdates()
        isRunning = false
        activeSosId = null
        Log.d(TAG, "SOSForegroundService destroyed")
    }
}