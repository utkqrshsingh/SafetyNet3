package com.startupstudios.safetynet.ui.contacts

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.ActivityAddContactBinding
import com.startupstudios.safetynet.domain.model.Relationship
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import com.startupstudios.safetynet.utils.hideKeyboard
import com.startupstudios.safetynet.utils.isValidPhone
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AddContactActivity : BaseActivity<ActivityAddContactBinding>() {

    private val viewModel: ContactsViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    private var contactId: String? = null
    private var isEditMode: Boolean = false

    override fun getViewBinding(): ActivityAddContactBinding {
        return ActivityAddContactBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        contactId = intent.getStringExtra(Constants.Extra.CONTACT_ID)
        isEditMode = contactId != null

        setupViews()
        setupRelationshipDropdown()
        setupTextWatchers()
        observeViewModel()

        if (isEditMode) {
            loadContactDetails()
        }
    }

    private fun setupViews() {
        binding.tvTitle.text = if (isEditMode) "Edit Contact" else "Add Contact"

        binding.ivBack.setOnClickListener {
            onBackPressed()
        }

        binding.btnSave.setOnClickListener {
            if (validateInputs()) {
                hideKeyboard()
                saveContact()
            }
        }
    }

    private fun setupRelationshipDropdown() {
        val relationships = Relationship.getAllOptions().map { it.displayName }
        val adapter = ArrayAdapter(this, R.layout.item_dropdown, relationships)
        binding.actvRelationship.setAdapter(adapter)
    }

    private fun setupTextWatchers() {
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateSaveButtonState()
            }
            override fun afterTextChanged(s: Editable?) {}
        }

        binding.etName.addTextChangedListener(textWatcher)
        binding.etPhone.addTextChangedListener(textWatcher)
        binding.actvRelationship.addTextChangedListener(textWatcher)
    }

    private fun updateSaveButtonState() {
        val name = binding.etName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val relationship = binding.actvRelationship.text.toString().trim()

        binding.btnSave.isEnabled = name.isNotEmpty() && phone.length == 10 && relationship.isNotEmpty()
    }

    private fun loadContactDetails() {
        // Load from local DB or API
        // For now, we'll implement basic edit flow
        binding.btnSave.text = "Update Contact"
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.addUpdateState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading(if (isEditMode) "Updating contact..." else "Adding contact...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        showToast(if (isEditMode) "Contact updated" else "Contact added")
                        finish()
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Failed to save contact")
                    }
                }
            }
        }
    }

    private fun validateInputs(): Boolean {
        val name = binding.etName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val relationship = binding.actvRelationship.text.toString().trim()

        binding.tilName.error = null
        binding.tilPhone.error = null
        binding.tilRelationship.error = null

        return when {
            name.isEmpty() -> {
                binding.tilName.error = "Name is required"
                false
            }
            name.length < 2 -> {
                binding.tilName.error = "Name must be at least 2 characters"
                false
            }
            phone.isEmpty() -> {
                binding.tilPhone.error = "Phone number is required"
                false
            }
            !phone.isValidPhone() -> {
                binding.tilPhone.error = "Enter valid 10-digit phone number"
                false
            }
            relationship.isEmpty() -> {
                binding.tilRelationship.error = "Please select relationship"
                false
            }
            else -> true
        }
    }

    private fun saveContact() {
        val name = binding.etName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val relationshipText = binding.actvRelationship.text.toString().trim()
        val relationship = Relationship.getAllOptions()
            .find { it.displayName == relationshipText }
            ?.value ?: "other"

        if (isEditMode && contactId != null) {
            viewModel.updateContact(contactId!!, name, phone, relationship)
        } else {
            viewModel.addContact(name, phone, relationship)
        }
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