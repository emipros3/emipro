package lk.s3.emipro

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class EmiDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        SyncForegroundService.startService(context)
    }
}
