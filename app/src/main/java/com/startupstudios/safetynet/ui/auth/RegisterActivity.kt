package com.startupstudios.safetynet.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.firebase.messaging.FirebaseMessaging
import com.startupstudios.safetynet.databinding.ActivityRegisterBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidEmail
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@AndroidEntryPoint
class RegisterActivity : BaseActivity<ActivityRegisterBinding>() {

    private val viewModel: AuthViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var phoneNumber: String = ""

    override fun getViewBinding(): ActivityRegisterBinding {
        return ActivityRegisterBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        phoneNumber = intent.getStringExtra(Constants.Extra.PHONE_NUMBER) ?: ""

        setupViews()
        setupTextWatchers()
        observeViewModel()
    }

    private fun setupViews() {
        binding.tvPhoneNumber.text = "+91 $phoneNumber"

        binding.btnRegister.setOnClickListener {
            if (validateInputs()) {
                hideKeyboard()
                register()
            }
        }

        binding.ivBack.setOnClickListener {
            onBackPressed()
        }
    }

    private fun setupTextWatchers() {
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateRegisterButtonState()
            }
            override fun afterTextChanged(s: Editable?) {}
        }

        binding.etName.addTextChangedListener(textWatcher)
        binding.etEmail.addTextChangedListener(textWatcher)
    }

    private fun updateRegisterButtonState() {
        val name = binding.etName.text.toString().trim()
        binding.btnRegister.isEnabled = name.length >= 2
    }

    private fun validateInputs(): Boolean {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()

        binding.tilName.error = null
        binding.tilEmail.error = null

        return when {
            name.isEmpty() -> {
                binding.tilName.error = "Name is required"
                false
            }
            name.length < 2 -> {
                binding.tilName.error = "Name must be at least 2 characters"
                false
            }
            email.isNotEmpty() && !email.isValidEmail() -> {
                binding.tilEmail.error = "Enter a valid email address"
                false
            }
            else -> true
        }
    }

    private fun register() {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim().takeIf { it.isNotEmpty() }

        lifecycleScope.launch {
            val fcmToken = try {
                FirebaseMessaging.getInstance().token.await()
            } catch (e: Exception) {
                null
            }
            viewModel.register(phoneNumber, name, email, fcmToken)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.registerState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Creating account...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        navigateToAadhaarVerification()
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Registration failed")
                    }
                }
            }
        }
    }

    private fun navigateToAadhaarVerification() {
        val intent = Intent(this, AadhaarVerificationActivity::class.java)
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