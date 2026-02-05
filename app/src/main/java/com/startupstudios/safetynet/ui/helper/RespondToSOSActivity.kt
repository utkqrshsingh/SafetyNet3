package com.startupstudios.safetynet.ui.helper

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.ActivityRespondToSosBinding
import com.startupstudios.safetynet.service.HelperResponseService
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.EmergencyUtils
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.formatDistance
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RespondToSOSActivity : BaseActivity<ActivityRespondToSosBinding>(), OnMapReadyCallback {

    private val viewModel: RespondToSOSViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var googleMap: GoogleMap? = null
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

        // Set SOS type info
        updateSOSTypeUI()
    }

    private fun updateSOSTypeUI() {
        val (emoji, typeName) = when (sosType) {
            Constants.SOSType.MEDICAL -> "🏥" to "Medical Emergency"
            Constants.SOSType.ACCIDENT -> "🚗" to "Accident"
            Constants.SOSType.HARASSMENT -> "🚨" to "Harassment"
            Constants.SOSType.FIRE -> "🔥" to "Fire"
            Constants.SOSType.THEFT -> "🦹" to "Theft"
            Constants.SOSType.VIOLENCE -> "⚠️" to "Violence"
            else -> "🆘" to "Emergency"
        }

        binding.tvSosType.text = "$emoji $typeName"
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
                            updateMapMarker()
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
                        binding.tvStatus.text = "You have arrived!"
                        binding.tvStatus.setTextColor(getColor(R.color.success_green))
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
                    val distance = com.startupstudios.safetynet.utils.LocationUtils.calculateDistance(
                        it.latitude, it.longitude,
                        victimLatitude, victimLongitude
                    )
                    binding.tvDistance.text = distance.formatDistance()

                    val eta = com.startupstudios.safetynet.utils.LocationUtils.estimateTravelTime(distance)
                    binding.tvEta.text = "ETA: ~$eta min"
                }
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map

        map.uiSettings.apply {
            isZoomControlsEnabled = true
        }

        updateMapMarker()
    }

    private fun updateMapMarker() {
        if (victimLatitude == 0.0 && victimLongitude == 0.0) return

        val victimLocation = LatLng(victimLatitude, victimLongitude)

        googleMap?.clear()
        googleMap?.addMarker(
            MarkerOptions()
                .position(victimLocation)
                .title("Person in need")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )
        googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(victimLocation, 15f))
    }

    private fun showAcceptedState() {
        binding.llAcceptDecline.visibility = View.GONE
        binding.llAcceptedActions.visibility = View.VISIBLE
        binding.tvStatus.text = "You are responding to this SOS"
        binding.tvStatus.setTextColor(getColor(R.color.success_green))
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
    }
}