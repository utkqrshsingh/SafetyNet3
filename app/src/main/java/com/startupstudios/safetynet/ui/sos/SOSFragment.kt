package com.startupstudios.safetynet.ui.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.FragmentSosBinding
import com.startupstudios.safetynet.service.SOSForegroundService
import com.startupstudios.safetynet.ui.common.BaseFragment
import com.startupstudios.safetynet.ui.common.LoadingDialog
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.PermissionUtils
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SOSFragment : BaseFragment<FragmentSosBinding>() {

    private val viewModel: SOSViewModel by viewModels()

    private var holdTimer: CountDownTimer? = null
    private var isHolding = false
    private var loadingDialog: LoadingDialog? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            viewModel.startLocationUpdates()
        } else {
            showToast("Location permission is required for SOS")
        }
    }

    override fun getViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSosBinding {
        return FragmentSosBinding.inflate(inflater, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        checkLocationPermission()
        setupSOSButton()
        setupSOSTypeSelection()
        setupEmergencyButtons()
        observeViewModel()
    }

    private fun checkLocationPermission() {
        if (!PermissionUtils.hasLocationPermission(requireContext())) {
            locationPermissionLauncher.launch(PermissionUtils.getLocationPermissions())
        } else {
            viewModel.startLocationUpdates()
        }
    }

    private fun setupSOSButton() {
        binding.btnSos.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startHoldTimer()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    cancelHoldTimer()
                    true
                }
                else -> false
            }
        }
    }

    private fun startHoldTimer() {
        if (!PermissionUtils.hasLocationPermission(requireContext())) {
            showToast("Location permission required")
            return
        }

        isHolding = true
        binding.btnSos.setBackgroundResource(R.drawable.bg_sos_button_pressed)

        // Start vibration
        vibrateDevice(100)

        holdTimer = object : CountDownTimer(Constants.Limits.SOS_HOLD_DURATION, 100) {
            override fun onTick(millisUntilFinished: Long) {
                val progress = ((Constants.Limits.SOS_HOLD_DURATION - millisUntilFinished).toFloat() /
                        Constants.Limits.SOS_HOLD_DURATION * 100).toInt()
                binding.progressSos.progress = progress

                val seconds = (millisUntilFinished / 1000) + 1
                binding.tvHoldInstruction.text = "Hold for $seconds..."
            }

            override fun onFinish() {
                if (isHolding) {
                    triggerSOS()
                }
            }
        }.start()
    }

    private fun cancelHoldTimer() {
        isHolding = false
        holdTimer?.cancel()
        binding.btnSos.setBackgroundResource(R.drawable.bg_sos_button)
        binding.progressSos.progress = 0
        binding.tvHoldInstruction.text = getString(R.string.hold_to_trigger)
    }

    private fun triggerSOS() {
        val sosType = getSelectedSOSType()

        // Strong vibration
        vibrateDevice(longArrayOf(0, 500, 200, 500, 200, 500))

        viewModel.triggerSOS(sosType)
    }

    private fun setupSOSTypeSelection() {
        // Default selection
        binding.chipHarassment.isChecked = true

        binding.chipGroupSosType.setOnCheckedStateChangeListener { _, _ ->
            // Update UI if needed
        }
    }

    private fun getSelectedSOSType(): String {
        return when (binding.chipGroupSosType.checkedChipId) {
            R.id.chip_medical -> Constants.SOSType.MEDICAL
            R.id.chip_accident -> Constants.SOSType.ACCIDENT
            R.id.chip_harassment -> Constants.SOSType.HARASSMENT
            R.id.chip_fire -> Constants.SOSType.FIRE
            R.id.chip_theft -> Constants.SOSType.THEFT
            R.id.chip_violence -> Constants.SOSType.VIOLENCE
            else -> Constants.SOSType.OTHER
        }
    }

    private fun setupEmergencyButtons() {
        binding.btnCall112.setOnClickListener {
            callEmergencyNumber(Constants.EmergencyNumbers.EMERGENCY)
        }

        binding.btnCallPolice.setOnClickListener {
            callEmergencyNumber(Constants.EmergencyNumbers.POLICE)
        }

        binding.btnCallAmbulance.setOnClickListener {
            callEmergencyNumber(Constants.EmergencyNumbers.AMBULANCE)
        }
    }

    private fun callEmergencyNumber(number: String) {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = android.net.Uri.parse("tel:$number")
        }
        startActivity(intent)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.sosState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        showLoading("Sending SOS...")
                        binding.btnSos.isEnabled = false
                    }
                    is Resource.Success -> {
                        hideLoading()
                        binding.btnSos.isEnabled = true
                        cancelHoldTimer()

                        result.data?.let { response ->
                            startSOSService(response.sosId, getSelectedSOSType())
                            navigateToActiveSOSScreen(response.sosId)
                        }
                    }
                    is Resource.Error -> {
                        hideLoading()
                        binding.btnSos.isEnabled = true
                        cancelHoldTimer()
                        showToast(result.message ?: "Failed to send SOS")
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.currentLocation.collectLatest { location ->
                location?.let {
                    binding.tvLocation.text = "📍 Location acquired"
                    binding.tvLocation.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.success_green)
                    )
                } ?: run {
                    binding.tvLocation.text = "📍 Getting location..."
                    binding.tvLocation.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.text_hint)
                    )
                }
            }
        }
    }

    private fun startSOSService(sosId: String, sosType: String) {
        val intent = Intent(requireContext(), SOSForegroundService::class.java).apply {
            action = SOSForegroundService.ACTION_START_SOS
            putExtra(Constants.Extra.SOS_ID, sosId)
            putExtra(Constants.Extra.SOS_TYPE, sosType)
        }
        requireContext().startForegroundService(intent)
    }

    private fun navigateToActiveSOSScreen(sosId: String) {
        val intent = Intent(requireContext(), SOSActiveActivity::class.java).apply {
            putExtra(Constants.Extra.SOS_ID, sosId)
        }
        startActivity(intent)
    }

    private fun vibrateDevice(duration: Long) {
        vibrateDevice(longArrayOf(0, duration))
    }

    private fun vibrateDevice(pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = requireContext()
                    .getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                requireContext().getSystemService(android.content.Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            // Ignore vibration errors
        }
    }

    private fun showLoading(message: String) {
        loadingDialog?.dismiss()
        loadingDialog = LoadingDialog(requireContext(), message)
        loadingDialog?.show()
    }

    private fun hideLoading() {
        loadingDialog?.dismiss()
        loadingDialog = null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        holdTimer?.cancel()
        loadingDialog?.dismiss()
    }
}