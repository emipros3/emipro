package lk.s3.emipro

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class LockActivity : AppCompatActivity() {

    private lateinit var tvLockMessage: TextView
    private lateinit var tvDeviceCode: TextView
    private var btnHotline1: Button? = null
    private var btnHotline2: Button? = null

    private var hotline1Number: String = "077 889 9000"
    private var hotline2Number: String = "071 552 4000"

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val isLocked = intent?.getBooleanExtra("locked", true) ?: true
            val message = intent?.getStringExtra("message")
            val c1 = intent?.getStringExtra("contact1")
            val c2 = intent?.getStringExtra("contact2")

            if (!message.isNullOrBlank()) {
                tvLockMessage.text = message
            }
            if (!c1.isNullOrBlank()) {
                hotline1Number = c1
            }
            if (c2 != null) {
                hotline2Number = c2
            }
            bindHotlineButtons()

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

        // Optional buttons in res/layout/activity_lock.xml (safe if IDs are not added yet)
        val resId1 = resources.getIdentifier("btnHotline1", "id", packageName)
        val resId2 = resources.getIdentifier("btnHotline2", "id", packageName)
        if (resId1 != 0) btnHotline1 = findViewById(resId1)
        if (resId2 != 0) btnHotline2 = findViewById(resId2)

        val prefs = getSharedPreferences("emi_pro_prefs", Context.MODE_PRIVATE)
        val deviceId = RemoteSyncManager.getDeviceId(this)
        tvDeviceCode.text = "Device ID: $deviceId"

        val message = intent?.getStringExtra("message")
            ?: prefs.getString("lock_message", null)
        if (!message.isNullOrBlank()) {
            tvLockMessage.text = message
        }

        hotline1Number = intent?.getStringExtra("contact1")
            ?: prefs.getString("lock_contact_1", "077 889 9000")
            ?: "077 889 9000"

        hotline2Number = intent?.getStringExtra("contact2")
            ?: prefs.getString("lock_contact_2", "071 552 4000")
            ?: "071 552 4000"

        bindHotlineButtons()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Block back navigation while locked
            }
        })

        startLockTaskSafely()
        RemoteSyncManager.startListening(this)
    }

    private fun bindHotlineButtons() {
        btnHotline1?.apply {
            visibility = if (hotline1Number.isNotBlank()) View.VISIBLE else View.GONE
            text = "Call Hotline 1: $hotline1Number"
            setOnClickListener { dialNumber(hotline1Number) }
        }

        btnHotline2?.apply {
            if (hotline2Number.isNotBlank()) {
                visibility = View.VISIBLE
                text = "Call Hotline 2: $hotline2Number"
                setOnClickListener { dialNumber(hotline2Number) }
            } else {
                visibility = View.GONE
            }
        }
    }

    private fun dialNumber(phone: String) {
        val clean = phone.replace("[^+0-9]".toRegex(), "")
        if (clean.isNotEmpty()) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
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
