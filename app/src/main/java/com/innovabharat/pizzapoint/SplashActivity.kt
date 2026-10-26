package com.innovabharat.pizzapoint

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity

class SplashActivity : AppCompatActivity() {

    private var isSettingsOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        checkNetworkAndProceed()
    }

    override fun onResume() {
        super.onResume()
        if (isSettingsOpen) {
            isSettingsOpen = false
            checkNetworkAndProceed()
        }
    }

    private fun checkNetworkAndProceed() {
        if (!CheckNetwork.isInternetAvailable(this)) {
            showNoInternetDialog()
        } else {
            val intent = Intent(this@SplashActivity, MainActivity::class.java)
            startActivity(intent)
            finish()
        }
    }

    private fun showNoInternetDialog() {
        AlertDialog.Builder(this)
            .setTitle("No Internet Connection")
            .setMessage("Please turn on Mobile Data or Wi-Fi to use The Pizza Point.")
            .setPositiveButton("Open Settings") { dialog, _ ->
                dialog.dismiss()
                isSettingsOpen = true
                openNetworkSettings()
            }
            .setNeutralButton("Retry") { dialog, _ ->
                dialog.dismiss()
                checkNetworkAndProceed()
            }
            .setNegativeButton("Exit") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun openNetworkSettings() {
        try {
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (_: Exception) {
                // Fallback
            }
        }
    }
}