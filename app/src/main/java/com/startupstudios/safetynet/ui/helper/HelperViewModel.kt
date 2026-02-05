package com.startupstudios.safetynet.ui.helper

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.dto.response.HelperStats
import com.startupstudios.safetynet.data.remote.dto.response.NearbySOSData
import com.startupstudios.safetynet.data.remote.websocket.SOSAlertEvent
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HelperViewModel @Inject constructor(
    private val helperRepository: HelperRepository,
    private val preferenceManager: PreferenceManager,
    private val fusedLocationClient: FusedLocationProviderClient
) : ViewModel() {

    val isHelper: Flow<Boolean> = preferenceManager.isHelper
    val isHelperActive: Flow<Boolean> = preferenceManager.isHelperActive

    private val _nearbySOSState = MutableSharedFlow<Resource<List<NearbySOSData>>>()
    val nearbySOSState: SharedFlow<Resource<List<NearbySOSData>>> = _nearbySOSState

    private val _helperStats = MutableStateFlow<HelperStats?>(null)
    val helperStats: StateFlow<HelperStats?> = _helperStats

    private val _availabilityState = MutableSharedFlow<Resource<Unit>>()
    val availabilityState: SharedFlow<Resource<Unit>> = _availabilityState

    // Real-time SOS alerts
    val newSOSAlert: SharedFlow<SOSAlertEvent> = helperRepository.sosAlerts

    private var currentLocation: Location? = null

    fun updateAvailability(isAvailable: Boolean) {
        viewModelScope.launch {
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    currentLocation = location
                    viewModelScope.launch {
                        helperRepository.updateAvailability(
                            isAvailable = isAvailable,
                            latitude = location?.latitude,
                            longitude = location?.longitude
                        ).collect { result ->
                            _availabilityState.emit(result)
                            if (result is Resource.Success && isAvailable) {
                                refreshNearbySOS()
                            }
                        }
                    }
                }
            } catch (e: SecurityException) {
                _availabilityState.emit(Resource.Error("Location permission required"))
            }
        }
    }

    fun refreshNearbySOS() {
        viewModelScope.launch {
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    location?.let { loc ->
                        currentLocation = loc
                        viewModelScope.launch {
                            helperRepository.getNearbySOSAlerts(
                                latitude = loc.latitude,
                                longitude = loc.longitude
                            ).collect { result ->
                                _nearbySOSState.emit(result)
                            }
                        }
                    }
                }
            } catch (e: SecurityException) {
                _nearbySOSState.emit(Resource.Error("Location permission required"))
            }
        }
    }

    fun loadHelperStats() {
        viewModelScope.launch {
            helperRepository.getHelperStats().collect { result ->
                if (result is Resource.Success) {
                    _helperStats.value = result.data
                }
            }
        }
    }

    fun connectSocket() {
        helperRepository.connectSocket()
    }

    fun disconnectSocket() {
        helperRepository.disconnectSocket()
    }
}