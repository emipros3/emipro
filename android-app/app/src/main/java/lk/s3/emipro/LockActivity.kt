package lk.s3.emipro

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class LockActivity : AppCompatActivity() {

    private lateinit var tvLockMessage: TextView
    private lateinit var tvDeviceCode: TextView

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val isLocked = intent?.getBooleanExtra("locked", true) ?: true
            val message = intent?.getStringExtra("message")
            if (!message.isNullOrBlank()) {
                tvLockMessage.text = message
            }
            if (!isLocked) {
                stopLockTaskSafely()
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock)

        tvLockMessage = findViewById(R.id.tvLockMessage)
        tvDeviceCode = findViewById(R.id.tvDeviceCode)

        val deviceId = RemoteSyncManager.getDeviceId(this)
        tvDeviceCode.text = "Device ID: $deviceId"

        val message = intent?.getStringExtra("message")
        if (!message.isNullOrBlank()) {
            tvLockMessage.text = message
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Block back navigation while locked
            }
        })

        startLockTaskSafely()
        RemoteSyncManager.startListening(this)
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter("lk.s3.emipro.ACTION_LOCK_STATE_CHANGED")
        ContextCompat.registerReceiver(
            this,
            lockStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onPause() {
        unregisterReceiver(lockStateReceiver)
        super.onPause()
    }

    private fun startLockTaskSafely() {
        try {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val adminComponent = ComponentName(this, EmiDeviceAdminReceiver::class.java)
            if (dpm.isDeviceOwnerApp(packageName)) {
                dpm.setLockTaskPackages(adminComponent, arrayOf(packageName))
                startLockTask()
            }
        } catch (_: Exception) {
            // Ignore if lock task is not permitted yet
        }
    }

    private fun stopLockTaskSafely() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                stopLockTask()
            }
        } catch (_: Exception) {
            // Ignore if not in lock task
        }
    }
}
