package com.startupstudios.safetynet.data.repository

import android.util.Log
import com.startupstudios.safetynet.data.local.db.dao.UserDao
import com.startupstudios.safetynet.data.local.db.entities.UserEntity
import com.startupstudios.safetynet.data.local.preferences.PreferenceManager
import com.startupstudios.safetynet.data.remote.api.AuthApi
import com.startupstudios.safetynet.data.remote.dto.request.*
import com.startupstudios.safetynet.data.remote.dto.response.*
import com.startupstudios.safetynet.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val userDao: UserDao,
    private val preferenceManager: PreferenceManager
) {
    companion object {
        private const val TAG = "AuthRepository"
    }

    // ==================== Auth Flows ====================

    val isLoggedIn: Flow<Boolean> = preferenceManager.isLoggedIn
    val isAadhaarVerified: Flow<Boolean> = preferenceManager.isAadhaarVerified
    val isHelper: Flow<Boolean> = preferenceManager.isHelper
    val userId: Flow<String?> = preferenceManager.userId
    val userName: Flow<String?> = preferenceManager.userName
    val userPhone: Flow<String?> = preferenceManager.userPhone

    // ==================== Send OTP ====================

    fun sendOTP(phone: String): Flow<Resource<SendOTPResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = SendOTPRequest(phone = phone)
            val response = authApi.sendOTP(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data))
                    Log.d(TAG, "OTP sent successfully to $phone")
                } else {
                    emit(Resource.Error(data.message))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to send OTP"
                emit(Resource.Error(errorMsg))
                Log.e(TAG, "Send OTP failed: $errorMsg")
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Send OTP error", e)
        }
    }

    // ==================== Verify OTP ====================

    fun verifyOTP(
        phone: String,
        otp: String,
        fcmToken: String? = null
    ): Flow<Resource<AuthResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = VerifyOTPRequest(
                phone = phone,
                otp = otp,
                fcmToken = fcmToken
            )
            val response = authApi.verifyOTP(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Save auth data
                    saveUserData(data)
                    emit(Resource.Success(data))
                    Log.d(TAG, "OTP verified successfully for user: ${data.user.id}")
                } else {
                    emit(Resource.Error(data.message ?: "Verification failed"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Verification failed"
                emit(Resource.Error(errorMsg))
                Log.e(TAG, "Verify OTP failed: $errorMsg")
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Verify OTP error", e)
        }
    }

    // ==================== Register ====================

    fun register(
        phone: String,
        name: String,
        email: String? = null,
        fcmToken: String? = null
    ): Flow<Resource<AuthResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = RegisterRequest(
                phone = phone,
                name = name,
                email = email,
                fcmToken = fcmToken
            )
            val response = authApi.register(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    saveUserData(data)
                    emit(Resource.Success(data))
                    Log.d(TAG, "Registration successful for user: ${data.user.id}")
                } else {
                    emit(Resource.Error(data.message ?: "Registration failed"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Registration failed"
                emit(Resource.Error(errorMsg))
                Log.e(TAG, "Registration failed: $errorMsg")
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Registration error", e)
        }
    }

    // ==================== Aadhaar Verification ====================

    fun initiateAadhaarVerification(aadhaarNumber: String): Flow<Resource<AadhaarInitResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = AadhaarInitRequest(aadhaarNumber = aadhaarNumber)
            val response = authApi.initiateAadhaarVerification(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    emit(Resource.Success(data))
                    Log.d(TAG, "Aadhaar verification initiated")
                } else {
                    emit(Resource.Error(data.message))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to initiate verification"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Aadhaar init error", e)
        }
    }

    fun verifyAadhaarOTP(
        transactionId: String,
        otp: String
    ): Flow<Resource<AadhaarVerifyResponse>> = flow {
        emit(Resource.Loading())
        try {
            val request = AadhaarVerifyRequest(transactionId = transactionId, otp = otp)
            val response = authApi.verifyAadhaarOTP(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success && data.verified) {
                    preferenceManager.setAadhaarVerified(true)
                    emit(Resource.Success(data))
                    Log.d(TAG, "Aadhaar verified successfully")
                } else {
                    emit(Resource.Error(data.message))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Verification failed"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Aadhaar verify error", e)
        }
    }

    // ==================== Profile ====================

    fun getProfile(): Flow<Resource<UserData>> = flow {
        emit(Resource.Loading())
        try {
            val response = authApi.getProfile()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    // Update local data
                    updateLocalUserData(data.user)
                    emit(Resource.Success(data.user))
                } else {
                    emit(Resource.Error("Failed to get profile"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to get profile"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Get profile error", e)
        }
    }

    fun updateProfile(
        name: String? = null,
        email: String? = null,
        profilePhoto: String? = null
    ): Flow<Resource<UserData>> = flow {
        emit(Resource.Loading())
        try {
            val request = UpdateProfileRequest(
                name = name,
                email = email,
                profilePhoto = profilePhoto
            )
            val response = authApi.updateProfile(request)

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                if (data.success) {
                    updateLocalUserData(data.user)
                    emit(Resource.Success(data.user))
                    Log.d(TAG, "Profile updated successfully")
                } else {
                    emit(Resource.Error("Failed to update profile"))
                }
            } else {
                val errorMsg = response.errorBody()?.string() ?: "Failed to update profile"
                emit(Resource.Error(errorMsg))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.message ?: "Network error occurred"))
            Log.e(TAG, "Update profile error", e)
        }
    }

    // ==================== FCM Token ====================

    suspend fun updateFcmToken(token: String): Boolean {
        return try {
            preferenceManager.saveFcmToken(token)
            val request = FcmTokenRequest(fcmToken = token)
            val response = authApi.updateFcmToken(request)
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "Update FCM token error", e)
            false
        }
    }

    // ==================== Logout ====================

    suspend fun logout(): Boolean {
        return try {
            authApi.logout()
            clearLocalData()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Logout error", e)
            // Still clear local data even if API fails
            clearLocalData()
            true
        }
    }

    // ==================== Helper Functions ====================

    private suspend fun saveUserData(authResponse: AuthResponse) {
        val user = authResponse.user

        // Save to preferences
        preferenceManager.saveAuthData(
            token = authResponse.token,
            userId = user.id,
            name = user.name,
            phone = user.phone,
            email = user.email,
            profilePhoto = user.profilePhotoUrl
        )

        preferenceManager.setAadhaarVerified(user.isAadhaarVerified)
        preferenceManager.setHelperStatus(user.isHelper)

        // Save to Room
        val userEntity = UserEntity(
            id = user.id,
            name = user.name,
            phone = user.phone,
            email = user.email,
            profilePhotoUrl = user.profilePhotoUrl,
            isAadhaarVerified = user.isAadhaarVerified,
            isHelper = user.isHelper,
            isHelperActive = user.isHelperActive,
            trustScore = user.trustScore,
            totalHelpsProvided = user.totalHelpsProvided
        )
        userDao.insertUser(userEntity)
    }

    private suspend fun updateLocalUserData(user: UserData) {
        preferenceManager.updateUserName(user.name)
        user.email?.let { preferenceManager.updateUserEmail(it) }
        user.profilePhotoUrl?.let { preferenceManager.updateProfilePhoto(it) }
        preferenceManager.setAadhaarVerified(user.isAadhaarVerified)
        preferenceManager.setHelperStatus(user.isHelper)

        val userEntity = UserEntity(
            id = user.id,
            name = user.name,
            phone = user.phone,
            email = user.email,
            profilePhotoUrl = user.profilePhotoUrl,
            isAadhaarVerified = user.isAadhaarVerified,
            isHelper = user.isHelper,
            isHelperActive = user.isHelperActive,
            trustScore = user.trustScore,
            totalHelpsProvided = user.totalHelpsProvided,
            updatedAt = System.currentTimeMillis()
        )
        userDao.insertUser(userEntity)
    }

    private suspend fun clearLocalData() {
        preferenceManager.logout()
        userDao.deleteAllUsers()
    }
}