package com.urbandevicemanager.companion

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

class LockStateManager(private val context: Context) {
    private val dpm: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val adminComponent =
        ComponentName(context, UrbanDeviceAdminReceiver::class.java)

    fun isAdminActive(): Boolean {
        return dpm.isAdminActive(adminComponent)
    }

    fun lockDeviceNow() {
        if (isAdminActive()) {
            dpm.lockNow()
        }
    }
}
