package com.startupstudios.safetynet.ui.helper

import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.startupstudios.safetynet.databinding.ActivityRegisterHelperBinding
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RegisterHelperActivity : BaseActivity<ActivityRegisterHelperBinding>() {

    private val viewModel: RegisterHelperViewModel by viewModels()
    private var loadingDialog: LoadingDialog? = null

    override fun getViewBinding(): ActivityRegisterHelperBinding {
        return ActivityRegisterHelperBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupViews()
        observeViewModel()
    }

    private fun setupViews() {
        binding.ivBack.setOnClickListener {
            finish()
        }

        binding.sliderRadius.addOnChangeListener { _, value, _ ->
            binding.tvRadiusValue.text = "${value.toInt()} km"
        }

        binding.btnRegister.setOnClickListener {
            val radius = binding.sliderRadius.value.toInt()
            val skills = getSelectedSkills()
            viewModel.registerAsHelper(skills, radius)
        }

        binding.cbTerms.setOnCheckedChangeListener { _, isChecked ->
            binding.btnRegister.isEnabled = isChecked
        }
    }

    private fun getSelectedSkills(): List<String> {
        val skills = mutableListOf<String>()
        if (binding.chipFirstAid.isChecked) skills.add("first_aid")
        if (binding.chipCpr.isChecked) skills.add("cpr")
        if (binding.chipMedical.isChecked) skills.add("medical")
        if (binding.chipSelfDefense.isChecked) skills.add("self_defense")
        if (binding.chipDriving.isChecked) skills.add("driving")
        if (binding.chipFirefighting.isChecked) skills.add("firefighting")
        return skills
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.registerState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Registering as helper...")
                    }
                    is Resource.Success -> {
                        hideLoading()
                        showToast("You are now a helper! 🎉")
                        finish()
                    }
                    is Resource.Error -> {
                        hideLoading()
                        showSnackbar(result.message ?: "Registration failed")
                    }
                }
            }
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