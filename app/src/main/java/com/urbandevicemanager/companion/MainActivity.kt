package com.urbandevicemanager.companion

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var lockStateManager: LockStateManager
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        lockStateManager = LockStateManager(this)
        statusText = findViewById(R.id.statusText)

        val enableAdminBtn: Button = findViewById(R.id.enableAdminBtn)
        val lockNowBtn: Button = findViewById(R.id.lockNowBtn)

        enableAdminBtn.setOnClickListener {
            val adminComponent = ComponentName(this, UrbanDeviceAdminReceiver::class.java)
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Enable Device Admin to support remote lock management."
                )
            }
            startActivity(intent)
        }

        lockNowBtn.setOnClickListener {
            lockStateManager.lockDeviceNow()
        }

        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        statusText.text = if (lockStateManager.isAdminActive()) {
            "Device Admin: Active"
        } else {
            "Device Admin: Inactive"
        }
    }
}
