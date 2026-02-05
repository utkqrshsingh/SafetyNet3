package com.startupstudios.safetynet.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import coil.load
import coil.transform.CircleCropTransformation
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.startupstudios.safetynet.BuildConfig
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.FragmentProfileBinding
import com.startupstudios.safetynet.databinding.ItemProfileMenuBinding
import com.startupstudios.safetynet.ui.auth.AadhaarVerificationActivity
import com.startupstudios.safetynet.ui.auth.LoginActivity
import com.startupstudios.safetynet.ui.common.BaseFragment
import com.startupstudios.safetynet.ui.helper.RegisterHelperActivity
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ProfileFragment : BaseFragment<FragmentProfileBinding>() {

    private val viewModel: ProfileViewModel by viewModels()

    override fun getViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentProfileBinding {
        return FragmentProfileBinding.inflate(inflater, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupMenuItems()
        setupClickListeners()
        observeViewModel()

        viewModel.loadProfile()
        viewModel.loadHelperStats()
    }

    private fun setupMenuItems() {
        // Helper Item
        setupMenuItem(
            binding.itemHelper,
            R.drawable.ic_helper_nav,
            "Become a Helper",
            "Help others in emergencies"
        )

        // History Item
        setupMenuItem(
            binding.itemHistory,
            R.drawable.ic_history,
            "SOS History",
            "View your past SOS alerts"
        )

        // Settings Item
        setupMenuItem(
            binding.itemSettings,
            R.drawable.ic_settings,
            "Settings",
            "Notifications, privacy & more"
        )

        // Privacy Item
        setupMenuItem(
            binding.itemPrivacy,
            R.drawable.ic_privacy,
            "Privacy Policy",
            null
        )

        // Terms Item
        setupMenuItem(
            binding.itemTerms,
            R.drawable.ic_document,
            "Terms of Service",
            null
        )

        // About Item
        setupMenuItem(
            binding.itemAbout,
            R.drawable.ic_info,
            "About SafetyNet",
            null
        )

        // Logout Item
        setupMenuItem(
            binding.itemLogout,
            R.drawable.ic_logout,
            "Logout",
            null,
            iconTint = R.color.error_red,
            textColor = R.color.error_red
        )
    }

    private fun setupMenuItem(
        itemBinding: ItemProfileMenuBinding,
        iconRes: Int,
        title: String,
        subtitle: String?,
        iconTint: Int = R.color.primary,
        textColor: Int = R.color.text_primary
    ) {
        itemBinding.apply {
            ivIcon.setImageResource(iconRes)
            ivIcon.setColorFilter(requireContext().getColor(iconTint))
            tvTitle.text = title
            tvTitle.setTextColor(requireContext().getColor(textColor))

            if (subtitle != null) {
                tvSubtitle.text = subtitle
                tvSubtitle.visibility = View.VISIBLE
            } else {
                tvSubtitle.visibility = View.GONE
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnEditProfile.setOnClickListener {
            startActivity(Intent(requireContext(), EditProfileActivity::class.java))
        }

        binding.llVerificationStatus.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.isAadhaarVerified.collectLatest { isVerified ->
                    if (!isVerified) {
                        startActivity(Intent(requireContext(), AadhaarVerificationActivity::class.java))
                    }
                }
            }
        }

        binding.itemHelper.root.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.isHelper.collectLatest { isHelper ->
                    if (isHelper) {
                        // Show helper settings or status
                        showToast("You are already a helper!")
                    } else {
                        startActivity(Intent(requireContext(), RegisterHelperActivity::class.java))
                    }
                }
            }
        }

        binding.itemHistory.root.setOnClickListener {
            // Navigate to history screen
            showToast("SOS History coming soon")
        }

        binding.itemSettings.root.setOnClickListener {
            // Navigate to settings
            showToast("Settings coming soon")
        }

        binding.itemPrivacy.root.setOnClickListener {
            openUrl("https://safetynet.startupstudios.com/privacy")
        }

        binding.itemTerms.root.setOnClickListener {
            openUrl("https://safetynet.startupstudios.com/terms")
        }

        binding.itemAbout.root.setOnClickListener {
            showAboutDialog()
        }

        binding.itemLogout.root.setOnClickListener {
            showLogoutConfirmation()
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.profileState.collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let { user ->
                            updateProfileUI(
                                name = user.name,
                                phone = user.phone,
                                email = user.email,
                                profilePhoto = user.profilePhotoUrl,
                                isAadhaarVerified = user.isAadhaarVerified,
                                isHelper = user.isHelper
                            )
                        }
                    }
                    is Resource.Error -> {
                        showToast(result.message ?: "Failed to load profile")
                    }
                    else -> {}
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.userName.collectLatest { name ->
                name?.let { binding.tvName.text = it }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.userPhone.collectLatest { phone ->
                phone?.let { binding.tvPhone.text = "+91 $it" }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isAadhaarVerified.collectLatest { isVerified ->
                updateVerificationStatus(isVerified)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isHelper.collectLatest { isHelper ->
                updateHelperMenuItem(isHelper)
                binding.cardHelperStats.visibility = if (isHelper) View.VISIBLE else View.GONE
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.helperStats.collectLatest { stats ->
                stats?.let {
                    binding.tvTotalHelps.text = it.totalHelps.toString()
                    binding.tvRating.text = String.format("%.1f ⭐", it.averageRating)
                    binding.tvTrustScore.text = "${(it.averageRating * 20).toInt()}%"
                }
            }
        }

        // Set version
        binding.tvVersion.text = "Version ${BuildConfig.VERSION_NAME}"
    }

    private fun updateProfileUI(
        name: String,
        phone: String,
        email: String?,
        profilePhoto: String?,
        isAadhaarVerified: Boolean,
        isHelper: Boolean
    ) {
        binding.tvName.text = name
        binding.tvPhone.text = "+91 $phone"

        if (!profilePhoto.isNullOrEmpty()) {
            binding.ivProfile.load(profilePhoto) {
                transformations(CircleCropTransformation())
                placeholder(R.drawable.ic_person_placeholder)
                error(R.drawable.ic_person_placeholder)
            }
        }

        updateVerificationStatus(isAadhaarVerified)
        updateHelperMenuItem(isHelper)
        binding.cardHelperStats.visibility = if (isHelper) View.VISIBLE else View.GONE
    }

    private fun updateVerificationStatus(isVerified: Boolean) {
        if (isVerified) {
            binding.ivVerifiedBadge.visibility = View.VISIBLE
            binding.llVerificationStatus.setBackgroundResource(R.drawable.bg_verification_badge_verified)
            binding.tvVerificationStatus.text = "Aadhaar Verified"
            binding.ivVerificationIcon.setImageResource(R.drawable.ic_verified)
        } else {
            binding.ivVerifiedBadge.visibility = View.GONE
            binding.llVerificationStatus.setBackgroundResource(R.drawable.bg_verification_badge_pending)
            binding.tvVerificationStatus.text = "Verify Aadhaar"
            binding.ivVerificationIcon.setImageResource(R.drawable.ic_warning)
        }
    }

    private fun updateHelperMenuItem(isHelper: Boolean) {
        if (isHelper) {
            setupMenuItem(
                binding.itemHelper,
                R.drawable.ic_helper_nav,
                "Helper Dashboard",
                "You are a verified helper",
                iconTint = R.color.success_green
            )
        } else {
            setupMenuItem(
                binding.itemHelper,
                R.drawable.ic_helper_nav,
                "Become a Helper",
                "Help others in emergencies"
            )
        }
    }

    private fun showAboutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("About SafetyNet")
            .setMessage(
                "SafetyNet is a community-based emergency response app that connects people in distress with nearby verified helpers.\n\n" +
                        "Version: ${BuildConfig.VERSION_NAME}\n" +
                        "Build: ${BuildConfig.VERSION_CODE}\n\n" +
                        "© 2024 Startup Studios"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showLogoutConfirmation() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Logout") { _, _ ->
                viewModel.logout {
                    navigateToLogin()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun navigateToLogin() {
        val intent = Intent(requireContext(), LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        requireActivity().finish()
    }

    private fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            showToast("Unable to open link")
        }
    }
}