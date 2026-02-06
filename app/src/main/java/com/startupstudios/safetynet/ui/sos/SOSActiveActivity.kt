package com.startupstudios.safetynet.ui.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.data.remote.dto.response.HelperData
import com.startupstudios.safetynet.data.remote.firebase.FirestoreManager
import com.startupstudios.safetynet.databinding.ActivitySosActiveBinding
import com.startupstudios.safetynet.service.SOSForegroundService
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.maps.MapsHelper
import com.startupstudios.safetynet.ui.sos.adapters.HelpersAdapter
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.EmergencyUtils
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SOSActiveActivity : BaseActivity<ActivitySosActiveBinding>(), OnMapReadyCallback {

    private val viewModel: SOSActiveViewModel by viewModels()

    @Inject
    lateinit var mapsHelper: MapsHelper

    @Inject
    lateinit var firestoreManager: FirestoreManager

    private var googleMap: GoogleMap? = null
    private var userMarker: Marker? = null
    private val helperMarkers = mutableMapOf<String, Marker>()
    private val helperRoutes = mutableMapOf<String, Polyline>()
    private var sosRadiusCircle: Circle? = null

    private lateinit var helpersAdapter: HelpersAdapter
    private var sosId: String = ""

    override fun getViewBinding(): ActivitySosActiveBinding {
        return ActivitySosActiveBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sosId = intent.getStringExtra(Constants.Extra.SOS_ID) ?: ""
        if (sosId.isEmpty()) {
            showToast("Invalid SOS")
            finish()
            return
        }

        setupViews()
        setupMap()
        setupRecyclerView()
        setupBackHandler()
        observeViewModel()
        observeFirestoreUpdates()

        viewModel.loadSOSDetails(sosId)
    }

    private fun setupViews() {
        binding.btnCancel.setOnClickListener {
            showCancelConfirmation()
        }

        binding.btnResolve.setOnClickListener {
            showResolveConfirmation()
        }

        binding.btnCall112.setOnClickListener {
            EmergencyUtils.callEmergency(this, Constants.EmergencyNumbers.EMERGENCY)
        }

        binding.fabRefresh.setOnClickListener {
            viewModel.loadSOSDetails(sosId)
        }

        binding.fabMyLocation.setOnClickListener {
            userMarker?.position?.let { pos ->
                googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 16f))
            }
        }
    }

    private fun setupMap() {
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    private fun setupRecyclerView() {
        helpersAdapter = HelpersAdapter(
            onCallClick = { helper -> callHelper(helper) },
            onNavigateClick = { helper -> navigateToHelper(helper) }
        )

        binding.rvHelpers.apply {
            layoutManager = LinearLayoutManager(this@SOSActiveActivity)
            adapter = helpersAdapter
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showCancelConfirmation()
            }
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.sosDetails.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> showLoading(true)
                    is Resource.Success -> {
                        showLoading(false)
                        result.data?.let { sos ->
                            updateUI(sos.status, sos.helpers ?: emptyList())
                            updateMapWithLocation(sos.latitude, sos.longitude)
                        }
                    }
                    is Resource.Error -> {
                        showLoading(false)
                        showToast(result.message ?: "Failed to load SOS details")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.cancelState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> showLoading(true)
                    is Resource.Success -> {
                        showLoading(false)
                        stopSOSService()
                        finish()
                    }
                    is Resource.Error -> {
                        showLoading(false)
                        showToast(result.message ?: "Failed to cancel SOS")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.resolveState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> showLoading(true)
                    is Resource.Success -> {
                        showLoading(false)
                        stopSOSService()
                        showToast("SOS resolved successfully")
                        finish()
                    }
                    is Resource.Error -> {
                        showLoading(false)
                        showToast(result.message ?: "Failed to resolve SOS")
                    }
                }
            }
        }
    }

    /**
     * Observe Firestore for real-time updates
     */
    private fun observeFirestoreUpdates() {
        // Observe SOS status changes
        lifecycleScope.launch {
            firestoreManager.observeSOS(sosId).collectLatest { sosData ->
                sosData?.let { data ->
                    val status = data["status"] as? String ?: return@collectLatest

                    runOnUiThread {
                        updateStatusUI(status)
                    }

                    if (status == Constants.SOSStatus.CANCELLED ||
                        status == Constants.SOSStatus.RESOLVED) {
                        stopSOSService()
                        finish()
                    }

                    // Update location if changed
                    val lat = data["latitude"] as? Double
                    val lng = data["longitude"] as? Double
                    if (lat != null && lng != null) {
                        runOnUiThread {
                            updateMapWithLocation(lat, lng)
                        }
                    }
                }
            }
        }

        // Observe helper responses in real-time
        lifecycleScope.launch {
            firestoreManager.observeHelperResponses(sosId).collectLatest { responses ->
                runOnUiThread {
                    updateHelpersFromFirestore(responses)
                }
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        mapsHelper.configureMapForSOS(map)

        // Enable my location if permission granted
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            map.isMyLocationEnabled = true
        }

        viewModel.loadSOSDetails(sosId)
    }

    private fun updateMapWithLocation(latitude: Double, longitude: Double) {
        val userLocation = LatLng(latitude, longitude)

        if (userMarker == null) {
            userMarker = mapsHelper.addSOSMarker(
                googleMap!!,
                latitude,
                longitude,
                "Your Location (SOS)"
            )
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 15f))

            // Draw SOS radius circle
            sosRadiusCircle = mapsHelper.drawSOSRadius(googleMap!!, latitude, longitude, 10.0)
        } else {
            userMarker?.position = userLocation
            sosRadiusCircle?.center = userLocation
        }
    }

    private fun updateHelpersFromFirestore(responses: List<Map<String, Any>>) {
        val helpers = responses.mapNotNull { data ->
            try {
                HelperData(
                    id = data["helperId"] as? String ?: return@mapNotNull null,
                    name = data["helperName"] as? String ?: "",
                    phone = data["helperPhone"] as? String ?: "",
                    latitude = data["latitude"] as? Double,
                    longitude = data["longitude"] as? Double,
                    status = data["status"] as? String ?: "",
                    etaMinutes = (data["etaMinutes"] as? Long)?.toInt()
                )
            } catch (e: Exception) {
                null
            }
        }

        updateUI(
            if (helpers.any { it.status == Constants.ResponseStatus.ACCEPTED })
                Constants.SOSStatus.HELP_COMING
            else
                Constants.SOSStatus.ACTIVE,
            helpers
        )

        // Update markers for each helper
        helpers.forEach { helper ->
            helper.latitude?.let { lat ->
                helper.longitude?.let { lng ->
                    addOrUpdateHelperMarker(helper.id, lat, lng, helper.name, helper.etaMinutes)

                    // Draw route from helper to user
                    userMarker?.position?.let { userPos ->
                        drawRouteToUser(helper.id, lat, lng, userPos.latitude, userPos.longitude)
                    }
                }
            }
        }
    }

    private fun addOrUpdateHelperMarker(
        helperId: String,
        latitude: Double,
        longitude: Double,
        name: String,
        eta: Int? = null
    ) {
        val helperLocation = LatLng(latitude, longitude)

        helperMarkers[helperId]?.let { marker ->
            marker.position = helperLocation
            marker.snippet = if (eta != null) "ETA: $eta min" else null
        } ?: run {
            val marker = mapsHelper.addHelperMarker(
                googleMap!!,
                latitude,
                longitude,
                name,
                if (eta != null) "ETA: $eta min" else null
            )
            marker?.let { helperMarkers[helperId] = it }
        }

        fitAllMarkers()
    }

    private fun drawRouteToUser(
        helperId: String,
        helperLat: Double,
        helperLng: Double,
        userLat: Double,
        userLng: Double
    ) {
        lifecycleScope.launch {
            val (directions, polyline) = mapsHelper.getAndDrawRoute(
                googleMap!!,
                helperLat, helperLng,
                userLat, userLng,
                getColor(R.color.helper_route_color),
                10f
            )

            polyline?.let {
                // Remove old route if exists
                helperRoutes[helperId]?.remove()
                helperRoutes[helperId] = it
            }
        }
    }

    private fun fitAllMarkers() {
        val positions = mutableListOf<LatLng>()
        userMarker?.position?.let { positions.add(it) }
        helperMarkers.values.forEach { positions.add(it.position) }

        if (positions.size > 1) {
            mapsHelper.fitBoundsToMarkers(googleMap!!, positions, 150)
        }
    }

    private fun updateUI(status: String, helpers: List<HelperData>) {
        updateStatusUI(status)

        if (helpers.isNotEmpty()) {
            binding.tvNoHelpers.visibility = View.GONE
            binding.rvHelpers.visibility = View.VISIBLE
            helpersAdapter.submitList(helpers)

            // Update count
            val acceptedCount = helpers.count {
                it.status == Constants.ResponseStatus.ACCEPTED ||
                        it.status == Constants.ResponseStatus.ARRIVED
            }
            binding.tvHelperCount.text = "$acceptedCount helper(s) responding"
            binding.tvHelperCount.visibility = View.VISIBLE
        } else {
            binding.tvNoHelpers.visibility = View.VISIBLE
            binding.rvHelpers.visibility = View.GONE
            binding.tvHelperCount.visibility = View.GONE
        }

        // Show resolve button if any helper arrived
        val hasArrivedHelper = helpers.any { it.status == Constants.ResponseStatus.ARRIVED }
        binding.btnResolve.visibility = if (hasArrivedHelper) View.VISIBLE else View.GONE
    }

    private fun updateStatusUI(status: String) {
        binding.tvStatus.text = when (status) {
            Constants.SOSStatus.ACTIVE -> "🔴 Waiting for helpers..."
            Constants.SOSStatus.HELP_COMING -> "✅ Help is on the way!"
            Constants.SOSStatus.RESOLVED -> "✔️ Resolved"
            Constants.SOSStatus.CANCELLED -> "❌ Cancelled"
            else -> status.replaceFirstChar { it.uppercase() }
        }

        binding.tvStatus.setTextColor(
            when (status) {
                Constants.SOSStatus.ACTIVE -> getColor(R.color.warning_orange)
                Constants.SOSStatus.HELP_COMING -> getColor(R.color.success_green)
                Constants.SOSStatus.RESOLVED -> getColor(R.color.success_green)
                else -> getColor(R.color.text_primary)
            }
        )

        // Pulse animation for active status
        if (status == Constants.SOSStatus.ACTIVE) {
            binding.pulseIndicator.visibility = View.VISIBLE
            // Start pulse animation
        } else {
            binding.pulseIndicator.visibility = View.GONE
        }
    }

    private fun showCancelConfirmation() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cancel SOS?")
            .setMessage("Are you sure you want to cancel this SOS alert? All notified helpers will be informed.")
            .setPositiveButton("Yes, Cancel") { _, _ ->
                viewModel.cancelSOS(sosId)
                // Also update Firestore
                lifecycleScope.launch {
                    firestoreManager.updateSOSStatus(sosId, Constants.SOSStatus.CANCELLED)
                }
            }
            .setNegativeButton("No, Keep Active", null)
            .show()
    }

    private fun showResolveConfirmation() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Resolve SOS?")
            .setMessage("Has your emergency been resolved?")
            .setPositiveButton("Yes, Resolved") { _, _ ->
                viewModel.resolveSOS(sosId)
                // Also update Firestore
                lifecycleScope.launch {
                    firestoreManager.updateSOSStatus(sosId, Constants.SOSStatus.RESOLVED)
                }
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun callHelper(helper: HelperData) {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:${helper.phone}")
        }
        startActivity(intent)
    }

    private fun navigateToHelper(helper: HelperData) {
        helper.latitude?.let { lat ->
            helper.longitude?.let { lng ->
                EmergencyUtils.openMapsWithDirections(this, lat, lng)
            }
        }
    }

    private fun stopSOSService() {
        val intent = Intent(this, SOSForegroundService::class.java).apply {
            action = SOSForegroundService.ACTION_STOP_SOS
        }
        startService(intent)
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clear map resources
        helperRoutes.values.forEach { it.remove() }
        helperMarkers.values.forEach { it.remove() }
    }
}