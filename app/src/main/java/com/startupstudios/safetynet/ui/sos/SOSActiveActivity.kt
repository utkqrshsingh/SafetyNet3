package com.startupstudios.safetynet.ui.sos

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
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
import com.startupstudios.safetynet.databinding.ActivitySosActiveBinding
import com.startupstudios.safetynet.service.SOSForegroundService
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.sos.adapters.HelpersAdapter
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.EmergencyUtils
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SOSActiveActivity : BaseActivity<ActivitySosActiveBinding>(), OnMapReadyCallback {

    private val viewModel: SOSActiveViewModel by viewModels()

    private var googleMap: GoogleMap? = null
    private var userMarker: Marker? = null
    private val helperMarkers = mutableMapOf<String, Marker>()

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
            viewModel.helperUpdates.collectLatest { event ->
                when (event.status) {
                    "accepted" -> {
                        showToast("${event.helperName} is on the way!")
                        binding.tvStatus.text = "Help is on the way!"
                        binding.tvStatus.setTextColor(getColor(R.color.success_green))
                        event.latitude?.let { lat ->
                            event.longitude?.let { lng ->
                                addOrUpdateHelperMarker(event.helperId, lat, lng, event.helperName ?: "Helper")
                            }
                        }
                    }
                    "arrived" -> {
                        showToast("${event.helperName} has arrived!")
                        binding.tvStatus.text = "Helper has arrived!"
                        binding.btnResolve.visibility = View.VISIBLE
                    }
                }
                viewModel.loadSOSDetails(sosId)
            }
        }

        lifecycleScope.launch {
            viewModel.helperLocationUpdates.collectLatest { event ->
                addOrUpdateHelperMarker(event.oderId, event.latitude, event.longitude, "Helper")
            }
        }

        lifecycleScope.launch {
            viewModel.sosStatusUpdates.collectLatest { event ->
                when (event.status) {
                    "cancelled", "resolved" -> {
                        showToast("SOS has been ${event.status}")
                        stopSOSService()
                        finish()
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
                        // TODO: Navigate to rating screen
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

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isMyLocationButtonEnabled = false
            isCompassEnabled = true
        }

        // Load SOS details to show location
        viewModel.loadSOSDetails(sosId)
    }

    private fun updateMapWithLocation(latitude: Double, longitude: Double) {
        val userLocation = LatLng(latitude, longitude)

        if (userMarker == null) {
            userMarker = googleMap?.addMarker(
                MarkerOptions()
                    .position(userLocation)
                    .title("Your Location")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
            )
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(userLocation, 15f))
        } else {
            userMarker?.position = userLocation
        }
    }

    private fun addOrUpdateHelperMarker(
        helperId: String,
        latitude: Double,
        longitude: Double,
        name: String
    ) {
        val helperLocation = LatLng(latitude, longitude)

        helperMarkers[helperId]?.let { marker ->
            marker.position = helperLocation
        } ?: run {
            googleMap?.addMarker(
                MarkerOptions()
                    .position(helperLocation)
                    .title(name)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
            )?.let { marker ->
                helperMarkers[helperId] = marker
            }
        }

        // Adjust camera to show all markers
        fitAllMarkers()
    }

    private fun fitAllMarkers() {
        if (helperMarkers.isEmpty()) return

        val builder = LatLngBounds.Builder()
        userMarker?.position?.let { builder.include(it) }
        helperMarkers.values.forEach { marker ->
            builder.include(marker.position)
        }

        try {
            val bounds = builder.build()
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
        } catch (e: Exception) {
            // Not enough markers
        }
    }

    private fun updateUI(status: String, helpers: List<HelperData>) {
        binding.tvStatus.text = when (status) {
            Constants.SOSStatus.ACTIVE -> "Waiting for helpers..."
            Constants.SOSStatus.HELP_COMING -> "Help is on the way!"
            Constants.SOSStatus.RESOLVED -> "Resolved"
            else -> status.replaceFirstChar { it.uppercase() }
        }

        binding.tvStatus.setTextColor(
            when (status) {
                Constants.SOSStatus.ACTIVE -> getColor(R.color.warning_orange)
                Constants.SOSStatus.HELP_COMING -> getColor(R.color.success_green)
                else -> getColor(R.color.text_primary)
            }
        )

        if (helpers.isNotEmpty()) {
            binding.tvNoHelpers.visibility = View.GONE
            binding.rvHelpers.visibility = View.VISIBLE
            helpersAdapter.submitList(helpers)

            // Add markers for helpers
            helpers.forEach { helper ->
                helper.latitude?.let { lat ->
                    helper.longitude?.let { lng ->
                        addOrUpdateHelperMarker(helper.id, lat, lng, helper.name)
                    }
                }
            }
        } else {
            binding.tvNoHelpers.visibility = View.VISIBLE
            binding.rvHelpers.visibility = View.GONE
        }

        // Show resolve button if helper arrived
        val hasArrivedHelper = helpers.any { it.status == Constants.ResponseStatus.ARRIVED }
        binding.btnResolve.visibility = if (hasArrivedHelper) View.VISIBLE else View.GONE
    }

    private fun showCancelConfirmation() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cancel SOS?")
            .setMessage("Are you sure you want to cancel this SOS alert? All notified helpers will be informed.")
            .setPositiveButton("Yes, Cancel") { _, _ ->
                viewModel.cancelSOS(sosId)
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
}