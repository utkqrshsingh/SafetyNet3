package com.startupstudios.safetynet.ui.sos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.remote.dto.response.SOSData
import com.startupstudios.safetynet.data.remote.websocket.HelperUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.LocationUpdateEvent
import com.startupstudios.safetynet.data.remote.websocket.SOSStatusEvent
import com.startupstudios.safetynet.data.repository.SOSRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SOSActiveViewModel @Inject constructor(
    private val sosRepository: SOSRepository
) : ViewModel() {

    private val _sosDetails = MutableSharedFlow<Resource<SOSData>>()
    val sosDetails: SharedFlow<Resource<SOSData>> = _sosDetails

    private val _cancelState = MutableSharedFlow<Resource<Unit>>()
    val cancelState: SharedFlow<Resource<Unit>> = _cancelState

    private val _resolveState = MutableSharedFlow<Resource<Unit>>()
    val resolveState: SharedFlow<Resource<Unit>> = _resolveState

    // Real-time updates
    val helperUpdates: SharedFlow<HelperUpdateEvent> = sosRepository.helperUpdates
    val helperLocationUpdates: SharedFlow<LocationUpdateEvent> = sosRepository.helperLocationUpdates
    val sosStatusUpdates: SharedFlow<SOSStatusEvent> = sosRepository.sosStatusUpdates

    fun loadSOSDetails(sosId: String) {
        viewModelScope.launch {
            sosRepository.getSOSDetails(sosId).collect { result ->
                _sosDetails.emit(result)
            }
        }
    }

    fun cancelSOS(sosId: String, reason: String? = null) {
        viewModelScope.launch {
            sosRepository.cancelSOS(sosId, reason).collect { result ->
                _cancelState.emit(result)
            }
        }
    }

    fun resolveSOS(sosId: String, notes: String? = null) {
        viewModelScope.launch {
            sosRepository.resolveSOS(sosId, notes).collect { result ->
                _resolveState.emit(result)
            }
        }
    }
}