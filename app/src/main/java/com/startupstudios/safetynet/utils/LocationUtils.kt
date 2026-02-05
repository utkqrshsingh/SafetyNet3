package com.startupstudios.safetynet.utils

import android.location.Location
import kotlin.math.*

object LocationUtils {

    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Calculate distance between two coordinates using Haversine formula
     * @return Distance in kilometers
     */
    fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return EARTH_RADIUS_KM * c
    }

    /**
     * Calculate distance between two Location objects
     */
    fun calculateDistance(location1: Location, location2: Location): Double {
        return calculateDistance(
            location1.latitude, location1.longitude,
            location2.latitude, location2.longitude
        )
    }

    /**
     * Estimate travel time based on distance
     * @param distanceKm Distance in kilometers
     * @param isWalking If true, calculates walking time; otherwise driving time
     * @return Estimated time in minutes
     */
    fun estimateTravelTime(distanceKm: Double, isWalking: Boolean = false): Int {
        val averageSpeedKmh = if (isWalking) 5.0 else 25.0 // Conservative estimate for city traffic
        return ceil((distanceKm / averageSpeedKmh) * 60).toInt().coerceAtLeast(1)
    }

    /**
     * Format coordinates for display
     */
    fun formatCoordinates(latitude: Double, longitude: Double): String {
        return String.format("%.6f, %.6f", latitude, longitude)
    }

    /**
     * Check if location is within radius
     */
    fun isWithinRadius(
        centerLat: Double, centerLon: Double,
        pointLat: Double, pointLon: Double,
        radiusKm: Double
    ): Boolean {
        return calculateDistance(centerLat, centerLon, pointLat, pointLon) <= radiusKm
    }

    /**
     * Get bearing between two points
     */
    fun getBearing(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val dLon = Math.toRadians(lon2 - lon1)
        val lat1Rad = Math.toRadians(lat1)
        val lat2Rad = Math.toRadians(lat2)

        val y = sin(dLon) * cos(lat2Rad)
        val x = cos(lat1Rad) * sin(lat2Rad) - sin(lat1Rad) * cos(lat2Rad) * cos(dLon)

        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360) % 360
    }

    /**
     * Get cardinal direction from bearing
     */
    fun getCardinalDirection(bearing: Double): String {
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = ((bearing + 22.5) / 45).toInt() % 8
        return directions[index]
    }
}