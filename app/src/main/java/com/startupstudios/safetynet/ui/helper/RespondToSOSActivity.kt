package com.startupstudios.safetynet.ui.helper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.data.remote.firebase.FirestoreManager
import com.startupstudios.safetynet.databinding.ActivityRespondToSosBinding
import com.startupstudios.safetynet.service.HelperResponseService
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.ui.maps.MapsHelper
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.EmergencyUtils
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.formatDistance
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class RespondToSOSActivity : BaseActivity<ActivityRespondToSosBinding>(), OnMapReadyCallback {

    private val viewModel: RespondToSOSViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    @Inject
    lateinit var mapsHelper: MapsHelper

    @Inject
    lateinit var firestoreManager: FirestoreManager

    private var googleMap: GoogleMap? = null
    private var victimMarker: Marker? = null
    private var myMarker: Marker? = null
    private var routePolyline: Polyline? = null

    private var sosId: String = ""
    private var sosType: String = ""
    private var victimLatitude: Double = 0.0
    private var victimLongitude: Double = 0.0

    override fun getViewBinding(): ActivityRespondToSosBinding {
        return ActivityRespondToSosBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sosId = intent.getStringExtra(Constants.Extra.SOS_ID) ?: ""
        sosType = intent.getStringExtra(Constants.Extra.SOS_TYPE) ?: ""
        victimLatitude = intent.getDoubleExtra(Constants.Extra.LATITUDE, 0.0)
        victimLongitude = intent.getDoubleExtra(Constants.Extra.LONGITUDE, 0.0)

        if (sosId.isEmpty()) {
            showToast("Invalid SOS")
            finish()
            return
        }

        setupViews()
        setupMap()
        observeViewModel()
        observeSOSFromFirestore()

        viewModel.loadSOSDetails(sosId)
    }

    private fun setupViews() {
        binding.ivBack.setOnClickListener {
            finish()
        }

        binding.btnAccept.setOnClickListener {
            viewModel.acceptSOS(sosId)
        }

        binding.btnDecline.setOnClickListener {
            viewModel.declineSOS(sosId)
            finish()
        }

        binding.btnCall.setOnClickListener {
            viewModel.sosDetails.value?.let { sos ->
                if (sos is Resource.Success) {
                    val phone = sos.data?.userPhone ?: return@setOnClickListener
                    val intent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:$phone")
                    }
                    startActivity(intent)
                }
            }
        }

        binding.btnNavigate.setOnClickListener {
            EmergencyUtils.openMapsWithDirections(this, victimLatitude, victimLongitude)
        }

        binding.btnArrived.setOnClickListener {
            viewModel.markArrived(sosId)
        }

        binding.fabRefreshRoute.setOnClickListener {
            updateRouteToVictim()
        }

        updateSOSTypeUI()
    }

    private fun updateSOSTypeUI() {
        val (emoji, typeName, color) = when (sosType) {
            Constants.SOSType.MEDICAL -> Triple("🏥", "Medical Emergency", R.color.sos_medical)
            Constants.SOSType.ACCIDENT -> Triple("🚗", "Accident", R.color.sos_accident)
            Constants.SOSType.HARASSMENT -> Triple("🚨", "Harassment", R.color.sos_red)
            Constants.SOSType.FIRE -> Triple("🔥", "Fire", R.color.sos_fire)
            Constants.SOSType.THEFT -> Triple("🦹", "Theft", R.color.sos_theft)
            Constants.SOSType.VIOLENCE -> Triple("⚠️", "Violence", R.color.sos_red)
            else -> Triple("🆘", "Emergency", R.color.sos_red)
        }

        binding.tvSosType.text = "$emoji $typeName"
        binding.cardSosType.setCardBackgroundColor(getColor(color))
    }

    private fun setupMap() {
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.sosDetails.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        binding.progressBar.visibility = View.VISIBLE
                    }
                    is Resource.Success -> {
                        binding.progressBar.visibility = View.GONE
                        result.data?.let { sos ->
                            binding.tvUserName.text = sos.userName
                            binding.tvAddress.text = sos.address ?: "Location shared"
                            victimLatitude = sos.latitude
                            victimLongitude = sos.longitude
                            updateVictimMarker()
                            updateRouteToVictim()
                        }
                    }
                    is Resource.Error -> {
                        binding.progressBar.visibility = View.GONE
                        showToast(result.message ?: "Failed to load SOS details")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.acceptState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Accepting SOS...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        showAcceptedState()
                        startHelperResponseService()

                        // Update Firestore with our response
                        updateHelperResponseInFirestore(Constants.ResponseStatus.ACCEPTED)
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to accept SOS")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.arrivedState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Updating status...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        showToast("You have been marked as arrived!")
                        binding.btnArrived.visibility = View.GONE
                        binding.tvStatus.text = "✅ You have arrived!"
                        binding.tvStatus.setTextColor(getColor(R.color.success_green))

                        // Update Firestore
                        updateHelperResponseStatusInFirestore(Constants.ResponseStatus.ARRIVED)
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to update status")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.currentLocation.collectLatest { location ->
                location?.let {
                    updateMyLocation(it.latitude, it.longitude)

                    val distance = mapsHelper.calculateDistance(
                        it.latitude, it.longitude,
                        victimLatitude, victimLongitude
                    )
                    binding.tvDistance.text = distance.formatDistance()

                    val eta = mapsHelper.estimateETAMinutes(distance)
                    binding.tvEta.text = "ETA: ~$eta min"
                }
            }
        }
    }

    /**
     * Observe SOS from Firestore for real-time victim location updates
     */
    private fun observeSOSFromFirestore() {
        lifecycleScope.launch {
            firestoreManager.observeSOS(sosId).collectLatest { sosData ->
                sosData?.let { data ->
                    // Check if SOS was cancelled or resolved
                    val status = data["status"] as? String
                    if (status == Constants.SOSStatus.CANCELLED ||
                        status == Constants.SOSStatus.RESOLVED) {
                        showToast("SOS has been ${status?.lowercase()}")
                        stopHelperResponseService()
                        finish()
                        return@collectLatest
                    }

                    // Update victim location if changed
                    val lat = data["latitude"] as? Double ?: return@collectLatest
                    val lng = data["longitude"] as? Double ?: return@collectLatest

                    if (lat != victimLatitude || lng != victimLongitude) {
                        victimLatitude = lat
                        victimLongitude = lng
                        runOnUiThread {
                            updateVictimMarker()
                            updateRouteToVictim()
                        }
                    }

                    // Update address if available
                    val address = data["address"] as? String
                    address?.let {
                        runOnUiThread {
                            binding.tvAddress.text = it
                        }
                    }
                }
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        mapsHelper.configureMapForHelper(map)

        // Enable my location
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            map.isMyLocationEnabled = true
        }

        updateVictimMarker()
    }

    private fun updateVictimMarker() {
        if (victimLatitude == 0.0 && victimLongitude == 0.0) return

        val victimLocation = LatLng(victimLatitude, victimLongitude)

        if (victimMarker == null) {
            victimMarker = mapsHelper.addSOSMarker(
                googleMap!!,
                victimLatitude,
                victimLongitude,
                "Person in need",
                binding.tvAddress.text.toString()
            )
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(victimLocation, 15f))
        } else {
            victimMarker?.position = victimLocation
        }
    }

    private fun updateMyLocation(lat: Double, lng: Double) {
        val myLocation = LatLng(lat, lng)

        if (myMarker == null) {
            myMarker = mapsHelper.addHelperMarker(
                googleMap!!,
                lat, lng,
                "You (Helper)"
            )
        } else {
            myMarker?.position = myLocation
        }

        // Fit both markers in view
        victimMarker?.let { victim ->
            mapsHelper.fitBoundsToMarkers(
                googleMap!!,
                listOf(myLocation, victim.position),
                150
            )
        }
    }

    private fun updateRouteToVictim() {
        val currentLocation = viewModel.currentLocation.value ?: return

        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE

            val (directions, polyline) = mapsHelper.getAndDrawRoute(
                googleMap!!,
                currentLocation.latitude,
                currentLocation.longitude,
                victimLatitude,
                victimLongitude,
                getColor(R.color.route_color),
                12f
            )

            binding.progressBar.visibility = View.GONE

            // Remove old route
            routePolyline?.remove()
            routePolyline = polyline

            directions?.let { dir ->
                binding.tvDistance.text = dir.distanceText
                val etaMinutes = (dir.durationSeconds / 60).toInt()
                binding.tvEta.text = "ETA: ~$etaMinutes min"

                // Update ETA in Firestore for victim to see
                firestoreManager.updateHelperResponseLocation(
                    sosId,
                    viewModel.getUserId(),
                    currentLocation.latitude,
                    currentLocation.longitude,
                    etaMinutes
                )
            }
        }
    }

    private fun updateHelperResponseInFirestore(status: String) {
        lifecycleScope.launch {
            val location = viewModel.currentLocation.value ?: return@launch
            val eta = binding.tvEta.text.toString()
                .replace("ETA: ~", "")
                .replace(" min", "")
                .toIntOrNull()

            firestoreManager.addHelperResponse(
                sosId = sosId,
                helperId = viewModel.getUserId(),
                helperName = viewModel.getUserName(),
                helperPhone = viewModel.getUserPhone(),
                latitude = location.latitude,
                longitude = location.longitude,
                status = status,
                etaMinutes = eta
            )
        }
    }

    private fun updateHelperResponseStatusInFirestore(status: String) {
        lifecycleScope.launch {
            firestoreManager.updateHelperResponseStatus(
                sosId = sosId,
                helperId = viewModel.getUserId(),
                status = status
            )
        }
    }

    private fun showAcceptedState() {
        binding.llAcceptDecline.visibility = View.GONE
        binding.llAcceptedActions.visibility = View.VISIBLE
        binding.tvStatus.text = "🚗 You are responding to this SOS"
        binding.tvStatus.setTextColor(getColor(R.color.success_green))

        // Show route update button
        binding.fabRefreshRoute.visibility = View.VISIBLE
    }

    private fun startHelperResponseService() {
        val intent = Intent(this, HelperResponseService::class.java).apply {
            action = HelperResponseService.ACTION_START_RESPONSE
            putExtra(Constants.Extra.SOS_ID, sosId)
            putExtra(Constants.Extra.LATITUDE, victimLatitude)
            putExtra(Constants.Extra.LONGITUDE, victimLongitude)
        }
        startForegroundService(intent)
    }

    private fun stopHelperResponseService() {
        val intent = Intent(this, HelperResponseService::class.java).apply {
            action = HelperResponseService.ACTION_STOP_RESPONSE
        }
        startService(intent)
    }

    private fun showLoading(message: String) {
        loadingDialog?.dismiss()
        loadingDialog = LoadingDialog(this, message)
        loadingDialog?.show()
    }

    private fun hideLoading() {
        loadingDialog?.dismiss()
        loadingDialog = null
    }

    override fun onDestroy() {
        super.onDestroy()
        loadingDialog?.dismiss()
        routePolyline?.remove()
    }
}