package com.volumemixer.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.volumemixer.R
import com.volumemixer.service.FloatingMixerService

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setupUI()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun setupUI() {
        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            requestOverlayPermission()
        }

        findViewById<Button>(R.id.btnLaunchMixer).setOnClickListener {
            if (canDrawOverlays()) {
                FloatingMixerService.start(this)
                // Minimise so the floating panel is visible
                moveTaskToBack(true)
            } else {
                requestOverlayPermission()
            }
        }

        findViewById<Button>(R.id.btnStopMixer).setOnClickListener {
            val intent = Intent(this, FloatingMixerService::class.java)
                .setAction(FloatingMixerService.ACTION_STOP)
            startService(intent)
        }
    }

    private fun updatePermissionStatus() {
        val granted = canDrawOverlays()
        val statusView = findViewById<TextView>(R.id.tvPermissionStatus)
        val grantBtn   = findViewById<Button>(R.id.btnGrantOverlay)
        val launchBtn  = findViewById<Button>(R.id.btnLaunchMixer)

        if (granted) {
            statusView.text = "✅ Overlay permission granted"
            statusView.setTextColor(getColor(android.R.color.holo_green_dark))
            grantBtn.isEnabled  = false
            launchBtn.isEnabled = true
        } else {
            statusView.text = "⚠️ Overlay permission required"
            statusView.setTextColor(getColor(android.R.color.holo_orange_dark))
            grantBtn.isEnabled  = true
            launchBtn.isEnabled = false
        }
    }

    private fun canDrawOverlays() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(this)
        else true

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }
}
