package com.startupstudios.safetynet.utils

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Utility for reverse geocoding (coordinates to address)
 */
object GeocodingUtils {

    private const val TAG = "GeocodingUtils"

    /**
     * Get address from coordinates
     */
    suspend fun getAddressFromCoordinates(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        val address = addresses.firstOrNull()?.let { formatAddress(it) }
                        continuation.resume(address)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                addresses?.firstOrNull()?.let { formatAddress(it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Geocoding failed", e)
            null
        }
    }

    /**
     * Get short address (locality, city)
     */
    suspend fun getShortAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        val address = addresses.firstOrNull()?.let { formatShortAddress(it) }
                        continuation.resume(address)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                addresses?.firstOrNull()?.let { formatShortAddress(it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Geocoding failed", e)
            null
        }
    }

    /**
     * Get coordinates from address
     */
    suspend fun getCoordinatesFromAddress(
        context: Context,
        addressString: String
    ): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(addressString, 1) { addresses ->
                        val address = addresses.firstOrNull()
                        val result = address?.let { Pair(it.latitude, it.longitude) }
                        continuation.resume(result)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(addressString, 1)
                addresses?.firstOrNull()?.let { Pair(it.latitude, it.longitude) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Geocoding failed", e)
            null
        }
    }

    private fun formatAddress(address: Address): String {
        return buildString {
            address.getAddressLine(0)?.let { append(it) }

            if (isEmpty()) {
                // Build address manually
                address.subLocality?.let { append(it).append(", ") }
                address.locality?.let { append(it).append(", ") }
                address.subAdminArea?.let { append(it).append(", ") }
                address.adminArea?.let { append(it) }
                address.postalCode?.let { append(" - ").append(it) }
            }
        }.trim().removeSuffix(",")
    }

    private fun formatShortAddress(address: Address): String {
        return buildString {
            address.subLocality?.let { append(it) }
            if (isNotEmpty() && address.locality != null) append(", ")
            address.locality?.let { append(it) }
        }.ifEmpty {
            address.getAddressLine(0)?.take(50) ?: ""
        }
    }
}