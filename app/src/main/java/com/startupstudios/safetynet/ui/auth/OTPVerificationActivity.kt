package com.startupstudios.safetynet.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.firebase.messaging.FirebaseMessaging
import com.startupstudios.safetynet.databinding.ActivityOtpVerificationBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.ui.main.MainActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidOTP
import com.startupstudios.safetynet.utils.maskPhone
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@AndroidEntryPoint
class OTPVerificationActivity : BaseActivity<ActivityOtpVerificationBinding>() {

    private val viewModel: AuthViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var phoneNumber: String = ""
    private var isNewUser: Boolean = false
    private var resendTimer: CountDownTimer? = null

    override fun getViewBinding(): ActivityOtpVerificationBinding {
        return ActivityOtpVerificationBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        phoneNumber = intent.getStringExtra(Constants.Extra.PHONE_NUMBER) ?: ""
        isNewUser = intent.getBooleanExtra(Constants.Extra.IS_NEW_USER, false)

        if (phoneNumber.isEmpty()) {
            finish()
            return
        }

        setupViews()
        setupOTPInput()
        observeViewModel()
        startResendTimer()
    }

    private fun setupViews() {
        binding.tvPhoneNumber.text = "+91 ${phoneNumber.maskPhone()}"

        binding.btnVerify.setOnClickListener {
            val otp = getOTP()
            if (validateOTP(otp)) {
                hideKeyboard()
                verifyOTP(otp)
            }
        }

        binding.tvResendOtp.setOnClickListener {
            if (binding.tvResendOtp.isEnabled) {
                viewModel.sendOTP(phoneNumber)
                startResendTimer()
            }
        }

        binding.ivBack.setOnClickListener {
            onBackPressed()
        }

        binding.tvChangeNumber.setOnClickListener {
            finish()
        }
    }

    private fun setupOTPInput() {
        // Setup OTP input fields
        val otpFields = listOf(
            binding.etOtp1,
            binding.etOtp2,
            binding.etOtp3,
            binding.etOtp4,
            binding.etOtp5,
            binding.etOtp6
        )

        otpFields.forEachIndexed { index, editText ->
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (s?.length == 1 && index < otpFields.size - 1) {
                        otpFields[index + 1].requestFocus()
                    }
                    updateVerifyButtonState()
                }
                override fun afterTextChanged(s: Editable?) {}
            })

            editText.setOnKeyListener { _, keyCode, event ->
                if (keyCode == android.view.KeyEvent.KEYCODE_DEL &&
                    editText.text.isNullOrEmpty() &&
                    index > 0
                ) {
                    otpFields[index - 1].apply {
                        requestFocus()
                        text?.clear()
                    }
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun getOTP(): String {
        return "${binding.etOtp1.text}${binding.etOtp2.text}${binding.etOtp3.text}" +
                "${binding.etOtp4.text}${binding.etOtp5.text}${binding.etOtp6.text}"
    }

    private fun updateVerifyButtonState() {
        val otp = getOTP()
        binding.btnVerify.isEnabled = otp.length == Constants.Limits.OTP_LENGTH
    }

    private fun validateOTP(otp: String): Boolean {
        return when {
            otp.isEmpty() -> {
                showSnackbar("Please enter OTP")
                false
            }
            !otp.isValidOTP() -> {
                showSnackbar("Please enter valid 6-digit OTP")
                false
            }
            else -> true
        }
    }

    private fun verifyOTP(otp: String) {
        lifecycleScope.launch {
            val fcmToken = try {
                FirebaseMessaging.getInstance().token.await()
            } catch (e: Exception) {
                null
            }
            viewModel.verifyOTP(phoneNumber, otp, fcmToken)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.verifyOtpState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Verifying OTP...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        handleVerificationSuccess(result.data)
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Verification failed")
                        clearOTPFields()
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.sendOtpState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        binding.tvResendOtp.isEnabled = false
                    }
                    is Resource.Success -> {
                        showToast("OTP sent successfully")
                    }
                    is Resource.Error -> {
                        showSnackbar(result.message ?: "Failed to resend OTP")
                    }
                }
            }
        }
    }

    private fun handleVerificationSuccess(response: com.startupstudios.safetynet.data.remote.dto.response.AuthResponse?) {
        response?.let {
            if (isNewUser) {
                // Navigate to registration
                navigateToRegistration()
            } else if (!it.user.isAadhaarVerified) {
                // Navigate to Aadhaar verification
                navigateToAadhaarVerification()
            } else {
                // Navigate to main
                navigateToMain()
            }
        }
    }

    private fun navigateToRegistration() {
        val intent = Intent(this, RegisterActivity::class.java).apply {
            putExtra(Constants.Extra.PHONE_NUMBER, phoneNumber)
        }
        startActivity(intent)
        finishAffinity()
    }

    private fun navigateToAadhaarVerification() {
        val intent = Intent(this, AadhaarVerificationActivity::class.java)
        startActivity(intent)
        finishAffinity()
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finishAffinity()
    }

    private fun clearOTPFields() {
        binding.etOtp1.text?.clear()
        binding.etOtp2.text?.clear()
        binding.etOtp3.text?.clear()
        binding.etOtp4.text?.clear()
        binding.etOtp5.text?.clear()
        binding.etOtp6.text?.clear()
        binding.etOtp1.requestFocus()
    }

    private fun startResendTimer() {
        binding.tvResendOtp.isEnabled = false

        resendTimer?.cancel()
        resendTimer = object : CountDownTimer(60000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = millisUntilFinished / 1000
                binding.tvResendOtp.text = "Resend OTP in ${seconds}s"
            }

            override fun onFinish() {
                binding.tvResendOtp.text = "Resend OTP"
                binding.tvResendOtp.isEnabled = true
            }
        }.start()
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
        resendTimer?.cancel()
        loadingDialog?.dismiss()
    }
}