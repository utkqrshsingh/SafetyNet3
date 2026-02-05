package com.startupstudios.safetynet.ui.helper

import android.annotation.SuppressLint
import android.location.Location
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.startupstudios.safetynet.data.remote.dto.response.AcceptSOSResponse
import com.startupstudios.safetynet.data.remote.dto.response.SOSData
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.data.repository.SOSRepository
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RespondToSOSViewModel @Inject constructor(
    private val sosRepository: SOSRepository,
    private val helperRepository: HelperRepository,
    private val fusedLocationClient: FusedLocationProviderClient
) : ViewModel() {

    private val _sosDetails = MutableSharedFlow<Resource<SOSData>>()
    val sosDetails: SharedFlow<Resource<SOSData>> = _sosDetails

    private val _acceptState = MutableSharedFlow<Resource<AcceptSOSResponse>>()
    val acceptState: SharedFlow<Resource<AcceptSOSResponse>> = _acceptState

    private val _declineState = MutableSharedFlow<Resource<Unit>>()
    val declineState: SharedFlow<Resource<Unit>> = _declineState

    private val _arrivedState = MutableSharedFlow<Resource<Unit>>()
    val arrivedState: SharedFlow<Resource<Unit>> = _arrivedState

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        Constants.Location.UPDATE_INTERVAL
    ).build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                _currentLocation.value = location
            }
        }
    }

    init {
        startLocationUpdates()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )

            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                _currentLocation.value = location
            }
        } catch (e: SecurityException) {
            // Handle permission not granted
        }
    }

    fun loadSOSDetails(sosId: String) {
        viewModelScope.launch {
            sosRepository.getSOSDetails(sosId).collect { result ->
                _sosDetails.emit(result)
            }
        }
    }

    fun acceptSOS(sosId: String) {
        val location = _currentLocation.value ?: return

        viewModelScope.launch {
            helperRepository.acceptSOS(
                sosId = sosId,
                latitude = location.latitude,
                longitude = location.longitude
            ).collect { result ->
                _acceptState.emit(result)
            }
        }
    }

    fun declineSOS(sosId: String, reason: String? = null) {
        viewModelScope.launch {
            helperRepository.declineSOS(sosId, reason).collect { result ->
                _declineState.emit(result)
            }
        }
    }

    fun markArrived(sosId: String) {
        viewModelScope.launch {
            helperRepository.markArrived(sosId).collect { result ->
                _arrivedState.emit(result)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }
}