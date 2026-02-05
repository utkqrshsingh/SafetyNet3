package com.startupstudios.safetynet.data.repository

import android.util.Log
import com.startupstudios.safetynet.data.local.db.dao.SOSHistoryDao
import com.startupstudios.safetynet.data.local.db.entities.SOSHistoryEntity
import com.startupstudios.safetynet.data.remote.api.SOSApi
import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import com.startupstudios.safetynet.data.remote.websocket.HelperUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.LocationUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSStatusEvent
import com.startupstudios.safetynet.data.remote.websocket.SocketManager
import com.startupstudios.safetynet.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SOSRepository @Inject constructor(
    private val sosApi: SOSApi,
    private val sosHistoryDao: SOSHistoryDao,
    private val socketManager: SocketManager
) {
    companion object {
        private const val TAG = "SOSRepository"
    }

    // Real-time updates from WebSocket
    val helperUpdates: SharedFlow<HelperUpdateEvent> = socketManager.helperUpdates
    val helperLocationUpdates: SharedFlow<LocationUpdateEvent> = socketManager.helperLocationUpdates
    val sosStatusUpdates: SharedFlow<SOSStatusEvent> = socketManager.sosStatusUpdates

    // Local history
    fun getLocalHistory(): Flow<List<SOSHistoryEntity>> = sosHistoryDao.getAllHistory()

    // ==================== Trigger SOS ====================

    fun triggerSOS(
        latitude: Double,
        longitude: Double,
        sosType: String,
        description: String? = null,
        address: String? = null
    ): Flow<Resource<SOSResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = TriggerSOSRequest(
                latitude = latitude,
                longitude = longitude,
                sosType = sosType,
                description = description,
                address = address
            )
            val response = sosApi.triggerSOS(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Join socket room for real-time updates
                    socketManager.joinSOSRoom(data.sosId)

                    // Save to local history
                    saveSosToHistory(data.sosId, sosType, latitude, longitude, address)

                    emit(Resource.Success(data))
                    Log.d(TAG, "SOS triggered: ${data.sosId}, notified ${data.helpersNotified} helpers")
                } else {
                    emit(Resource.Error(data.message ?: "Failed to trigger SOS"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to trigger SOS"
                emit(Resource.Error(errorMsg))
                Log.e(TAG, "Trigger SOS failed: $errorMsg")
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Trigger SOS error", e)
        }
    }

    // ==================== Get SOS Details ====================

    fun getSOSDetails(sosId: String): Flow<Resource<SOSData>> = flow {
        emit(Resource.Loading())
        try {
            val response = sosApi.getSOSDetails(sosId)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.sos))
                } else {
                    emit(Resource.Error("Failed to get SOS details"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get SOS details"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Get SOS details error", e)
        }
    }

    // ==================== Update Location ====================

    suspend fun updateSOSLocation(
        sosId: String,
        latitude: Double,
        longitude: Double
    ): Boolean {
        return try {
            val request = LocationUpdateRequest(latitude = latitude, longitude = longitude)
            val response = sosApi.updateSOSLocation(sosId, request)

            // Also update via WebSocket for real-time
            socketManager.updateSOSLocation(sosId, latitude, longitude)

            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "Update SOS location error", e)
            // Still try WebSocket update
            socketManager.updateSOSLocation(sosId, latitude, longitude)
            false
        }
    }

    // ==================== Cancel SOS ====================

    fun cancelSOS(sosId: String, reason: String? = null): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = reason?.let { CancelSOSRequest(reason = it) }
            val response = sosApi.cancelSOS(sosId, request)

            if (response.isSuccessful) {
                socketManager.leaveSOSRoom(sosId)
                updateLocalSOSStatus(sosId, "cancelled")
                emit(Resource.Success(Unit))
                Log.d(TAG, "SOS cancelled: $sosId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to cancel SOS"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Cancel SOS error", e)
        }
    }

    // ==================== Resolve SOS ====================

    fun resolveSOS(sosId: String, notes: String? = null): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = notes?.let { ResolveSOSRequest(resolutionNotes = it) }
            val response = sosApi.resolveSOS(sosId, request)

            if (response.isSuccessful) {
                socketManager.leaveSOSRoom(sosId)
                updateLocalSOSStatus(sosId, "resolved")
                emit(Resource.Success(Unit))
                Log.d(TAG, "SOS resolved: $sosId")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to resolve SOS"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Resolve SOS error", e)
        }
    }

    // ==================== Get Helpers ====================

    fun getSOSHelpers(sosId: String): Flow<Resource<List<HelperData>>> = flow {
        emit(Resource.Loading())
        try {
            val response = sosApi.getSOSHelpers(sosId)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data.helpers))
                } else {
                    emit(Resource.Error("Failed to get helpers"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get helpers"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== Rate Helper ====================

    fun rateHelper(
        sosId: String,
        helperId: String,
        rating: Int,
        review: String? = null
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading())
        try {
            val request = RateHelperRequest(
                helperId = helperId,
                rating = rating,
                review = review
            )
            val response = sosApi.rateHelper(sosId, request)

            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
                Log.d(TAG, "Helper rated: $helperId with $rating stars")
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to submit rating"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== History ====================

    fun getSOSHistory(page: Int = 1, limit: Int = 20): Flow<Resource<List<SOSHistoryItem>>> = flow {
        emit(Resource.Loading())
        try {
            val response = sosApi.getSOSHistory(page, limit)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Cache to local DB
                    cacheHistoryToLocal(data.history)
                    emit(Resource.Success(data.history))
                } else {
                    emit(Resource.Error("Failed to get history"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get history"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Get history error", e)
        }
    }

    // ==================== Active SOS ====================

    fun getActiveSOSAlerts(): Flow<Resource<SOSData?>> = flow {
        emit(Resource.Loading())
        try {
            val response = sosApi.getActiveSOSAlerts()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    data.activeSOS?.let { sos ->
                        socketManager.joinSOSRoom(sos.id)
                    }
                    emit(Resource.Success(data.activeSOS))
                } else {
                    emit(Resource.Success(null))
                }
            } else {
                emit(Resource.Success(null))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
        }
    }

    // ==================== WebSocket Room Management ====================

    fun joinSOSRoom(sosId: String) {
        socketManager.joinSOSRoom(sosId)
    }

    fun leaveSOSRoom(sosId: String) {
        socketManager.leaveSOSRoom(sosId)
    }

    // ==================== Helper Functions ====================

    private suspend fun saveSosToHistory(
        sosId: String,
        sosType: String,
        latitude: Double,
        longitude: Double,
        address: String?
    ) {
        val entity = SOSHistoryEntity(
            id = sosId,
            sosType = sosType,
            latitude = latitude,
            longitude = longitude,
            address = address,
            status = "active",
            createdAt = System.currentTimeMillis()
        )
        sosHistoryDao.insertSOS(entity)
    }

    private suspend fun updateLocalSOSStatus(sosId: String, status: String) {
        sosHistoryDao.getSOSById(sosId)?.let { sos ->
            sosHistoryDao.updateSOS(
                sos.copy(
                    status = status,
                    resolvedAt = if (status == "resolved" || status == "cancelled") {
                        System.currentTimeMillis()
                    } else null
                )
            )
        }
    }

    private suspend fun cacheHistoryToLocal(history: List<SOSHistoryItem>) {
        val entities = history.map { item ->
            SOSHistoryEntity(
                id = item.id,
                sosType = item.sosType,
                latitude = item.latitude,
                longitude = item.longitude,
                address = item.address,
                status = item.status,
                helpersCount = item.helpersCount,
                createdAt = item.createdAt.let {
                    try {
                        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.getDefault())
                            .parse(it)?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        System.currentTimeMillis()
                    }
                },
                resolvedAt = item.resolvedAt?.let {
                    try {
                        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.getDefault())
                            .parse(it)?.time
                    } catch (e: Exception) {
                        null
                    }
                }
            )
        }
        sosHistoryDao.insertAllSOS(entities)
    }
}