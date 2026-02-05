package com.startupstudios.safetynet.data.remote.websocket

import android.util.Log
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SocketManager @Inject constructor(
    private val socketUrl: String,
    private val preferenceManager: PreferenceManager
) {
    companion object {
        private const val TAG = "SocketManager"

        // Events to emit
        const val EVENT_JOIN_SOS = "join:sos"
        const val EVENT_LEAVE_SOS = "leave:sos"
        const val EVENT_SOS_UPDATE_LOCATION = "sos:updateLocation"
        const val EVENT_HELPER_UPDATE_LOCATION = "helper:updateLocation"
        const val EVENT_HELPER_ACCEPT = "helper:accept"
        const val EVENT_HELPER_ARRIVED = "helper:arrived"

        // Events to listen
        const val EVENT_SOS_ALERT = "sos:alert"
        const val EVENT_SOS_CANCELLED = "sos:cancelled"
        const val EVENT_SOS_RESOLVED = "sos:resolved"
        const val EVENT_HELPER_ACCEPTED = "helper:accepted"
        const val EVENT_HELPER_LOCATION = "helper:location"
        const val EVENT_HELPER_ARRIVED_NOTIFICATION = "helper:arrivedNotification"
        const val EVENT_HELPER_DECLINED = "helper:declined"
        const val EVENT_VICTIM_LOCATION = "victim:location"
        const val EVENT_NEW_MESSAGE = "message:new"
    }

    private var socket: Socket? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Connection State
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    // SOS Alerts (for helpers)
    private val _sosAlerts = MutableSharedFlow<SOSAlertEvent>(extraBufferCapacity = 10)
    val sosAlerts: SharedFlow<SOSAlertEvent> = _sosAlerts

    // Helper Updates (for victims)
    private val _helperUpdates = MutableSharedFlow<HelperUpdateEvent>(extraBufferCapacity = 10)
    val helperUpdates: SharedFlow<HelperUpdateEvent> = _helperUpdates

    // Location Updates
    private val _helperLocationUpdates = MutableSharedFlow<LocationUpdateEvent>(extraBufferCapacity = 10)
    val helperLocationUpdates: SharedFlow<LocationUpdateEvent> = _helperLocationUpdates

    private val _victimLocationUpdates = MutableSharedFlow<LocationUpdateEvent>(extraBufferCapacity = 10)
    val victimLocationUpdates: SharedFlow<LocationUpdateEvent> = _victimLocationUpdates

    // SOS Status Updates
    private val _sosStatusUpdates = MutableSharedFlow<SOSStatusEvent>(extraBufferCapacity = 10)
    val sosStatusUpdates: SharedFlow<SOSStatusEvent> = _sosStatusUpdates

    // Messages
    private val _messages = MutableSharedFlow<MessageEvent>(extraBufferCapacity = 10)
    val messages: SharedFlow<MessageEvent> = _messages

    fun connect() {
        if (socket?.connected() == true) {
            Log.d(TAG, "Already connected")
            return
        }

        try {
            val token = runBlocking { preferenceManager.authToken.first() }

            if (token.isNullOrEmpty()) {
                Log.e(TAG, "No auth token available")
                _connectionState.value = ConnectionState.Error("Not authenticated")
                return
            }

            val options = IO.Options().apply {
                auth = mapOf("token" to token)
                reconnection = true
                reconnectionAttempts = 10
                reconnectionDelay = 1000
                reconnectionDelayMax = 5000
                timeout = 20000
                forceNew = true
            }

            socket = IO.socket(socketUrl, options).apply {
                // Connection Events
                on(Socket.EVENT_CONNECT, onConnect)
                on(Socket.EVENT_DISCONNECT, onDisconnect)
                on(Socket.EVENT_CONNECT_ERROR, onConnectError)

                // SOS Events
                on(EVENT_SOS_ALERT, onSOSAlert)
                on(EVENT_SOS_CANCELLED, onSOSCancelled)
                on(EVENT_SOS_RESOLVED, onSOSResolved)

                // Helper Events
                on(EVENT_HELPER_ACCEPTED, onHelperAccepted)
                on(EVENT_HELPER_LOCATION, onHelperLocation)
                on(EVENT_HELPER_ARRIVED_NOTIFICATION, onHelperArrived)
                on(EVENT_HELPER_DECLINED, onHelperDeclined)

                // Victim Location
                on(EVENT_VICTIM_LOCATION, onVictimLocation)

                // Messages
                on(EVENT_NEW_MESSAGE, onNewMessage)

                connect()
            }

            Log.d(TAG, "Connecting to socket: $socketUrl")

        } catch (e: Exception) {
            Log.e(TAG, "Socket connection error", e)
            _connectionState.value = ConnectionState.Error(e.message ?: "Connection failed")
        }
    }

    fun disconnect() {
        socket?.apply {
            off()
            disconnect()
        }
        socket = null
        _connectionState.value = ConnectionState.Disconnected
        Log.d(TAG, "Disconnected from socket")
    }

    fun isConnected(): Boolean = socket?.connected() == true

    // ==================== Emit Events ====================

    fun joinSOSRoom(sosId: String) {
        if (!isConnected()) {
            Log.w(TAG, "Cannot join SOS room - not connected")
            return
        }

        val data = JSONObject().apply {
            put("sos_id", sosId)
        }
        socket?.emit(EVENT_JOIN_SOS, data)
        Log.d(TAG, "Joined SOS room: $sosId")
    }

    fun leaveSOSRoom(sosId: String) {
        if (!isConnected()) return

        val data = JSONObject().apply {
            put("sos_id", sosId)
        }
        socket?.emit(EVENT_LEAVE_SOS, data)
        Log.d(TAG, "Left SOS room: $sosId")
    }

    fun updateSOSLocation(sosId: String, latitude: Double, longitude: Double) {
        if (!isConnected()) return

        val data = JSONObject().apply {
            put("sos_id", sosId)
            put("latitude", latitude)
            put("longitude", longitude)
            put("timestamp", System.currentTimeMillis())
        }
        socket?.emit(EVENT_SOS_UPDATE_LOCATION, data)
    }

    fun updateHelperLocation(latitude: Double, longitude: Double, sosId: String? = null) {
        if (!isConnected()) return

        val data = JSONObject().apply {
            put("latitude", latitude)
            put("longitude", longitude)
            put("timestamp", System.currentTimeMillis())
            sosId?.let { put("sos_id", it) }
        }
        socket?.emit(EVENT_HELPER_UPDATE_LOCATION, data)
    }

    fun notifyHelperAccepted(sosId: String, latitude: Double, longitude: Double) {
        if (!isConnected()) return

        val data = JSONObject().apply {
            put("sos_id", sosId)
            put("latitude", latitude)
            put("longitude", longitude)
        }
        socket?.emit(EVENT_HELPER_ACCEPT, data)
    }

    fun notifyHelperArrived(sosId: String) {
        if (!isConnected()) return

        val data = JSONObject().apply {
            put("sos_id", sosId)
        }
        socket?.emit(EVENT_HELPER_ARRIVED, data)
    }

    // ==================== Event Listeners ====================

    private val onConnect = Emitter.Listener {
        Log.d(TAG, "Socket connected")
        _connectionState.value = ConnectionState.Connected
    }

    private val onDisconnect = Emitter.Listener { args ->
        val reason = args.getOrNull(0)?.toString() ?: "Unknown"
        Log.d(TAG, "Socket disconnected: $reason")
        _connectionState.value = ConnectionState.Disconnected
    }

    private val onConnectError = Emitter.Listener { args ->
        val error = args.getOrNull(0)?.toString() ?: "Unknown error"
        Log.e(TAG, "Socket connection error: $error")
        _connectionState.value = ConnectionState.Error(error)
    }

    private val onSOSAlert = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = SOSAlertEvent(
                sosId = data.getString("sos_id"),
                sosType = data.getString("sos_type"),
                latitude = data.getDouble("latitude"),
                longitude = data.getDouble("longitude"),
                userName = data.optString("user_name", "Someone"),
                userPhone = data.optString("user_phone"),
                userPhoto = data.optString("user_photo"),
                distanceKm = data.optDouble("distance_km", 0.0),
                address = data.optString("address"),
                description = data.optString("description"),
                createdAt = data.optString("created_at")
            )
            scope.launch { _sosAlerts.emit(event) }
            Log.d(TAG, "Received SOS alert: ${event.sosId}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SOS alert", e)
        }
    }

    private val onSOSCancelled = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = SOSStatusEvent(
                sosId = data.getString("sos_id"),
                status = "cancelled",
                message = data.optString("message")
            )
            scope.launch { _sosStatusUpdates.emit(event) }
            Log.d(TAG, "SOS cancelled: ${event.sosId}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SOS cancelled", e)
        }
    }

    private val onSOSResolved = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = SOSStatusEvent(
                sosId = data.getString("sos_id"),
                status = "resolved",
                message = data.optString("message")
            )
            scope.launch { _sosStatusUpdates.emit(event) }
            Log.d(TAG, "SOS resolved: ${event.sosId}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing SOS resolved", e)
        }
    }

    private val onHelperAccepted = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = HelperUpdateEvent(
                sosId = data.getString("sos_id"),
                helperId = data.getString("helper_id"),
                helperName = data.optString("helper_name", "Helper"),
                helperPhone = data.optString("helper_phone"),
                helperPhoto = data.optString("helper_photo"),
                status = "accepted",
                latitude = data.optDouble("latitude"),
                longitude = data.optDouble("longitude"),
                distanceKm = data.optDouble("distance_km"),
                etaMinutes = data.optInt("eta_minutes", -1).takeIf { it >= 0 }
            )
            scope.launch { _helperUpdates.emit(event) }
            Log.d(TAG, "Helper accepted: ${event.helperName}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing helper accepted", e)
        }
    }

    private val onHelperLocation = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = LocationUpdateEvent(
                sosId = data.getString("sos_id"),
                oderId = data.getString("helper_id"),
                latitude = data.getDouble("latitude"),
                longitude = data.getDouble("longitude"),
                timestamp = data.optLong("timestamp", System.currentTimeMillis())
            )
            scope.launch { _helperLocationUpdates.emit(event) }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing helper location", e)
        }
    }

    private val onHelperArrived = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = HelperUpdateEvent(
                sosId = data.getString("sos_id"),
                helperId = data.getString("helper_id"),
                helperName = data.optString("helper_name", "Helper"),
                helperPhone = data.optString("helper_phone"),
                helperPhoto = data.optString("helper_photo"),
                status = "arrived",
                latitude = data.optDouble("latitude"),
                longitude = data.optDouble("longitude"),
                distanceKm = 0.0,
                etaMinutes = 0
            )
            scope.launch { _helperUpdates.emit(event) }
            Log.d(TAG, "Helper arrived: ${event.helperName}")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing helper arrived", e)
        }
    }

    private val onHelperDeclined = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = HelperUpdateEvent(
                sosId = data.getString("sos_id"),
                helperId = data.getString("helper_id"),
                helperName = data.optString("helper_name"),
                helperPhone = null,
                helperPhoto = null,
                status = "declined",
                latitude = null,
                longitude = null,
                distanceKm = null,
                etaMinutes = null
            )
            scope.launch { _helperUpdates.emit(event) }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing helper declined", e)
        }
    }

    private val onVictimLocation = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = LocationUpdateEvent(
                sosId = data.getString("sos_id"),
                oderId = data.getString("user_id"),
                latitude = data.getDouble("latitude"),
                longitude = data.getDouble("longitude"),
                timestamp = data.optLong("timestamp", System.currentTimeMillis())
            )
            scope.launch { _victimLocationUpdates.emit(event) }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing victim location", e)
        }
    }

    private val onNewMessage = Emitter.Listener { args ->
        try {
            val data = args[0] as JSONObject
            val event = MessageEvent(
                sosId = data.getString("sos_id"),
                senderId = data.getString("sender_id"),
                senderName = data.optString("sender_name"),
                message = data.getString("message"),
                timestamp = data.optLong("timestamp", System.currentTimeMillis())
            )
            scope.launch { _messages.emit(event) }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing message", e)
        }
    }
}

// ==================== Data Classes ====================

sealed class ConnectionState {
    object Connected : ConnectionState()
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

data class SOSAlertEvent(
    val sosId: String,
    val sosType: String,
    val latitude: Double,
    val longitude: Double,
    val userName: String,
    val userPhone: String?,
    val userPhoto: String?,
    val distanceKm: Double,
    val address: String?,
    val description: String?,
    val createdAt: String?
)

data class HelperUpdateEvent(
    val sosId: String,
    val helperId: String,
    val helperName: String?,
    val helperPhone: String?,
    val helperPhoto: String?,
    val status: String, // accepted, arrived, declined, completed
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double?,
    val etaMinutes: Int?
)

data class LocationUpdateEvent(
    val sosId: String,
    val oderId: String, // helper_id or user_id
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long
)

data class SOSStatusEvent(
    val sosId: String,
    val status: String, // cancelled, resolved
    val message: String?
)

data class MessageEvent(
    val sosId: String,
    val senderId: String,
    val senderName: String?,
    val message: String,
    val timestamp: Long
)