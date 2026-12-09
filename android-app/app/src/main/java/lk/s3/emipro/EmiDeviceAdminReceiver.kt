package lk.s3.emipro

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.app.admin.FactoryResetProtectionPolicy
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserManager

class EmiDeviceAdminReceiver : DeviceAdminReceiver() {

    companion object {
        private const val SHOP_FRP_ACCOUNT_ID = "103985951419738125743"

        fun applySecurityRestrictions(context: Context) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = ComponentName(context, EmiDeviceAdminReceiver::class.java)

            if (!dpm.isDeviceOwnerApp(context.packageName)) return

            // 1. Factory Reset, USB Debugging & Safe Boot සම්පූර්ණයෙන්ම Block කිරීම
            dpm.addUserRestriction(admin, UserManager.DISALLOW_FACTORY_RESET)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)

            // 2. EMI PRO App එක Uninstall කිරීම Block කිරීම
            dpm.setUninstallBlocked(admin, context.packageName, true)

            // 3. Hidden Gmail එක සමඟ FRP (Factory Reset Protection) සක්‍රීය කිරීම (Android 11+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val frpPolicy = FactoryResetProtectionPolicy.Builder()
                    .setFactoryResetProtectionAccounts(listOf(SHOP_FRP_ACCOUNT_ID))
                    .setFactoryResetProtectionEnabled(true)
                    .build()
                dpm.setFactoryResetProtectionPolicy(admin, frpPolicy)
            }
        }

        fun releaseDeviceRestrictions(context: Context) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = ComponentName(context, EmiDeviceAdminReceiver::class.java)

            if (!dpm.isDeviceOwnerApp(context.packageName)) return

            dpm.clearUserRestriction(admin, UserManager.DISALLOW_FACTORY_RESET)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.setUninstallBlocked(admin, context.packageName, false)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                dpm.setFactoryResetProtectionPolicy(admin, null)
            }
        }
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        applySecurityRestrictions(context)
        SyncForegroundService.startService(context)
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        applySecurityRestrictions(context)
        SyncForegroundService.startService(context)
    }
}
