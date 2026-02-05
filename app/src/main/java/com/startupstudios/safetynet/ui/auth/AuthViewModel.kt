package com.startupstudios.safetynet.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.startupstudios.safetynet.data.remote.dto.response.*
import com.startupstudios.safetynet.data.repository.AuthRepository
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    // States
    private val _sendOtpState = MutableSharedFlow<Resource<SendOTPResponse>>()
    val sendOtpState: SharedFlow<Resource<SendOTPResponse>> = _sendOtpState

    private val _verifyOtpState = MutableSharedFlow<Resource<AuthResponse>>()
    val verifyOtpState: SharedFlow<Resource<AuthResponse>> = _verifyOtpState

    private val _registerState = MutableSharedFlow<Resource<AuthResponse>>()
    val registerState: SharedFlow<Resource<AuthResponse>> = _registerState

    private val _aadhaarInitState = MutableSharedFlow<Resource<AadhaarInitResponse>>()
    val aadhaarInitState: SharedFlow<Resource<AadhaarInitResponse>> = _aadhaarInitState

    private val _aadhaarVerifyState = MutableSharedFlow<Resource<AadhaarVerifyResponse>>()
    val aadhaarVerifyState: SharedFlow<Resource<AadhaarVerifyResponse>> = _aadhaarVerifyState

    private val _profileState = MutableSharedFlow<Resource<UserData>>()
    val profileState: SharedFlow<Resource<UserData>> = _profileState

    // Auth status
    val isLoggedIn: Flow<Boolean> = authRepository.isLoggedIn
    val isAadhaarVerified: Flow<Boolean> = authRepository.isAadhaarVerified
    val userName: Flow<String?> = authRepository.userName

    // Send OTP
    fun sendOTP(phone: String) {
        viewModelScope.launch {
            authRepository.sendOTP(phone).collect { result ->
                _sendOtpState.emit(result)
            }
        }
    }

    // Verify OTP
    fun verifyOTP(phone: String, otp: String, fcmToken: String?) {
        viewModelScope.launch {
            authRepository.verifyOTP(phone, otp, fcmToken).collect { result ->
                _verifyOtpState.emit(result)
            }
        }
    }

    // Register
    fun register(phone: String, name: String, email: String?, fcmToken: String?) {
        viewModelScope.launch {
            authRepository.register(phone, name, email, fcmToken).collect { result ->
                _registerState.emit(result)
            }
        }
    }

    // Aadhaar Verification
    fun initiateAadhaarVerification(aadhaarNumber: String) {
        viewModelScope.launch {
            authRepository.initiateAadhaarVerification(aadhaarNumber).collect { result ->
                _aadhaarInitState.emit(result)
            }
        }
    }

    fun verifyAadhaarOTP(transactionId: String, otp: String) {
        viewModelScope.launch {
            authRepository.verifyAadhaarOTP(transactionId, otp).collect { result ->
                _aadhaarVerifyState.emit(result)
            }
        }
    }

    // Profile
    fun getProfile() {
        viewModelScope.launch {
            authRepository.getProfile().collect { result ->
                _profileState.emit(result)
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

    // Logout
    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onComplete()
        }
    }
}