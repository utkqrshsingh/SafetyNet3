package com.startupstudios.safetynet.ui.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.*
import com.google.maps.android.PolyUtil
import com.startupstudios.safetynet.BuildConfig
import com.startupstudios.safetynet.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MapsHelper @Inject constructor(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val TAG = "MapsHelper"
        private const val DIRECTIONS_API_BASE = "https://maps.googleapis.com/maps/api/directions/json"
    }

    // ==================== CAMERA ====================

    fun moveCameraToLocation(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        zoom: Float = 15f,
        animate: Boolean = true
    ) {
        val latLng = LatLng(lat, lng)
        if (animate) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom))
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom))
        }
    }

    fun fitBoundsToMarkers(
        map: GoogleMap,
        markers: List<LatLng>,
        padding: Int = 100,
        animate: Boolean = true
    ) {
        if (markers.isEmpty()) return
        if (markers.size == 1) {
            moveCameraToLocation(map, markers[0].latitude, markers[0].longitude)
            return
        }

        val builder = LatLngBounds.Builder()
        markers.forEach { builder.include(it) }
        val bounds = builder.build()

        if (animate) {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
        }
    }

    // ==================== MARKERS ====================

    fun addSOSMarker(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        title: String = "SOS Location",
        snippet: String? = null
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(lat, lng))
                .title(title)
                .snippet(snippet)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                .zIndex(2f)
        )
    }

    fun addHelperMarker(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        title: String,
        snippet: String? = null
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(lat, lng))
                .title(title)
                .snippet(snippet)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
                .zIndex(1f)
        )
    }

    fun addUserMarker(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        title: String = "You"
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(lat, lng))
                .title(title)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                .zIndex(1.5f)
        )
    }

    fun addCustomMarker(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        title: String,
        drawableRes: Int
    ): Marker? {
        val icon = getBitmapFromVector(drawableRes) ?: return null
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(lat, lng))
                .title(title)
                .icon(BitmapDescriptorFactory.fromBitmap(icon))
        )
    }

    private fun getBitmapFromVector(drawableRes: Int): Bitmap? {
        return try {
            val drawable = ContextCompat.getDrawable(context, drawableRes) ?: return null
            val bitmap = Bitmap.createBitmap(
                drawable.intrinsicWidth,
                drawable.intrinsicHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    // ==================== CIRCLES ====================

    fun drawRadiusCircle(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        radiusMeters: Double,
        strokeColor: Int = Color.parseColor("#4CAF50"),
        fillColor: Int = Color.parseColor("#224CAF50"),
        strokeWidth: Float = 2f
    ): Circle {
        return map.addCircle(
            CircleOptions()
                .center(LatLng(lat, lng))
                .radius(radiusMeters)
                .strokeColor(strokeColor)
                .fillColor(fillColor)
                .strokeWidth(strokeWidth)
        )
    }

    fun drawSOSRadius(
        map: GoogleMap,
        lat: Double,
        lng: Double,
        radiusKm: Double = 10.0
    ): Circle {
        return drawRadiusCircle(
            map = map,
            lat = lat,
            lng = lng,
            radiusMeters = radiusKm * 1000,
            strokeColor = Color.parseColor("#F44336"),
            fillColor = Color.parseColor("#22F44336")
        )
    }

    // ==================== DIRECTIONS & ROUTES ====================

    data class DirectionsResult(
        val durationText: String,
        val durationSeconds: Long,
        val distanceText: String,
        val distanceMeters: Long,
        val polylinePoints: List<LatLng>,
        val startAddress: String?,
        val endAddress: String?
    )

    /**
     * Get directions between two points using Google Directions API
     */
    suspend fun getDirections(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        mode: String = "driving" // driving, walking, bicycling, transit
    ): DirectionsResult? = withContext(Dispatchers.IO) {
        try {
            val url = buildString {
                append(DIRECTIONS_API_BASE)
                append("?origin=$originLat,$originLng")
                append("&destination=$destLat,$destLng")
                append("&mode=$mode")
                append("&key=${BuildConfig.MAPS_API_KEY}")
            }

            val request = Request.Builder()
                .url(url)
                .build()

            val response = okHttpClient.newCall(request).execute()
            val jsonString = response.body?.string() ?: return@withContext null

            val json = JSONObject(jsonString)

            if (json.getString("status") != "OK") {
                Log.e(TAG, "Directions API error: ${json.getString("status")}")
                return@withContext null
            }

            val routes = json.getJSONArray("routes")
            if (routes.length() == 0) return@withContext null

            val route = routes.getJSONObject(0)
            val leg = route.getJSONArray("legs").getJSONObject(0)

            val duration = leg.getJSONObject("duration")
            val distance = leg.getJSONObject("distance")
            val polyline = route.getJSONObject("overview_polyline").getString("points")

            val polylinePoints = PolyUtil.decode(polyline)

            DirectionsResult(
                durationText = duration.getString("text"),
                durationSeconds = duration.getLong("value"),
                distanceText = distance.getString("text"),
                distanceMeters = distance.getLong("value"),
                polylinePoints = polylinePoints,
                startAddress = leg.optString("start_address"),
                endAddress = leg.optString("end_address")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error getting directions", e)
            null
        }
    }

    /**
     * Draw route on map
     */
    fun drawRoute(
        map: GoogleMap,
        points: List<LatLng>,
        color: Int = Color.parseColor("#2196F3"),
        width: Float = 12f
    ): Polyline {
        return map.addPolyline(
            PolylineOptions()
                .addAll(points)
                .color(color)
                .width(width)
                .geodesic(true)
                .startCap(RoundCap())
                .endCap(RoundCap())
                .jointType(JointType.ROUND)
        )
    }

    /**
     * Get directions and draw route on map
     */
    suspend fun getAndDrawRoute(
        map: GoogleMap,
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        color: Int = Color.parseColor("#2196F3"),
        width: Float = 12f
    ): Pair<DirectionsResult?, Polyline?> {
        val directions = getDirections(originLat, originLng, destLat, destLng)
        if (directions == null) return null to null

        val polyline = withContext(Dispatchers.Main) {
            drawRoute(map, directions.polylinePoints, color, width)
        }

        return directions to polyline
    }

    // ==================== MAP CONFIGURATION ====================

    fun configureMapForSOS(map: GoogleMap) {
        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = false // We'll add custom one
            isMapToolbarEnabled = false
            isRotateGesturesEnabled = true
            isTiltGesturesEnabled = false
        }
        map.mapType = GoogleMap.MAP_TYPE_NORMAL
    }

    fun configureMapForHelper(map: GoogleMap) {
        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
            isMapToolbarEnabled = true
            isRotateGesturesEnabled = true
            isTiltGesturesEnabled = true
        }
        map.mapType = GoogleMap.MAP_TYPE_NORMAL
    }

    // ==================== UTILITY ====================

    fun calculateDistance(
        lat1: Double, lng1: Double,
        lat2: Double, lng2: Double
    ): Double {
        val earthRadius = 6371.0 // km
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadius * c
    }

    fun estimateETAMinutes(distanceKm: Double, mode: String = "driving"): Int {
        // Average speeds: driving ~40km/h in city, walking ~5km/h
        val avgSpeedKmh = when (mode) {
            "walking" -> 5.0
            "bicycling" -> 15.0
            else -> 40.0
        }
        return ((distanceKm / avgSpeedKmh) * 60).toInt().coerceAtLeast(1)
    }
}