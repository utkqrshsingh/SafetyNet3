package com.startupstudios.safetynet.utils

object Constants {

    // SOS Types
    object SOSType {
        const val MEDICAL = "medical"
        const val ACCIDENT = "accident"
        const val HARASSMENT = "harassment"
        const val FIRE = "fire"
        const val THEFT = "theft"
        const val NATURAL_DISASTER = "natural_disaster"
        const val VIOLENCE = "violence"
        const val OTHER = "other"
    }

    // SOS Status
    object SOSStatus {
        const val ACTIVE = "active"
        const val HELP_COMING = "help_coming"
        const val RESOLVED = "resolved"
        const val CANCELLED = "cancelled"
        const val FALSE_ALARM = "false_alarm"
    }

    // Helper Status
    object HelperStatus {
        const val AVAILABLE = "available"
        const val BUSY = "busy"
        const val OFFLINE = "offline"
    }

    // Response Status
    object ResponseStatus {
        const val NOTIFIED = "notified"
        const val ACCEPTED = "accepted"
        const val DECLINED = "declined"
        const val ARRIVED = "arrived"
        const val COMPLETED = "completed"
    }

    // Location Settings
    object Location {
        const val UPDATE_INTERVAL = 5000L // 5 seconds
        const val FASTEST_INTERVAL = 2000L // 2 seconds
        const val HELPER_UPDATE_INTERVAL = 30000L // 30 seconds
        const val DEFAULT_RADIUS_KM = 10
        const val MIN_RADIUS_KM = 5
        const val MAX_RADIUS_KM = 20
    }

    // Notification IDs
    object NotificationId {
        const val SOS_ACTIVE = 1001
        const val HELPER_ALERT = 1002
        const val LOCATION_SERVICE = 1003
        const val HELPER_INCOMING = 1004
    }

    // Request Codes
    object RequestCode {
        const val LOCATION_PERMISSION = 2001
        const val BACKGROUND_LOCATION_PERMISSION = 2002
        const val NOTIFICATION_PERMISSION = 2003
        const val CAMERA_PERMISSION = 2004
        const val CALL_PERMISSION = 2005
        const val SMS_PERMISSION = 2006
        const val CONTACTS_PERMISSION = 2007
    }

    // Intent Extras
    object Extra {
        const val SOS_ID = "extra_sos_id"
        const val SOS_TYPE = "extra_sos_type"
        const val LATITUDE = "extra_latitude"
        const val LONGITUDE = "extra_longitude"
        const val USER_ID = "extra_user_id"
        const val HELPER_ID = "extra_helper_id"
        const val CONTACT_ID = "extra_contact_id"
        const val IS_NEW_USER = "extra_is_new_user"
        const val PHONE_NUMBER = "extra_phone_number"
    }

    // Limits
    object Limits {
        const val MAX_EMERGENCY_CONTACTS = 5
        const val OTP_LENGTH = 6
        const val AADHAAR_LENGTH = 12
        const val PHONE_LENGTH = 10
        const val SOS_HOLD_DURATION = 3000L // 3 seconds
        const val MAX_SOS_DESCRIPTION_LENGTH = 500
    }

    // Emergency Numbers (India)
    object EmergencyNumbers {
        const val POLICE = "100"
        const val AMBULANCE = "102"
        const val FIRE = "101"
        const val WOMEN_HELPLINE = "181"
        const val EMERGENCY = "112"
        const val CHILD_HELPLINE = "1098"
    }
}