package com.startupstudios.safetynet.ui.splash

import androidx.lifecycle.ViewModel
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val preferenceManager: PreferenceManager
) : ViewModel() {

    val isLoggedIn: Flow<Boolean> = preferenceManager.isLoggedIn
    val isAadhaarVerified: Flow<Boolean> = preferenceManager.isAadhaarVerified
}