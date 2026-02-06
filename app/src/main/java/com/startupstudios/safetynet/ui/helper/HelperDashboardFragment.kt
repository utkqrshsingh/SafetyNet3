package com.startupstudios.safetynet.ui.helper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.app.ActivityCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.data.remote.dto.response.NearbySOSData
import com.startupstudios.safetynet.data.remote.firebase.FirestoreManager
import com.startupstudios.safetynet.databinding.FragmentHelperDashboardBinding
import com.startupstudios.safetynet.service.LocationService
import com.startupstudios.safetynet.ui.common.BaseFragment
import com.startupstudios.safetynet.ui.helper.adapters.NearbySOSAdapter
import com.startupstudios.safetynet.ui.maps.MapsHelper
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.PermissionUtils
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HelperDashboardFragment : BaseFragment<FragmentHelperDashboardBinding>(), OnMapReadyCallback {

    private val viewModel: HelperViewModel by viewModels()

    @Inject
    lateinit var mapsHelper: MapsHelper

    @Inject
    lateinit var firestoreManager: FirestoreManager

    @Inject
    lateinit var fusedLocationClient: FusedLocationProviderClient

    private var googleMap: GoogleMap? = null
    private val sosMarkers = mutableMapOf<String, Marker>()
    private lateinit var nearbySOSAdapter: NearbySOSAdapter

    private var currentLatitude: Double = 0.0
    private var currentLongitude: Double = 0.0

    override fun getViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHelperDashboardBinding {
        return FragmentHelperDashboardBinding.inflate(inflater, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupViews()
        setupRecyclerView()
        observeViewModel()
        getCurrentLocation()
    }

    private fun setupViews() {
        binding.switchAvailability.setOnCheckedChangeListener { _, isChecked ->
            viewModel.updateAvailability(isChecked)
            if (isChecked) {
                startLocationService()
                startObservingNearbySOS()
            } else {
                stopLocationService()
            }
        }

        binding.btnBecomeHelper.setOnClickListener {
            startActivity(Intent(requireContext(), RegisterHelperActivity::class.java))
        }

        binding.fabRefresh.setOnClickListener {
            getCurrentLocation()
            viewModel.refreshNearbySOS()
        }

        binding.fabMyLocation.setOnClickListener {
            if (currentLatitude != 0.0 && currentLongitude != 0.0) {
                googleMap?.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(currentLatitude, currentLongitude),
                        14f
                    )
                )
            }
        }
    }

    private fun setupMap() {
        val mapFragment = childFragmentManager.findFragmentById(R.id.map_helper) as? SupportMapFragment
        mapFragment?.getMapAsync(this)
    }

    private fun setupRecyclerView() {
        nearbySOSAdapter = NearbySOSAdapter { sos ->
            navigateToRespondSOS(sos)
        }

        binding.rvNearbySos.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = nearbySOSAdapter
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isHelper.collectLatest { isHelper ->
                if (isHelper) {
                    binding.cardNotHelper.visibility = View.GONE
                    binding.llHelperContent.visibility = View.VISIBLE
                    setupMap()
                    viewModel.loadHelperStats()
                } else {
                    binding.cardNotHelper.visibility = View.VISIBLE
                    binding.llHelperContent.visibility = View.GONE
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isHelperActive.collectLatest { isActive ->
                binding.switchAvailability.isChecked = isActive
                updateAvailabilityUI(isActive)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.nearbySOSState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        binding.progressBar.visibility = View.VISIBLE
                    }
                    is Resource.Success -> {
                        binding.progressBar.visibility = View.GONE
                        result.data?.let { sosList ->
                            updateSOSList(sosList)
                            updateMapMarkers(sosList)
                        }
                    }
                    is Resource.Error -> {
                        binding.progressBar.visibility = View.GONE
                        showToast(result.message ?: "Failed to load nearby SOS")
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.helperStats.collectLatest { stats ->
                stats?.let {
                    binding.tvTotalHelped.text = it.totalHelps.toString()
                    binding.tvRating.text = String.format("%.1f", it.rating)
                    binding.tvResponseTime.text = "${it.avgResponseTime} min"
                }
            }
        }
    }

    /**
     * Observe nearby SOS from Firestore in real-time
     */
    private fun startObservingNearbySOS() {
        if (currentLatitude == 0.0 || currentLongitude == 0.0) return

        viewLifecycleOwner.lifecycleScope.launch {
            firestoreManager.observeNearbyActiveSOS(
                latitude = currentLatitude,
                longitude = currentLongitude,
                radiusKm = 10.0
            ).collectLatest { sosDataList ->
                val sosList = sosDataList.mapNotNull { data ->
                    try {
                        NearbySOSData(
                            id = data["sosId"] as? String ?: return@mapNotNull null,
                            userName = data["userName"] as? String ?: "",
                            sosType = data["sosType"] as? String ?: Constants.SOSType.EMERGENCY,
                            latitude = data["latitude"] as? Double ?: 0.0,
                            longitude = data["longitude"] as? Double ?: 0.0,
                            address = data["address"] as? String,
                            distanceKm = data["distanceKm"] as? Double ?: 0.0,
                            createdAt = (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                                ?: System.currentTimeMillis()
                        )
                    } catch (e: Exception) {
                        null
                    }
                }

                requireActivity().runOnUiThread {
                    updateSOSList(sosList)
                    updateMapMarkers(sosList)

                    // Show alert for new SOS
                    if (sosList.isNotEmpty()) {
                        val nearest = sosList.first()
                        showNewSOSAlert(nearest)
                    }
                }
            }
        }
    }

    private fun showNewSOSAlert(sos: NearbySOSData) {
        // You can show a snackbar or bottom sheet here
        binding.cardNewSOS.visibility = View.VISIBLE
        binding.tvNewSOSInfo.text = "${sos.userName} needs help! (${String.format("%.1f", sos.distanceKm)} km away)"
        binding.btnRespondNow.setOnClickListener {
            navigateToRespondSOS(sos)
        }
        binding.btnDismiss.setOnClickListener {
            binding.cardNewSOS.visibility = View.GONE
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        mapsHelper.configureMapForHelper(map)

        if (PermissionUtils.hasLocationPermission(requireContext())) {
            try {
                map.isMyLocationEnabled = true
            } catch (e: SecurityException) {
                // Handle permission
            }
        }

        map.setOnMarkerClickListener { marker ->
            val sosId = marker.tag as? String
            sosId?.let { id ->
                val sos = nearbySOSAdapter.currentList.find { it.id == id }
                sos?.let { navigateToRespondSOS(it) }
            }
            true
        }

        // Draw 10km radius circle
        if (currentLatitude != 0.0 && currentLongitude != 0.0) {
            mapsHelper.drawRadiusCircle(
                map,
                currentLatitude,
                currentLongitude,
                10000.0 // 10km
            )
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(currentLatitude, currentLongitude),
                    12f
                )
            )
        }
    }

    private fun getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                currentLatitude = it.latitude
                currentLongitude = it.longitude

                viewModel.setCurrentLocation(it.latitude, it.longitude)

                googleMap?.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(it.latitude, it.longitude),
                        13f
                    )
                )

                // Draw helper radius
                googleMap?.let { map ->
                    mapsHelper.drawRadiusCircle(
                        map,
                        it.latitude,
                        it.longitude,
                        10000.0
                    )
                }

                // Start observing if helper is active
                if (binding.switchAvailability.isChecked) {
                    startObservingNearbySOS()
                }
            }
        }
    }

    private fun updateAvailabilityUI(isActive: Boolean) {
        binding.tvStatus.text = if (isActive) "🟢 You are online and available" else "🔴 You are offline"
        binding.tvStatus.setTextColor(
            requireContext().getColor(
                if (isActive) R.color.success_green else R.color.text_secondary
            )
        )
        binding.statusIndicator.setBackgroundResource(
            if (isActive) R.drawable.bg_status_online else R.drawable.bg_status_offline
        )
    }

    private fun updateSOSList(sosList: List<NearbySOSData>) {
        binding.tvNearbyCount.text = "${sosList.size}"

        if (sosList.isEmpty()) {
            binding.tvNoSos.visibility = View.VISIBLE
            binding.rvNearbySos.visibility = View.GONE
            binding.tvNoSos.text = "No active SOS alerts nearby\nStay vigilant!"
        } else {
            binding.tvNoSos.visibility = View.GONE
            binding.rvNearbySos.visibility = View.VISIBLE
            nearbySOSAdapter.submitList(sosList)
        }
    }

    private fun updateMapMarkers(sosList: List<NearbySOSData>) {
        // Clear old markers
        sosMarkers.values.forEach { it.remove() }
        sosMarkers.clear()

        sosList.forEach { sos ->
            val position = LatLng(sos.latitude, sos.longitude)
            val markerColor = when (sos.sosType) {
                Constants.SOSType.MEDICAL -> BitmapDescriptorFactory.HUE_BLUE
                Constants.SOSType.HARASSMENT -> BitmapDescriptorFactory.HUE_RED
                Constants.SOSType.ACCIDENT -> BitmapDescriptorFactory.HUE_ORANGE
                Constants.SOSType.FIRE -> BitmapDescriptorFactory.HUE_YELLOW
                Constants.SOSType.THEFT -> BitmapDescriptorFactory.HUE_VIOLET
                else -> BitmapDescriptorFactory.HUE_RED
            }

            val sosEmoji = when (sos.sosType) {
                Constants.SOSType.MEDICAL -> "🏥"
                Constants.SOSType.HARASSMENT -> "🚨"
                Constants.SOSType.ACCIDENT -> "🚗"
                Constants.SOSType.FIRE -> "🔥"
                Constants.SOSType.THEFT -> "🦹"
                else -> "🆘"
            }

            val marker = googleMap?.addMarker(
                MarkerOptions()
                    .position(position)
                    .title("$sosEmoji ${sos.sosType.uppercase()} - ${sos.userName}")
                    .snippet("${String.format("%.1f", sos.distanceKm)} km away")
                    .icon(BitmapDescriptorFactory.defaultMarker(markerColor))
            )
            marker?.tag = sos.id
            marker?.let { sosMarkers[sos.id] = it }
        }

        // Fit all markers in view
        if (sosList.isNotEmpty() && currentLatitude != 0.0) {
            val allPositions = mutableListOf(LatLng(currentLatitude, currentLongitude))
            allPositions.addAll(sosList.map { LatLng(it.latitude, it.longitude) })
            mapsHelper.fitBoundsToMarkers(googleMap!!, allPositions, 100)
        }
    }

    private fun navigateToRespondSOS(sos: NearbySOSData) {
        val intent = Intent(requireContext(), RespondToSOSActivity::class.java).apply {
            putExtra(Constants.Extra.SOS_ID, sos.id)
            putExtra(Constants.Extra.SOS_TYPE, sos.sosType)
            putExtra(Constants.Extra.LATITUDE, sos.latitude)
            putExtra(Constants.Extra.LONGITUDE, sos.longitude)
        }
        startActivity(intent)
    }

    private fun startLocationService() {
        if (PermissionUtils.hasLocationPermission(requireContext()) &&
            PermissionUtils.hasBackgroundLocationPermission(requireContext())
        ) {
            val intent = Intent(requireContext(), LocationService::class.java).apply {
                action = LocationService.ACTION_START
            }
            requireContext().startForegroundService(intent)

            // Update Firestore with availability
            viewLifecycleOwner.lifecycleScope.launch {
                val userId = viewModel.getUserId()
                firestoreManager.updateHelperLocation(
                    helperId = userId,
                    latitude = currentLatitude,
                    longitude = currentLongitude,
                    isAvailable = true
                )
            }
        } else {
            showToast("Location permissions required to go online")
            binding.switchAvailability.isChecked = false
        }
    }

    private fun stopLocationService() {
        val intent = Intent(requireContext(), LocationService::class.java).apply {
            action = LocationService.ACTION_STOP
        }
        requireContext().startService(intent)

        // Update Firestore with availability
        viewLifecycleOwner.lifecycleScope.launch {
            val userId = viewModel.getUserId()
            firestoreManager.updateHelperLocation(
                helperId = userId,
                latitude = currentLatitude,
                longitude = currentLongitude,
                isAvailable = false
            )
        }
    }

    override fun onResume() {
        super.onResume()
        getCurrentLocation()
        viewModel.refreshNearbySOS()
    }
}