package com.startupstudios.safetynet.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Utility class for emergency calls and SMS
 */
object EmergencyUtils {

    private const val TAG = "EmergencyUtils"

    /**
     * Make an emergency call
     */
    fun callEmergency(context: Context, number: String = Constants.EmergencyNumbers.EMERGENCY) {
        try {
            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$number")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                context.startActivity(intent)
            } else {
                // Fall back to dial intent
                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:$number")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(dialIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to make call", e)
        }
    }

    /**
     * Open dialer with number
     */
    fun openDialer(context: Context, number: String) {
        try {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:$number")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open dialer", e)
        }
    }

    /**
     * Send emergency SMS to contacts
     */
    fun sendEmergencySMS(
        context: Context,
        phoneNumbers: List<String>,
        message: String
    ): Boolean {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "SMS permission not granted")
            return false
        }

        return try {
            val smsManager = SmsManager.getDefault()

            phoneNumbers.forEach { number ->
                try {
                    // Split message if too long
                    val parts = smsManager.divideMessage(message)
                    if (parts.size > 1) {
                        smsManager.sendMultipartTextMessage(
                            number,
                            null,
                            parts,
                            null,
                            null
                        )
                    } else {
                        smsManager.sendTextMessage(
                            number,
                            null,
                            message,
                            null,
                            null
                        )
                    }
                    Log.d(TAG, "SMS sent to $number")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to send SMS to $number", e)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send SMS", e)
            false
        }
    }

    /**
     * Generate emergency message with location
     */
    fun generateEmergencyMessage(
        userName: String,
        sosType: String,
        latitude: Double,
        longitude: Double,
        address: String? = null
    ): String {
        val locationUrl = "https://maps.google.com/?q=$latitude,$longitude"
        val sosTypeName = when (sosType) {
            Constants.SOSType.MEDICAL -> "Medical Emergency"
            Constants.SOSType.ACCIDENT -> "Accident"
            Constants.SOSType.HARASSMENT -> "Harassment"
            Constants.SOSType.FIRE -> "Fire"
            Constants.SOSType.THEFT -> "Theft"
            Constants.SOSType.VIOLENCE -> "Violence"
            else -> "Emergency"
        }

        return buildString {
            append("🚨 EMERGENCY ALERT 🚨\n\n")
            append("$userName needs help!\n")
            append("Type: $sosTypeName\n\n")
            if (!address.isNullOrEmpty()) {
                append("📍 Location: $address\n\n")
            }
            append("📍 GPS: $locationUrl\n\n")
            append("This is an automated message from SafetyNet app.")
        }
    }

    /**
     * Open maps with directions
     */
    fun openMapsWithDirections(
        context: Context,
        destinationLat: Double,
        destinationLng: Double
    ) {
        try {
            val uri = Uri.parse("google.navigation:q=$destinationLat,$destinationLng&mode=d")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }

            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                // Fall back to web maps
                val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destinationLat,$destinationLng")
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(webIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open maps", e)
        }
    }

    /**
     * Share location via other apps
     */
    fun shareLocation(
        context: Context,
        latitude: Double,
        longitude: Double,
        message: String = "My current location"
    ) {
        try {
            val locationUrl = "https://maps.google.com/?q=$latitude,$longitude"
            val shareText = "$message\n$locationUrl"

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(Intent.createChooser(intent, "Share Location").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share location", e)
        }
    }
}