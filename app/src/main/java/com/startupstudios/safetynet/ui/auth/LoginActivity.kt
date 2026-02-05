package com.startupstudios.safetynet.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.startupstudios.safetynet.databinding.ActivityLoginBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.ui.main.MainActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidPhone
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LoginActivity : BaseActivity<ActivityLoginBinding>() {

    private val viewModel: AuthViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    override fun getViewBinding(): ActivityLoginBinding {
        return ActivityLoginBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupViews()
        setupTextWatchers()
        observeViewModel()
    }

    private fun setupViews() {
        binding.btnSendOtp.setOnClickListener {
            val phone = binding.etPhone.text.toString().trim()
            if (validatePhone(phone)) {
                hideKeyboard()
                viewModel.sendOTP(phone)
            }
        }

        binding.tvTerms.setOnClickListener {
            // Open terms and conditions
        }
    }

    private fun setupTextWatchers() {
        binding.etPhone.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilPhone.error = null
                binding.btnSendOtp.isEnabled = s?.length == Constants.Limits.PHONE_LENGTH
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.sendOtpState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Sending OTP...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        val phone = binding.etPhone.text.toString().trim()
                        val isNewUser = result.data?.isNewUser ?: false

                        navigateToOTPVerification(phone, isNewUser)
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to send OTP")
                    }
                }
            }
        }
    }

    private fun validatePhone(phone: String): Boolean {
        return when {
            phone.isEmpty() -> {
                binding.tilPhone.error = "Phone number is required"
                false
            }
            !phone.isValidPhone() -> {
                binding.tilPhone.error = "Enter valid 10-digit phone number"
                false
            }
            else -> {
                binding.tilPhone.error = null
                true
            }
        }
    }

    private fun navigateToOTPVerification(phone: String, isNewUser: Boolean) {
        val intent = Intent(this, OTPVerificationActivity::class.java).apply {
            putExtra(Constants.Extra.PHONE_NUMBER, phone)
            putExtra(Constants.Extra.IS_NEW_USER, isNewUser)
        }
        startActivity(intent)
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