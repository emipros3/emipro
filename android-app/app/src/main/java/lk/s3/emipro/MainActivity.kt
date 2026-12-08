package lk.s3.emipro

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tvDeviceId = findViewById<TextView>(R.id.tvDeviceId)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)

        val deviceId = RemoteSyncManager.getDeviceId(this)
        tvDeviceId.text = "Device ID: $deviceId"
        tvStatus.text = "Status: Active & Syncing"

        SyncForegroundService.startService(this)
    }
}
