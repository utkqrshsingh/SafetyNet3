package com.startupstudios.safetynet.ui.common

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.viewbinding.ViewBinding
import com.google.android.material.snackbar.Snackbar
import com.startupstudios.safetynet.utils.NetworkUtils

abstract class BaseActivity<VB : ViewBinding> : AppCompatActivity() {

    private var _binding: VB? = null
    protected val binding: VB
        get() = _binding!!

    abstract fun getViewBinding(): VB

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = getViewBinding()
        setContentView(binding.root)
    }

    protected fun showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    protected fun showSnackbar(message: String, duration: Int = Snackbar.LENGTH_SHORT) {
        Snackbar.make(binding.root, message, duration).show()
    }

    protected fun showSnackbarWithAction(
        message: String,
        actionText: String,
        action: () -> Unit
    ) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
            .setAction(actionText) { action() }
            .show()
    }

    protected fun isNetworkAvailable(): Boolean {
        return NetworkUtils.isNetworkAvailable(this)
    }

    protected fun showNetworkError() {
        showSnackbarWithAction(
            "No internet connection",
            "Retry"
        ) {
            onRetryClicked()
        }
    }

    protected open fun onRetryClicked() {
        // Override in child classes
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}