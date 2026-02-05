package com.startupstudios.safetynet.ui.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.ActivityQuickSosBinding
import com.startupstudios.safetynet.service.SOSForegroundService
import com.startupstudios.safetynet.ui.auth.LoginActivity
import com.startupstudios.safetynet.utils.Constants
import com.startupstudios.safetynet.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * Quick SOS activity launched from widget.
 * Shows a countdown before triggering SOS, allowing user to cancel.
 */
@AndroidEntryPoint
class QuickSOSActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "QuickSOSActivity"
        private const val COUNTDOWN_SECONDS = 5
    }

    private lateinit var binding: ActivityQuickSosBinding
    private val viewModel: SOSViewModel by viewModels()

    @Inject
    lateinit var fusedLocationClient: FusedLocationProviderClient

    private var countDownTimer: CountDownTimer? = null
    private var currentLocation: Location? = null
    private val cancellationTokenSource = CancellationTokenSource()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show on lock screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        binding = ActivityQuickSosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Check if logged in
        if (!checkIfLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setupViews()
        getCurrentLocation()
        startCountdown()
        observeViewModel()
    }

    private fun checkIfLoggedIn(): Boolean {
        return runBlocking {
            viewModel.isLoggedIn.first()
        }
    }

    private fun setupViews() {
        binding.btnCancel.setOnClickListener {
            cancelAndFinish()
        }

        binding.btnTriggerNow.setOnClickListener {
            countDownTimer?.cancel()
            triggerSOS()
        }
    }

    private fun getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Location permission required", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        ).addOnSuccessListener { location ->
            currentLocation = location
            Log.d(TAG, "Location obtained: ${location?.latitude}, ${location?.longitude}")
        }.addOnFailureListener { e ->
            Log.e(TAG, "Failed to get location", e)
            // Try last known location
            fusedLocationClient.lastLocation.addOnSuccessListener { lastLocation ->
                currentLocation = lastLocation
            }
        }
    }

    private fun startCountdown() {
        vibrateDevice()

        countDownTimer = object : CountDownTimer(COUNTDOWN_SECONDS * 1000L, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = (millisUntilFinished / 1000).toInt() + 1
                binding.tvCountdown.text = seconds.toString()
                binding.tvMessage.text = "SOS will be triggered in $seconds seconds"

                // Vibrate each second
                vibrateDevice(duration = 100)
            }

            override fun onFinish() {
                triggerSOS()
            }
        }.start()
    }

    private fun triggerSOS() {
        val location = currentLocation
        if (location == null) {
            Toast.makeText(this, "Unable to get location. Please try again.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        binding.tvCountdown.text = "..."
        binding.tvMessage.text = "Sending SOS..."
        binding.btnCancel.isEnabled = false
        binding.btnTriggerNow.isEnabled = false

        // Use default SOS type for quick SOS
        viewModel.triggerSOS(
            latitude = location.latitude,
            longitude = location.longitude,
            sosType = Constants.SOSType.OTHER,
            description = "Quick SOS from widget"
        )
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.sosState.collectLatest { result ->
                when (result) {
                    is Resource.Loading -> {
                        // Already showing loading state
                    }
                    is Resource.Success -> {
                        result.data?.let { response ->
                            // Start SOS service
                            startSOSService(response.sosId)

                            // Navigate to SOS Active screen
                            val intent = Intent(this@QuickSOSActivity, SOSActiveActivity::class.java).apply {
                                putExtra(Constants.Extra.SOS_ID, response.sosId)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            startActivity(intent)
                            finish()
                        }
                    }
                    is Resource.Error -> {
                        Toast.makeText(this@QuickSOSActivity, result.message, Toast.LENGTH_LONG).show()
                        finish()
                    }
                }
            }
        }
    }

    private fun startSOSService(sosId: String) {
        val serviceIntent = Intent(this, SOSForegroundService::class.java).apply {
            action = SOSForegroundService.ACTION_START_SOS
            putExtra(Constants.Extra.SOS_ID, sosId)
            putExtra(Constants.Extra.SOS_TYPE, Constants.SOSType.OTHER)
        }
        startForegroundService(serviceIntent)
    }

    private fun vibrateDevice(duration: Long = 500) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(duration)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vibration error", e)
        }
    }

    private fun cancelAndFinish() {
        countDownTimer?.cancel()
        cancellationTokenSource.cancel()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        cancellationTokenSource.cancel()
    }

    override fun onBackPressed() {
        cancelAndFinish()
    }
}