package com.startupstudios.safetynet.data.remote.firebase

import android.util.Log
import com.firebase.geofire.GeoFireUtils
import com.firebase.geofire.GeoLocation
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.*
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.startupstudios.safetynet.utils.Constants
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreManager @Inject constructor() {

    private val firestore = Firebase.firestore

    companion object {
        private const val TAG = "FirestoreManager"

        // Collections
        const val COLLECTION_USERS = "users"
        const val COLLECTION_SOS_ALERTS = "sos_alerts"
        const val COLLECTION_HELPERS = "helpers"
        const val COLLECTION_HELPER_RESPONSES = "helper_responses"
        const val COLLECTION_CONTACTS = "emergency_contacts"

        // Fields
        const val FIELD_GEOHASH = "geohash"
        const val FIELD_LATITUDE = "latitude"
        const val FIELD_LONGITUDE = "longitude"
        const val FIELD_STATUS = "status"
        const val FIELD_IS_AVAILABLE = "isAvailable"
        const val FIELD_FCM_TOKEN = "fcmToken"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_CREATED_AT = "createdAt"

        // GeoHash precision (5 = ~4.9km, 6 = ~1.2km)
        const val GEOHASH_PRECISION = 5
    }

    // ==================== SOS OPERATIONS ====================

    /**
     * Create a new SOS alert in Firestore
     */
    suspend fun createSOS(
        sosId: String,
        userId: String,
        userName: String,
        userPhone: String,
        latitude: Double,
        longitude: Double,
        address: String?,
        sosType: String,
        message: String?
    ): Result<String> {
        return try {
            val geoHash = GeoFireUtils.getGeoHashForLocation(
                GeoLocation(latitude, longitude),
                GEOHASH_PRECISION
            )

            val sosData = hashMapOf(
                "sosId" to sosId,
                "userId" to userId,
                "userName" to userName,
                "userPhone" to userPhone,
                FIELD_LATITUDE to latitude,
                FIELD_LONGITUDE to longitude,
                "address" to address,
                FIELD_GEOHASH to geoHash,
                "sosType" to sosType,
                "message" to message,
                FIELD_STATUS to Constants.SOSStatus.ACTIVE,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )

            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .set(sosData)
                .await()

            Log.d(TAG, "SOS created: $sosId")
            Result.success(sosId)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating SOS", e)
            Result.failure(e)
        }
    }

    /**
     * Update SOS location (called periodically during active SOS)
     */
    suspend fun updateSOSLocation(
        sosId: String,
        latitude: Double,
        longitude: Double,
        address: String? = null
    ): Result<Unit> {
        return try {
            val geoHash = GeoFireUtils.getGeoHashForLocation(
                GeoLocation(latitude, longitude),
                GEOHASH_PRECISION
            )

            val updates = mutableMapOf<String, Any>(
                FIELD_LATITUDE to latitude,
                FIELD_LONGITUDE to longitude,
                FIELD_GEOHASH to geoHash,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )
            address?.let { updates["address"] = it }

            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating SOS location", e)
            Result.failure(e)
        }
    }

    /**
     * Update SOS status
     */
    suspend fun updateSOSStatus(sosId: String, status: String): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>(
                FIELD_STATUS to status,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )

            if (status == Constants.SOSStatus.RESOLVED || status == Constants.SOSStatus.CANCELLED) {
                updates["resolvedAt"] = FieldValue.serverTimestamp()
            }

            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating SOS status", e)
            Result.failure(e)
        }
    }

    /**
     * Observe SOS in real-time
     */
    fun observeSOS(sosId: String): Flow<Map<String, Any>?> = callbackFlow {
        val listener = firestore.collection(COLLECTION_SOS_ALERTS)
            .document(sosId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing SOS", error)
                    trySend(null)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    trySend(snapshot.data)
                } else {
                    trySend(null)
                }
            }

        awaitClose { listener.remove() }
    }

    // ==================== HELPER RESPONSE OPERATIONS ====================

    /**
     * Add helper response to SOS
     */
    suspend fun addHelperResponse(
        sosId: String,
        helperId: String,
        helperName: String,
        helperPhone: String,
        latitude: Double,
        longitude: Double,
        status: String,
        etaMinutes: Int?
    ): Result<Unit> {
        return try {
            val responseData = hashMapOf(
                "helperId" to helperId,
                "helperName" to helperName,
                "helperPhone" to helperPhone,
                FIELD_LATITUDE to latitude,
                FIELD_LONGITUDE to longitude,
                FIELD_STATUS to status,
                "etaMinutes" to etaMinutes,
                FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )

            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .collection(COLLECTION_HELPER_RESPONSES)
                .document(helperId)
                .set(responseData)
                .await()

            // Update SOS status to help_coming if first responder
            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .update(FIELD_STATUS, Constants.SOSStatus.HELP_COMING)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error adding helper response", e)
            Result.failure(e)
        }
    }

    /**
     * Update helper location during response
     */
    suspend fun updateHelperResponseLocation(
        sosId: String,
        helperId: String,
        latitude: Double,
        longitude: Double,
        etaMinutes: Int?
    ): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>(
                FIELD_LATITUDE to latitude,
                FIELD_LONGITUDE to longitude,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )
            etaMinutes?.let { updates["etaMinutes"] = it }

            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .collection(COLLECTION_HELPER_RESPONSES)
                .document(helperId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating helper location", e)
            Result.failure(e)
        }
    }

    /**
     * Update helper response status (arrived, etc.)
     */
    suspend fun updateHelperResponseStatus(
        sosId: String,
        helperId: String,
        status: String
    ): Result<Unit> {
        return try {
            firestore.collection(COLLECTION_SOS_ALERTS)
                .document(sosId)
                .collection(COLLECTION_HELPER_RESPONSES)
                .document(helperId)
                .update(
                    FIELD_STATUS, status,
                    FIELD_UPDATED_AT, FieldValue.serverTimestamp()
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating helper response status", e)
            Result.failure(e)
        }
    }

    /**
     * Observe helper responses for an SOS in real-time
     */
    fun observeHelperResponses(sosId: String): Flow<List<Map<String, Any>>> = callbackFlow {
        val listener = firestore.collection(COLLECTION_SOS_ALERTS)
            .document(sosId)
            .collection(COLLECTION_HELPER_RESPONSES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing helper responses", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val responses = snapshot?.documents?.mapNotNull { doc ->
                    doc.data
                } ?: emptyList()

                trySend(responses)
            }

        awaitClose { listener.remove() }
    }

    // ==================== HELPER OPERATIONS ====================

    /**
     * Update helper availability and location
     */
    suspend fun updateHelperLocation(
        helperId: String,
        latitude: Double,
        longitude: Double,
        isAvailable: Boolean
    ): Result<Unit> {
        return try {
            val geoHash = GeoFireUtils.getGeoHashForLocation(
                GeoLocation(latitude, longitude),
                GEOHASH_PRECISION
            )

            val helperData = hashMapOf(
                "helperId" to helperId,
                FIELD_LATITUDE to latitude,
                FIELD_LONGITUDE to longitude,
                FIELD_GEOHASH to geoHash,
                FIELD_IS_AVAILABLE to isAvailable,
                FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )

            firestore.collection(COLLECTION_HELPERS)
                .document(helperId)
                .set(helperData, SetOptions.merge())
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating helper location", e)
            Result.failure(e)
        }
    }

    /**
     * Get nearby active SOS alerts using GeoHash
     */
    suspend fun getNearbyActiveSOS(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 10.0
    ): Result<List<Map<String, Any>>> {
        return try {
            val center = GeoLocation(latitude, longitude)
            val radiusMeters = radiusKm * 1000

            // Get geohash bounds for the query
            val bounds = GeoFireUtils.getGeoHashQueryBounds(center, radiusMeters)
            val tasks = mutableListOf<Task<QuerySnapshot>>()

            for (bound in bounds) {
                val query = firestore.collection(COLLECTION_SOS_ALERTS)
                    .whereEqualTo(FIELD_STATUS, Constants.SOSStatus.ACTIVE)
                    .orderBy(FIELD_GEOHASH)
                    .startAt(bound.startHash)
                    .endAt(bound.endHash)

                tasks.add(query.get())
            }

            // Wait for all queries
            val snapshots = Tasks.whenAllComplete(tasks).await()

            val matchingDocs = mutableListOf<Map<String, Any>>()

            for (task in tasks) {
                val snapshot = task.result
                for (doc in snapshot.documents) {
                    val lat = doc.getDouble(FIELD_LATITUDE) ?: continue
                    val lng = doc.getDouble(FIELD_LONGITUDE) ?: continue

                    val docLocation = GeoLocation(lat, lng)
                    val distanceInM = GeoFireUtils.getDistanceBetween(docLocation, center)

                    if (distanceInM <= radiusMeters) {
                        val data = doc.data?.toMutableMap() ?: continue
                        data["distanceKm"] = distanceInM / 1000
                        matchingDocs.add(data)
                    }
                }
            }

            // Sort by distance
            val sorted = matchingDocs.sortedBy { it["distanceKm"] as? Double ?: Double.MAX_VALUE }

            Result.success(sorted)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting nearby SOS", e)
            Result.failure(e)
        }
    }

    /**
     * Observe nearby active SOS alerts in real-time
     */
    fun observeNearbyActiveSOS(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 10.0
    ): Flow<List<Map<String, Any>>> = callbackFlow {
        val center = GeoLocation(latitude, longitude)
        val radiusMeters = radiusKm * 1000

        // For real-time, we need to use a simpler approach
        // Listen to all active SOS and filter by distance
        val listener = firestore.collection(COLLECTION_SOS_ALERTS)
            .whereEqualTo(FIELD_STATUS, Constants.SOSStatus.ACTIVE)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing nearby SOS", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val matchingDocs = mutableListOf<Map<String, Any>>()

                snapshot?.documents?.forEach { doc ->
                    val lat = doc.getDouble(FIELD_LATITUDE) ?: return@forEach
                    val lng = doc.getDouble(FIELD_LONGITUDE) ?: return@forEach

                    val docLocation = GeoLocation(lat, lng)
                    val distanceInM = GeoFireUtils.getDistanceBetween(docLocation, center)

                    if (distanceInM <= radiusMeters) {
                        val data = doc.data?.toMutableMap() ?: return@forEach
                        data["distanceKm"] = distanceInM / 1000
                        matchingDocs.add(data)
                    }
                }

                val sorted = matchingDocs.sortedBy { it["distanceKm"] as? Double ?: Double.MAX_VALUE }
                trySend(sorted)
            }

        awaitClose { listener.remove() }
    }

    // ==================== USER & FCM TOKEN ====================

    /**
     * Update user's FCM token
     */
    suspend fun updateUserFCMToken(userId: String, fcmToken: String): Result<Unit> {
        return try {
            firestore.collection(COLLECTION_USERS)
                .document(userId)
                .update(
                    FIELD_FCM_TOKEN, fcmToken,
                    FIELD_UPDATED_AT, FieldValue.serverTimestamp()
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating FCM token", e)
            Result.failure(e)
        }
    }

    /**
     * Get FCM tokens of nearby helpers for notification
     */
    suspend fun getNearbyHelperTokens(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 10.0,
        excludeUserId: String? = null
    ): Result<List<String>> {
        return try {
            val center = GeoLocation(latitude, longitude)
            val radiusMeters = radiusKm * 1000
            val bounds = GeoFireUtils.getGeoHashQueryBounds(center, radiusMeters)
            val tasks = mutableListOf<Task<QuerySnapshot>>()

            for (bound in bounds) {
                val query = firestore.collection(COLLECTION_HELPERS)
                    .whereEqualTo(FIELD_IS_AVAILABLE, true)
                    .orderBy(FIELD_GEOHASH)
                    .startAt(bound.startHash)
                    .endAt(bound.endHash)

                tasks.add(query.get())
            }

            Tasks.whenAllComplete(tasks).await()

            val tokens = mutableListOf<String>()
            val helperIds = mutableSetOf<String>()

            for (task in tasks) {
                val snapshot = task.result
                for (doc in snapshot.documents) {
                    val helperId = doc.getString("helperId") ?: continue
                    if (helperId == excludeUserId || helperIds.contains(helperId)) continue

                    val lat = doc.getDouble(FIELD_LATITUDE) ?: continue
                    val lng = doc.getDouble(FIELD_LONGITUDE) ?: continue

                    val docLocation = GeoLocation(lat, lng)
                    val distanceInM = GeoFireUtils.getDistanceBetween(docLocation, center)

                    if (distanceInM <= radiusMeters) {
                        helperIds.add(helperId)
                    }
                }
            }

            // Get FCM tokens for these helpers
            for (helperId in helperIds) {
                val userDoc = firestore.collection(COLLECTION_USERS)
                    .document(helperId)
                    .get()
                    .await()

                userDoc.getString(FIELD_FCM_TOKEN)?.let { token ->
                    tokens.add(token)
                }
            }

            Result.success(tokens)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting nearby helper tokens", e)
            Result.failure(e)
        }
    }
}