package com.startupstudios.safetynet.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.*

// View Extensions
fun View.visible() {
    visibility = View.VISIBLE
}

fun View.gone() {
    visibility = View.GONE
}

fun View.invisible() {
    visibility = View.INVISIBLE
}

fun View.visibleIf(condition: Boolean) {
    visibility = if (condition) View.VISIBLE else View.GONE
}

fun View.enable() {
    isEnabled = true
    alpha = 1.0f
}

fun View.disable() {
    isEnabled = false
    alpha = 0.5f
}

// Context Extensions
fun Context.toast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(this, message, duration).show()
}

fun Context.longToast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}

inline fun <reified T : Activity> Context.startActivity(block: Intent.() -> Unit = {}) {
    startActivity(Intent(this, T::class.java).apply(block))
}

// Fragment Extensions
fun Fragment.toast(message: String) {
    context?.toast(message)
}

fun Fragment.hideKeyboard() {
    view?.let { activity?.hideKeyboard(it) }
}

// Activity Extensions
fun Activity.hideKeyboard() {
    hideKeyboard(currentFocus ?: View(this))
}

fun Context.hideKeyboard(view: View) {
    val inputMethodManager = getSystemService(Activity.INPUT_METHOD_SERVICE) as InputMethodManager
    inputMethodManager.hideSoftInputFromWindow(view.windowToken, 0)
}

// Snackbar Extensions
fun View.snackbar(message: String, duration: Int = Snackbar.LENGTH_SHORT) {
    Snackbar.make(this, message, duration).show()
}

fun View.snackbarWithAction(
    message: String,
    actionText: String,
    action: () -> Unit
) {
    Snackbar.make(this, message, Snackbar.LENGTH_LONG)
        .setAction(actionText) { action() }
        .show()
}

// String Extensions
fun String.isValidPhone(): Boolean {
    return this.length == 10 && this.all { it.isDigit() }
}

fun String.isValidAadhaar(): Boolean {
    return this.length == 12 && this.all { it.isDigit() }
}

fun String.isValidOTP(): Boolean {
    return this.length == 6 && this.all { it.isDigit() }
}

fun String.isValidEmail(): Boolean {
    return android.util.Patterns.EMAIL_ADDRESS.matcher(this).matches()
}

fun String.maskPhone(): String {
    return if (this.length >= 10) {
        "XXXXXX${this.takeLast(4)}"
    } else this
}

fun String.maskAadhaar(): String {
    return if (this.length >= 12) {
        "XXXX XXXX ${this.takeLast(4)}"
    } else this
}

// Date Extensions
fun Date.formatToDisplay(): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return formatter.format(this)
}

fun Date.formatToTime(): String {
    val formatter = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return formatter.format(this)
}

fun Date.formatToDate(): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return formatter.format(this)
}

fun String.parseDate(pattern: String = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"): Date? {
    return try {
        SimpleDateFormat(pattern, Locale.getDefault()).parse(this)
    } catch (e: Exception) {
        null
    }
}

// Number Extensions
fun Double.formatDistance(): String {
    return when {
        this < 1.0 -> "${(this * 1000).toInt()} m"
        this < 10.0 -> String.format("%.1f km", this)
        else -> "${this.toInt()} km"
    }
}

fun Int.formatDuration(): String {
    return when {
        this < 60 -> "$this min"
        else -> {
            val hours = this / 60
            val mins = this % 60
            if (mins > 0) "$hours hr $mins min" else "$hours hr"
        }
    }
}