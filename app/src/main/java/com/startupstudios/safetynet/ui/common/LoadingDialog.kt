package com.startupstudios.safetynet.ui.common

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Window
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.databinding.DialogLoadingBinding

class LoadingDialog(
    context: Context,
    private val message: String = "Please wait..."
) : Dialog(context) {

    private lateinit var binding: DialogLoadingBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogLoadingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setCancelable(false)
        setCanceledOnTouchOutside(false)

        binding.tvMessage.text = message
    }

    fun updateMessage(message: String) {
        if (::binding.isInitialized) {
            binding.tvMessage.text = message
        }
    }
}