package com.startupstudios.safetynet.ui.profile

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import coil.load
import coil.transform.CircleCropTransformation
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.ActivityEditProfileBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidEmail
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class EditProfileActivity : BaseActivity<ActivityEditProfileBinding>() {

    private val viewModel: ProfileViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var originalName: String = ""
    private var originalEmail: String = ""

    override fun getViewBinding(): ActivityEditProfileBinding {
        return ActivityEditProfileBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupViews()
        loadCurrentProfile()
        observeViewModel()
    }

    private fun setupViews() {
        binding.ivBack.setOnClickListener {
            onBackPressed()
        }

        binding.btnSave.setOnClickListener {
            if (validateInputs()) {
                hideKeyboard()
                saveProfile()
            }
        }

        binding.ivChangePhoto.setOnClickListener {
            // TODO: Implement photo picker
            showToast("Photo change coming soon")
        }

        // Text watchers to enable save button
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                checkForChanges()
            }
            override fun afterTextChanged(s: Editable?) {}
        }

        binding.etName.addTextChangedListener(textWatcher)
        binding.etEmail.addTextChangedListener(textWatcher)
    }

    private fun loadCurrentProfile() {
        lifecycleScope.launch {
            originalName = viewModel.userName.first() ?: ""
            originalEmail = viewModel.userEmail.first() ?: ""

            binding.etName.setText(originalName)
            binding.etEmail.setText(originalEmail)

            viewModel.profilePhoto.first()?.let { photoUrl ->
                if (photoUrl.isNotEmpty()) {
                    binding.ivProfile.load(photoUrl) {
                        transformations(CircleCropTransformation())
                        placeholder(R.drawable.ic_person_placeholder)
                    }
                }
            }

            viewModel.userPhone.first()?.let { phone ->
                binding.tvPhone.text = "+91 $phone"
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.profileState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Updating profile...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        showToast("Profile updated successfully")
                        finish()
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to update profile")
                    }
                }
            }
        }
    }

    private fun checkForChanges() {
        val currentName = binding.etName.text.toString().trim()
        val currentEmail = binding.etEmail.text.toString().trim()

        val hasChanges = currentName != originalName || currentEmail != originalEmail
        binding.btnSave.isEnabled = hasChanges && currentName.isNotEmpty()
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

    private fun saveProfile() {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim().takeIf { it.isNotEmpty() }

        viewModel.updateProfile(name, email, null)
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