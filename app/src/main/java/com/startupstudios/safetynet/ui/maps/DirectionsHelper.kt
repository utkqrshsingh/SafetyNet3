package com.startupstudios.safetynet.ui.maps

import android.content.Context
import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.google.maps.DirectionsApi
import com.google.maps.GeoApiContext
import com.google.maps.model.DirectionsResult
import com.google.maps.model.TravelMode
import com.startupstudios.safetynet.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DirectionsHelper @Inject constructor(
    private val context: Context
) {
    private val TAG = "DirectionsHelper"

    private val geoApiContext: GeoApiContext by lazy {
        GeoApiContext.Builder()
            .apiKey(context.getString(R.string.google_maps_key))
            .build()
    }

    data class DirectionsInfo(
        val durationText: String,
        val durationMinutes: Int,
        val distanceText: String,
        val distanceMeters: Int,
        val polylinePoints: List<LatLng>
    )

    /**
     * Get directions between two points
     */
    suspend fun getDirections(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: TravelMode = TravelMode.DRIVING
    ): DirectionsInfo? = withContext(Dispatchers.IO) {
        try {
            val result: DirectionsResult = DirectionsApi.newRequest(geoApiContext)
                .origin(com.google.maps.model.LatLng(originLat, originLng))
                .destination(com.google.maps.model.LatLng(destLat, destLng))
                .mode(mode)
                .await()

            if (result.routes.isNotEmpty() && result.routes[0].legs.isNotEmpty()) {
                val leg = result.routes[0].legs[0]
                val polyline = result.routes[0].overviewPolyline

                DirectionsInfo(
                    durationText = leg.duration.humanReadable,
                    durationMinutes = (leg.duration.inSeconds / 60).toInt(),
                    distanceText = leg.distance.humanReadable,
                    distanceMeters = leg.distance.inMeters.toInt(),
                    polylinePoints = decodePolyline(polyline.encodedPath)
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting directions", e)
            null
        }
    }

    /**
     * Get ETA in minutes
     */
    suspend fun getETAMinutes(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: TravelMode = TravelMode.DRIVING
    ): Int? {
        return getDirections(originLat, originLng, destLat, destLng, mode)?.durationMinutes
    }

    /**
     * Decode Google's encoded polyline format
     */
    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = mutableListOf<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0

            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)

            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0

            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)

            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            poly.add(LatLng(lat.toDouble() / 1E5, lng.toDouble() / 1E5))
        }

        return poly
    }

    fun shutdown() {
        geoApiContext.shutdown()
    }
}