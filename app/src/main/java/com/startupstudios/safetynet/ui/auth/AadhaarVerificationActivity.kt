package com.startupstudios.safetynet.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.startupstudios.safetynet.databinding.ActivityAadhaarVerificationBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.ui.main.MainActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidAadhaar
import com.startupstudios.safetynet.utils.isValidOTP
import com.startupstudios.safetynet.utils.maskAadhaar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AadhaarVerificationActivity : BaseActivity<ActivityAadhaarVerificationBinding>() {

    private val viewModel: AuthViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var isOtpSent = false
    private var transactionId: String = ""

    override fun getViewBinding(): ActivityAadhaarVerificationBinding {
        return ActivityAadhaarVerificationBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupViews()
        setupTextWatchers()
        observeViewModel()
    }

    private fun setupViews() {
        binding.btnSendOtp.setOnClickListener {
            val aadhaar = binding.etAadhaar.text.toString().replace(" ", "")
            if (validateAadhaar(aadhaar)) {
                hideKeyboard()
                viewModel.initiateAadhaarVerification(aadhaar)
            }
        }

        binding.btnVerify.setOnClickListener {
            val otp = binding.etOtp.text.toString().trim()
            if (validateOTP(otp)) {
                hideKeyboard()
                viewModel.verifyAadhaarOTP(transactionId, otp)
            }
        }

        binding.tvSkip.setOnClickListener {
            navigateToMain()
        }

        binding.ivBack.setOnClickListener {
            onBackPressed()
        }
    }

    private fun setupTextWatchers() {
        binding.etAadhaar.addTextChangedListener(object : TextWatcher {
            private var isFormatting = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (isFormatting) return
                isFormatting = true

                // Format Aadhaar number with spaces
                val digitsOnly = s.toString().replace(" ", "")
                val formatted = StringBuilder()
                for (i in digitsOnly.indices) {
                    if (i > 0 && i % 4 == 0) {
                        formatted.append(" ")
                    }
                    formatted.append(digitsOnly[i])
                }

                binding.etAadhaar.setText(formatted.toString())
                binding.etAadhaar.setSelection(formatted.length)

                binding.tilAadhaar.error = null
                binding.btnSendOtp.isEnabled = digitsOnly.length == Constants.Limits.AADHAAR_LENGTH

                isFormatting = false
            }
        })

        binding.etOtp.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilOtp.error = null
                binding.btnVerify.isEnabled = s?.length == Constants.Limits.OTP_LENGTH
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.aadhaarInitState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Sending OTP to Aadhaar-linked mobile...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        result.data?.let { response ->
                            transactionId = response.transactionId
                            isOtpSent = true
                            showOtpSection()
                            showToast("OTP sent to Aadhaar-linked mobile")
                        }
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to send OTP")
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.aadhaarVerifyState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Verifying Aadhaar...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        if (result.data?.verified == true) {
                            showToast("Aadhaar verified successfully!")
                            navigateToMain()
                        } else {
                            showSnackbar("Verification failed. Please try again.")
                        }
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Verification failed")
                    }
                }
            }
        }
    }

    private fun validateAadhaar(aadhaar: String): Boolean {
        return when {
            aadhaar.isEmpty() -> {
                binding.tilAadhaar.error = "Aadhaar number is required"
                false
            }
            !aadhaar.isValidAadhaar() -> {
                binding.tilAadhaar.error = "Enter valid 12-digit Aadhaar number"
                false
            }
            else -> {
                binding.tilAadhaar.error = null
                true
            }
        }
    }

    private fun validateOTP(otp: String): Boolean {
        return when {
            otp.isEmpty() -> {
                binding.tilOtp.error = "OTP is required"
                false
            }
            !otp.isValidOTP() -> {
                binding.tilOtp.error = "Enter valid 6-digit OTP"
                false
            }
            else -> {
                binding.tilOtp.error = null
                true
            }
        }
    }

    private fun showOtpSection() {
        binding.otpSection.visibility = View.VISIBLE
        binding.tilAadhaar.isEnabled = false
        binding.btnSendOtp.visibility = View.GONE
        binding.etOtp.requestFocus()
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finishAffinity()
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
        loadingDialog?.dismiss()
    }
}