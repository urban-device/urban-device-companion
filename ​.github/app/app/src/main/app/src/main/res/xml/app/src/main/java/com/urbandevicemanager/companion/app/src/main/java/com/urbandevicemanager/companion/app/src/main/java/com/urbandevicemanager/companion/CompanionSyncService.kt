package com.urbandevicemanager.companion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.database.*

class CompanionSyncService : Service() {

    private var ringtone: Ringtone? = null
    private lateinit var lockManager: LockStateManager
    private lateinit var deviceId: String

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("udm_session", MODE_PRIVATE)
        deviceId = prefs.getString("device_id", "") ?: ""
        if (deviceId.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        lockManager = LockStateManager(this, deviceId)
        updateTelemetry(online = true)
        listenForLockFlag()
        listenForCommands()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "udm_sync_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                "Urban Device Sync",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Urban Device Companion")
            .setContentText("Listening for Admin Studio requests")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .build()
        startForeground(101, notif)
    }

    private fun updateTelemetry(online: Boolean) {
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val devRef = FirebaseDatabase.getInstance().getReference("devices").child(deviceId)
        devRef.updateChildren(
            mapOf(
                "online" to online,
                "battery" to batteryPct,
                "lastSeen" to System.currentTimeMillis()
            )
        )
        devRef.child("online").onDisconnect().setValue(false)
    }

    private fun listenForLockFlag() {
        FirebaseDatabase.getInstance().getReference("devices").child(deviceId).child("locked")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val isLocked = snapshot.getValue(Boolean::class.java) ?: false
                    if (isLocked) {
                        lockManager.enforceLock()
                    } else {
                        getSharedPreferences("udm_lock_prefs", MODE_PRIVATE)
                            .edit().putBoolean("is_locked", false).apply()
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun listenForCommands() {
        val cmdRef = FirebaseDatabase.getInstance().getReference("commands").child(deviceId)
        cmdRef.addChildEventListener(object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val status = snapshot.child("status").getValue(String::class.java) ?: ""
                if (status != "pending") return

                val cmdId = snapshot.key ?: return
                val type = snapshot.child("type").getValue(String::class.java) ?: return

                when (type) {
                    "LOCK_DEVICE" -> lockManager.enforceLock(cmdId)
                    "UNLOCK_DEVICE" -> lockManager.releaseUnlock(cmdId)
                    "PLAY_SOUND" -> {
                        playAlert()
                        cmdRef.child(cmdId).child("status").setValue("acknowledged")
                    }
                    "STOP_SOUND" -> {
                        stopAlert()
                        cmdRef.child(cmdId).child("status").setValue("acknowledged")
                    }
                    "FIND_LOCATION" -> {
                        updateTelemetry(true)
                        cmdRef.child(cmdId).child("status").setValue("acknowledged")
                    }
                }
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun playAlert() {
        try {
            stopAlert()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(applicationContext, uri)
            ringtone?.play()
        } catch (_: Exception) {
        }
    }

    private fun stopAlert() {
        try {
            if (ringtone?.isPlaying == true) ringtone?.stop()
        } catch (_: Exception) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
