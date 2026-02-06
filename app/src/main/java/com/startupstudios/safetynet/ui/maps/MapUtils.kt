package com.startupstudios.safetynet.ui.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.*
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.domain.model.Location

object MapUtils {

    // Default zoom levels
    const val DEFAULT_ZOOM = 15f
    const val SOS_ZOOM = 16f
    const val CITY_ZOOM = 12f

    /**
     * Move camera to a specific location
     */
    fun moveCameraToLocation(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        zoom: Float = DEFAULT_ZOOM,
        animate: Boolean = true
    ) {
        val latLng = LatLng(latitude, longitude)
        if (animate) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom))
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom))
        }
    }

    /**
     * Add SOS marker (red, pulsing effect via custom marker)
     */
    fun addSOSMarker(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        title: String = "SOS Location"
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(latitude, longitude))
                .title(title)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                .zIndex(1f)
        )
    }

    /**
     * Add helper marker (green)
     */
    fun addHelperMarker(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        title: String,
        snippet: String? = null
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(latitude, longitude))
                .title(title)
                .snippet(snippet)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )
    }

    /**
     * Add user marker (blue)
     */
    fun addUserMarker(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        title: String = "You are here"
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(latitude, longitude))
                .title(title)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
        )
    }

    /**
     * Add custom marker from drawable
     */
    fun addCustomMarker(
        context: Context,
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        title: String,
        drawableRes: Int
    ): Marker? {
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(latitude, longitude))
                .title(title)
                .icon(bitmapDescriptorFromVector(context, drawableRes))
        )
    }

    /**
     * Draw radius circle around a point
     */
    fun drawRadiusCircle(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
        strokeColor: Int = Color.parseColor("#4CAF50"),
        fillColor: Int = Color.parseColor("#334CAF50"),
        strokeWidth: Float = 2f
    ): Circle {
        return map.addCircle(
            CircleOptions()
                .center(LatLng(latitude, longitude))
                .radius(radiusMeters)
                .strokeColor(strokeColor)
                .fillColor(fillColor)
                .strokeWidth(strokeWidth)
        )
    }

    /**
     * Draw SOS radius (red tinted)
     */
    fun drawSOSRadius(
        map: GoogleMap,
        latitude: Double,
        longitude: Double,
        radiusKm: Double = 10.0
    ): Circle {
        return drawRadiusCircle(
            map = map,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusKm * 1000,
            strokeColor = Color.parseColor("#F44336"),
            fillColor = Color.parseColor("#22F44336")
        )
    }

    /**
     * Draw polyline between two points (for route)
     */
    fun drawRoute(
        map: GoogleMap,
        points: List<LatLng>,
        color: Int = Color.parseColor("#2196F3"),
        width: Float = 8f
    ): Polyline {
        return map.addPolyline(
            PolylineOptions()
                .addAll(points)
                .color(color)
                .width(width)
                .geodesic(true)
        )
    }

    /**
     * Fit map bounds to show all markers
     */
    fun fitMapToMarkers(
        map: GoogleMap,
        locations: List<Location>,
        padding: Int = 100
    ) {
        if (locations.isEmpty()) return

        val builder = LatLngBounds.Builder()
        locations.forEach { location ->
            builder.include(LatLng(location.latitude, location.longitude))
        }

        val bounds = builder.build()
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding))
    }

    /**
     * Convert vector drawable to BitmapDescriptor for custom markers
     */
    fun bitmapDescriptorFromVector(context: Context, vectorResId: Int): BitmapDescriptor? {
        return try {
            val vectorDrawable = ContextCompat.getDrawable(context, vectorResId) ?: return null
            vectorDrawable.setBounds(0, 0, vectorDrawable.intrinsicWidth, vectorDrawable.intrinsicHeight)
            val bitmap = Bitmap.createBitmap(
                vectorDrawable.intrinsicWidth,
                vectorDrawable.intrinsicHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            vectorDrawable.draw(canvas)
            BitmapDescriptorFactory.fromBitmap(bitmap)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Configure map UI settings for SOS view
     */
    fun configureMapForSOS(map: GoogleMap) {
        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
            isMapToolbarEnabled = false
            isRotateGesturesEnabled = true
            isTiltGesturesEnabled = false
        }
        map.mapType = GoogleMap.MAP_TYPE_NORMAL
    }

    /**
     * Configure map UI settings for helper view
     */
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
}