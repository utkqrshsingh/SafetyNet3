package com.startupstudios.safetynet.ui.sos

import android.annotation.SuppressLint
import android.location.Location
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.*
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.dto.response.SOSResponse
import com.startupstudios.safetynet.data.repository.SOSRepository
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SOSViewModel @Inject constructor(
    private val sosRepository: SOSRepository,
    private val preferenceManager: PreferenceManager,
    private val fusedLocationClient: FusedLocationProviderClient
) : ViewModel() {

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private val _sosState = MutableSharedFlow<Resource<SOSResponse>>()
    val sosState: SharedFlow<Resource<SOSResponse>> = _sosState

    val isLoggedIn: Flow<Boolean> = preferenceManager.isLoggedIn

    private val locationRequest = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        Constants.Location.UPDATE_INTERVAL
    ).apply {
        setMinUpdateIntervalMillis(Constants.Location.FASTEST_INTERVAL)
        setWaitForAccurateLocation(true)
    }.build()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                _currentLocation.value = location
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )

        // Get last known location immediately
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let { _currentLocation.value = it }
        }
    }

    fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    fun triggerSOS(sosType: String, description: String? = null) {
        val location = _currentLocation.value

        if (location == null) {
            viewModelScope.launch {
                _sosState.emit(Resource.Error("Unable to get location. Please enable GPS."))
            }
            return
        }

        viewModelScope.launch {
            sosRepository.triggerSOS(
                latitude = location.latitude,
                longitude = location.longitude,
                sosType = sosType,
                description = description,
                address = null
            ).collect { result ->
                _sosState.emit(result)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLocationUpdates()
    }
}