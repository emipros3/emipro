package lk.s3.emipro

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

object RemoteSyncManager {

    private const val DB_URL = "https://emi-pro-c71ea-default-rtdb.asia-southeast1.firebasedatabase.app/"
    private var isListening = false
    private var listener: ValueEventListener? = null

    fun getDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        return if (!androidId.isNullOrBlank()) {
            "DEV_${androidId.uppercase()}"
        } else {
            "DEV_UNKNOWN"
        }
    }

    fun startListening(context: Context) {
        val appContext = context.applicationContext
        val deviceId = getDeviceId(appContext)
        val dbRef = FirebaseDatabase.getInstance(DB_URL)
            .getReference("devices")
            .child(deviceId)

        dbRef.child("lastSeen").setValue(System.currentTimeMillis())

        if (isListening && listener != null) return

        val valueEventListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val isLocked = snapshot.child("locked").getValue(Boolean::class.java) ?: false
                val message = snapshot.child("message").getValue(String::class.java)
                    ?: "Your installment payment is overdue. Please settle your payment to unlock this device."

                appContext.sendBroadcast(
                    Intent("lk.s3.emipro.ACTION_LOCK_STATE_CHANGED").apply {
                        setPackage(appContext.packageName)
                        putExtra("locked", isLocked)
                        putExtra("message", message)
                    }
                )

                if (isLocked) {
                    val lockIntent = Intent(appContext, LockActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                        putExtra("message", message)
                    }
                    appContext.startActivity(lockIntent)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                // Keep service alive and retry on next cycle
            }
        }

        listener = valueEventListener
        dbRef.addValueEventListener(valueEventListener)
        isListening = true
    }

    fun stopListening(context: Context) {
        val appContext = context.applicationContext
        val currentListener = listener ?: return
        val deviceId = getDeviceId(appContext)
        FirebaseDatabase.getInstance(DB_URL)
            .getReference("devices")
            .child(deviceId)
            .removeEventListener(currentListener)
        listener = null
        isListening = false
    }
}
