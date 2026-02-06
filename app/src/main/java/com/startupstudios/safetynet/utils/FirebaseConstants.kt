package com.startupstudios.safetynet.utils

object FirebaseConstants {
    // Firestore Collections
    const val COLLECTION_USERS = "users"
    const val COLLECTION_SOS_ALERTS = "sos_alerts"
    const val COLLECTION_HELPERS = "helpers"
    const val COLLECTION_CONTACTS = "emergency_contacts"
    const val COLLECTION_HELPER_RESPONSES = "helper_responses"

    // Firestore Fields - Users
    const val FIELD_USER_ID = "userId"
    const val FIELD_NAME = "name"
    const val FIELD_PHONE = "phone"
    const val FIELD_EMAIL = "email"
    const val FIELD_FCM_TOKEN = "fcmToken"
    const val FIELD_IS_HELPER = "isHelper"
    const val FIELD_AADHAAR_VERIFIED = "aadhaarVerified"
    const val FIELD_CREATED_AT = "createdAt"
    const val FIELD_LAST_LOCATION = "lastLocation"

    // Firestore Fields - SOS
    const val FIELD_SOS_ID = "sosId"
    const val FIELD_LOCATION = "location"
    const val FIELD_LATITUDE = "latitude"
    const val FIELD_LONGITUDE = "longitude"
    const val FIELD_ADDRESS = "address"
    const val FIELD_EMERGENCY_TYPE = "emergencyType"
    const val FIELD_STATUS = "status"
    const val FIELD_MESSAGE = "message"
    const val FIELD_GEOHASH = "geohash"
    const val FIELD_RESOLVED_AT = "resolvedAt"

    // Firestore Fields - Helper
    const val FIELD_IS_AVAILABLE = "isAvailable"
    const val FIELD_RESPONSE_RADIUS = "responseRadius"
    const val FIELD_SKILLS = "skills"
    const val FIELD_RATING = "rating"
    const val FIELD_TOTAL_RESPONSES = "totalResponses"

    // Firestore Fields - Response
    const val FIELD_HELPER_ID = "helperId"
    const val FIELD_RESPONSE_STATUS = "responseStatus"
    const val FIELD_ETA = "estimatedArrival"
    const val FIELD_RESPONDED_AT = "respondedAt"

    // GeoHash precision for nearby queries (5 = ~4.9km, 6 = ~1.2km)
    const val GEOHASH_PRECISION = 5

    // Cloud Functions
    const val FUNCTION_TRIGGER_SOS = "triggerSOS"
    const val FUNCTION_NOTIFY_HELPERS = "notifyNearbyHelpers"
    const val FUNCTION_SEND_SOS_SMS = "sendSOSSMS"
}