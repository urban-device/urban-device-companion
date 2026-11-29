package com.urbandevicemanager.companion

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var deviceId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()

        val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "DEVICE"
        deviceId = "UDM-${androidId.takeLast(8).uppercase()}"
        getSharedPreferences("udm_session", MODE_PRIVATE).edit()
            .putString("device_id", deviceId)
            .apply()

        renderUi()
    }

    private fun renderUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 60, 44, 44)
            setBackgroundColor(0xFF080A0E.toInt())
        }

        val header = TextView(this).apply {
            text = "URBAN DEVICE COMPANION"
            textSize = 20f
            setTextColor(0xFFF4F6FA.toInt())
        }

        val info = TextView(this).apply {
            text = "Device ID: $deviceId\nAccount: ${auth.currentUser?.email ?: "Signed Out"}"
            textSize = 13f
            setTextColor(0xFFA8B2C4.toInt())
            setPadding(0, 10, 0, 20)
        }

        val emailBox = EditText(this).apply {
            hint = "Gmail Address (e.g. user@gmail.com)"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF6C768A.toInt())
        }

        val passBox = EditText(this).apply {
            hint = "Password (at least 6 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF6C768A.toInt())
        }

        val signUpBtn = Button(this).apply { text = "Sign Up (Gmail + Password)" }
        val loginBtn = Button(this).apply { text = "Login (Gmail + Password)" }

        val codeBox = EditText(this).apply {
            hint = "6-Digit Pairing Code from Admin Studio"
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF6C768A.toInt())
        }

        val pairBtn = Button(this).apply { text = "Send Pairing Request" }
        val adminBtn = Button(this).apply { text = "Enable Lock Permission (Device Admin)" }
        val serviceBtn = Button(this).apply { text = "Start Background Sync" }

        signUpBtn.setOnClickListener {
            val email = emailBox.text.toString().trim()
            val pass = passBox.text.toString()
            if (!email.contains("@") || pass.length < 6) {
                Toast.makeText(this, "Enter valid Gmail & 6+ char password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    info.text = "Device ID: $deviceId\nAccount: ${it.user?.email}"
                    Toast.makeText(this, "Signed up with Gmail!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Sign up failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }

        loginBtn.setOnClickListener {
            val email = emailBox.text.toString().trim()
            val pass = passBox.text.toString()
            if (email.isEmpty() || pass.isEmpty()) return@setOnClickListener
            auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    info.text = "Device ID: $deviceId\nAccount: ${it.user?.email}"
                    Toast.makeText(this, "Logged in!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Login failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }

        pairBtn.setOnClickListener {
            val user = auth.currentUser
            val code = codeBox.text.toString().trim()
            if (user == null) {
                Toast.makeText(this, "Sign Up or Login first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (code.length != 6) {
                Toast.makeText(this, "Enter 6-digit pairing code", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val reqId = "REQ-$deviceId"
            val payload = mapOf(
                "requestId" to reqId,
                "deviceId" to deviceId,
                "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "ownerEmail" to (user.email ?: ""),
                "ownerUid" to user.uid,
                "pairingCode" to code,
                "model" to Build.MODEL,
                "androidVersion" to "Android ${Build.VERSION.RELEASE}",
                "requestedAt" to System.currentTimeMillis()
            )
            FirebaseDatabase.getInstance().getReference("pairingRequests").child(reqId)
                .setValue(payload)
                .addOnSuccessListener {
                    Toast.makeText(this, "Pairing request sent!", Toast.LENGTH_LONG).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Request failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
        }

        adminBtn.setOnClickListener {
            val comp = ComponentName(this, UrbanDeviceAdminReceiver::class.java)
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, comp)
                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Allows Admin Studio to lock this device")
            }
            startActivity(intent)
        }

        serviceBtn.setOnClickListener {
            val intent = Intent(this, CompanionSyncService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            Toast.makeText(this, "Background sync started", Toast.LENGTH_SHORT).show()
        }

        listOf(
            header, info, emailBox, passBox,
            signUpBtn, loginBtn, codeBox, pairBtn,
            adminBtn, serviceBtn
        ).forEach { root.addView(it) }

        setContentView(root)
    }
}
