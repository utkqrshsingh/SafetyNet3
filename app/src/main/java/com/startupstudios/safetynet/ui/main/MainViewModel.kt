package com.startupstudios.safetynet.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.dto.response.SOSData
import com.startupstudios.safetynet.data.repository.SOSRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferenceManager: PreferenceManager,
    private val sosRepository: SOSRepository
) : ViewModel() {

    val isLoggedIn: Flow<Boolean> = preferenceManager.isLoggedIn
    val isHelper: Flow<Boolean> = preferenceManager.isHelper
    val isHelperActive: Flow<Boolean> = preferenceManager.isHelperActive
    val userName: Flow<String?> = preferenceManager.userName

    private val _activeSOS = MutableStateFlow<SOSData?>(null)
    val activeSOS: StateFlow<SOSData?> = _activeSOS

    init {
        checkActiveSOS()
    }

    private fun checkActiveSOS() {
        viewModelScope.launch {
            sosRepository.getActiveSOSAlerts().collect { result ->
                if (result is Resource.Success) {
                    _activeSOS.value = result.data
                }
            }
        }
    }

    fun refreshActiveSOS() {
        checkActiveSOS()
    }
}