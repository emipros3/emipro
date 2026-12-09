package lk.s3.emipro

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.database.FirebaseDatabase

class SyncForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "emi_pro_sync_channel"
        private const val NOTIFICATION_ID = 1001
        private const val MONITOR_INTERVAL_MS = 60_000L

        fun startService(context: Context) {
            val intent = Intent(context, SyncForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val handler = Handler(Looper.getMainLooper())

    private val monitorRunnable = object : Runnable {
        override fun run() {
            checkOffline48hAndAutoUnlock()
            syncGpsLocation()
            handler.postDelayed(this, MONITOR_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        RemoteSyncManager.startListening(this)
        handler.post(monitorRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RemoteSyncManager.startListening(this)
        checkOffline48hAndAutoUnlock()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitorRunnable)
        RemoteSyncManager.stopListening(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasInternet(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun checkOffline48hAndAutoUnlock() {
        val prefs = getSharedPreferences("emi_pro_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_released", false)) return

        val now = System.currentTimeMillis()
        val offlineLimitHours = prefs.getInt("offline_hours_limit", 48)
        val thresholdMs = offlineLimitHours * 3600_000L

        if (hasInternet()) {
            val wasOfflineAutoLocked = prefs.getBoolean("auto_locked_offline", false)
            val hasArrears = prefs.getBoolean("has_arrears", false)
            val manualOrOverdueLocked = prefs.getBoolean("manual_or_overdue_locked", false)

            prefs.edit().putLong("last_online_at", now).apply()

            if (wasOfflineAutoLocked && !hasArrears && !manualOrOverdueLocked) {
                prefs.edit()
                    .putBoolean("is_locked", false)
                    .putBoolean("auto_locked_offline", false)
                    .apply()

                val unlockIntent = Intent("lk.s3.emipro.ACTION_LOCK_STATE_CHANGED").apply {
                    setPackage(packageName)
                    putExtra("locked", false)
                }
                sendBroadcast(unlockIntent)
            }
            return
        }

        val lastOnlineAt = prefs.getLong("last_online_at", now)
        if ((now - lastOnlineAt) >= thresholdMs) {
            val msg = "දුරකථනය පැය $offlineLimitHours ක් Data/Internet නොමැතිව පැවති බැවින් ස්වයංක්‍රීයව අගුළු දමා ඇත. Data සම්බන්ධ කරන්න.\n\nAuto-locked after ${offlineLimitHours}h offline."
            prefs.edit()
                .putBoolean("is_locked", true)
                .putBoolean("auto_locked_offline", true)
                .putString("lock_message", msg)
                .apply()

            val lockIntent = Intent(this, LockActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("message", msg)
            }
            startActivity(lockIntent)
        }
    }

    private fun syncGpsLocation() {
        if (!hasInternet()) return
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: return

        val deviceId = RemoteSyncManager.getDeviceId(this)
        val gpsData = mapOf(
            "lat" to loc.latitude.toString(),
            "lng" to loc.longitude.toString(),
            "accuracy" to loc.accuracy,
            "updatedAt" to System.currentTimeMillis()
        )

        try {
            FirebaseDatabase.getInstance().reference
                .child("emi_pro_devices")
                .child(deviceId)
                .child("gps")
                .setValue(gpsData)
        } catch (_: Exception) {
            // Ignore if Firebase isn't initialized yet
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "EMI PRO Sync Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("EMI PRO")
            .setContentText("Device protection sync active")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }
}
