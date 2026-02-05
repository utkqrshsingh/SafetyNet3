package com.startupstudios.safetynet.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.ActivityMainBinding
import com.startupstudios.safetynet.service.LocationService
import com.startupstudios.safetynet.service.SOSForegroundService
import com.startupstudios.safetynet.ui.common.BaseActivity
import com.startupstudios.safetynet.ui.sos.SOSActiveActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.PermissionUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : BaseActivity<ActivityMainBinding>() {

    private val viewModel: MainViewModel by viewModels()
    private lateinit var navController: NavController

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            checkNotificationPermission()
        } else {
            showPermissionDeniedDialog()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            showToast("Notifications are important for receiving SOS alerts")
        }
    }

    override fun getViewBinding(): ActivityMainBinding {
        return ActivityMainBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupNavigation()
        checkPermissions()
        checkForActiveSOS()
        observeHelperStatus()
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        binding.bottomNavigation.setupWithNavController(navController)

        // Handle destination changes
        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.sosFragment,
                R.id.helperFragment,
                R.id.contactsFragment,
                R.id.profileFragment -> {
                    binding.bottomNavigation.visibility = View.VISIBLE
                }
                else -> {
                    binding.bottomNavigation.visibility = View.GONE
                }
            }
        }
    }

    private fun checkPermissions() {
        if (!PermissionUtils.hasLocationPermission(this)) {
            showLocationPermissionRationale()
        } else {
            checkNotificationPermission()
        }
    }

    private fun showLocationPermissionRationale() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Location Permission Required")
            .setMessage("SafetyNet needs access to your location to send accurate SOS alerts and find nearby helpers.")
            .setPositiveButton("Grant Permission") { _, _ ->
                locationPermissionLauncher.launch(PermissionUtils.getLocationPermissions())
            }
            .setNegativeButton("Not Now") { dialog, _ ->
                dialog.dismiss()
                showToast("Location permission is required for SOS features")
            }
            .setCancelable(false)
            .show()
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!PermissionUtils.hasNotificationPermission(this)) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun showPermissionDeniedDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Permission Required")
            .setMessage("Location permission is essential for SafetyNet to work properly. Please grant the permission from Settings.")
            .setPositiveButton("Open Settings") { _, _ ->
                openAppSettings()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openAppSettings() {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    private fun checkForActiveSOS() {
        // Check if there's an active SOS and navigate to it
        if (SOSForegroundService.isRunning && SOSForegroundService.activeSosId != null) {
            val intent = Intent(this, SOSActiveActivity::class.java).apply {
                putExtra(Constants.Extra.SOS_ID, SOSForegroundService.activeSosId)
            }
            startActivity(intent)
        }
    }

    private fun observeHelperStatus() {
        lifecycleScope.launch {
            viewModel.isHelperActive.collectLatest { isActive ->
                if (isActive && !LocationService.isRunning) {
                    // Start location service for helpers
                    startHelperLocationService()
                }
            }
        }
    }

    private fun startHelperLocationService() {
        if (PermissionUtils.hasLocationPermission(this) &&
            PermissionUtils.hasBackgroundLocationPermission(this)
        ) {
            val intent = Intent(this, LocationService::class.java).apply {
                action = LocationService.ACTION_START
            }
            startForegroundService(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh active SOS check
        checkForActiveSOS()
    }
}