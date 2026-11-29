package com.urbandevicemanager.companion

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import com.google.firebase.database.FirebaseDatabase

class LockStateManager(private val context: Context, private val deviceId: String) {

    private val prefs = context.getSharedPreferences("udm_lock_prefs", Context.MODE_PRIVATE)
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val adminComponent = ComponentName(context, UrbanDeviceAdminReceiver::class.java)
    private val db = FirebaseDatabase.getInstance()

    fun isDeviceAdminActive(): Boolean = dpm.isAdminActive(adminComponent)

    fun isLockedLocally(): Boolean = prefs.getBoolean("is_locked", false)

    fun enforceLock(commandId: String? = null) {
        prefs.edit().putBoolean("is_locked", true).apply()
        db.getReference("devices").child(deviceId).updateChildren(
            mapOf(
                "locked" to true,
                "lockReason" to "Locked by Admin — Remains locked until UNLOCK_DEVICE",
                "lockedAt" to System.currentTimeMillis()
            )
        )
        if (isDeviceAdminActive()) {
            try {
                dpm.lockNow()
            } catch (_: SecurityException) {
            }
        }
        ackCommand(commandId, "locked")
    }

    fun releaseUnlock(commandId: String? = null) {
        prefs.edit().putBoolean("is_locked", false).apply()
        db.getReference("devices").child(deviceId).updateChildren(
            mapOf(
                "locked" to false,
                "lockReason" to null,
                "unlockedAt" to System.currentTimeMillis()
            )
        )
        ackCommand(commandId, "unlocked")
    }

    private fun ackCommand(commandId: String?, result: String) {
        if (commandId == null) return
        db.getReference("commands").child(deviceId).child(commandId).updateChildren(
            mapOf(
                "status" to "acknowledged",
                "result" to result,
                "acknowledgedAt" to System.currentTimeMillis()
            )
        )
    }
}
