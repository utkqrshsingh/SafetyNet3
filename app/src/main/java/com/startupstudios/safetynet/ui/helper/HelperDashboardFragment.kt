package com.startupstudios.safetynet.ui.helper

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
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
import com.startupstudios.safetynet.databinding.FragmentHelperDashboardBinding
import com.startupstudios.safetynet.service.LocationService
import com.startupstudios.safetynet.ui.common.BaseFragment
import com.startupstudios.safetynet.ui.helper.adapters.NearbySOSAdapter
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.PermissionUtils
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HelperDashboardFragment : BaseFragment<FragmentHelperDashboardBinding>(), OnMapReadyCallback {

    private val viewModel: HelperViewModel by viewModels()

    private var googleMap: GoogleMap? = null
    private val sosMarkers = mutableMapOf<String, Marker>()
    private lateinit var nearbySOSAdapter: NearbySOSAdapter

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
    }

    private fun setupViews() {
        binding.switchAvailability.setOnCheckedChangeListener { _, isChecked ->
            viewModel.updateAvailability(isChecked)
            if (isChecked) {
                startLocationService()
            } else {
                stopLocationService()
            }
        }

        binding.btnBecomeHelper.setOnClickListener {
            startActivity(Intent(requireContext(), RegisterHelperActivity::class.java))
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
                binding.tvStatus.text = if (isActive) "You are online and available" else "You are offline"
                binding.tvStatus.setTextColor(
                    requireContext().getColor(
                        if (isActive) R.color.success_green else R.color.text_secondary
                    )
                )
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
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.helperStats.collectLatest { stats ->
                stats?.let {
                    binding.tvTotalHelped.text = it.totalHelps.toString()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.newSOSAlert.collectLatest { alert ->
                // Show notification or bottom sheet for new SOS
                showToast("New SOS Alert: ${alert.userName} needs help!")
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isMyLocationButtonEnabled = true
        }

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
    }

    private fun updateSOSList(sosList: List<NearbySOSData>) {
        binding.tvNearbyCount.text = sosList.size.toString()

        if (sosList.isEmpty()) {
            binding.tvNoSos.visibility = View.VISIBLE
            binding.rvNearbySos.visibility = View.GONE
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
                else -> BitmapDescriptorFactory.HUE_VIOLET
            }

            val marker = googleMap?.addMarker(
                MarkerOptions()
                    .position(position)
                    .title("${sos.sosType.uppercase()} - ${sos.userName}")
                    .icon(BitmapDescriptorFactory.defaultMarker(markerColor))
            )
            marker?.tag = sos.id
            marker?.let { sosMarkers[sos.id] = it }
        }

        // Zoom to show all markers
        if (sosList.isNotEmpty()) {
            val firstSOS = sosList.first()
            googleMap?.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(firstSOS.latitude, firstSOS.longitude),
                    12f
                )
            )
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
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNearbySOS()
    }
}