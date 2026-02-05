package com.startupstudios.safetynet.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.dto.response.HelperStats
import com.startupstudios.safetynet.data.remote.dto.response.UserData
import com.startupstudios.safetynet.data.repository.AuthRepository
import com.startupstudios.safetynet.data.repository.HelperRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val helperRepository: HelperRepository,
    private val preferenceManager: PreferenceManager
) : ViewModel() {

    private val _profileState = MutableSharedFlow<Resource<UserData>>()
    val profileState: SharedFlow<Resource<UserData>> = _profileState

    private val _helperStats = MutableStateFlow<HelperStats?>(null)
    val helperStats: StateFlow<HelperStats?> = _helperStats

    val userName: Flow<String?> = preferenceManager.userName
    val userPhone: Flow<String?> = preferenceManager.userPhone
    val userEmail: Flow<String?> = preferenceManager.userEmail
    val profilePhoto: Flow<String?> = preferenceManager.profilePhoto
    val isAadhaarVerified: Flow<Boolean> = preferenceManager.isAadhaarVerified
    val isHelper: Flow<Boolean> = preferenceManager.isHelper

    fun loadProfile() {
        viewModelScope.launch {
            authRepository.getProfile().collect { result ->
                _profileState.emit(result)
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

    fun updateProfile(name: String?, email: String?, profilePhoto: String?) {
        viewModelScope.launch {
            authRepository.updateProfile(name, email, profilePhoto).collect { result ->
                _profileState.emit(result)
            }
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onComplete()
        }
    }
}