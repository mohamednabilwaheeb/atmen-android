package com.atmen.app

import android.content.Intent
import android.provider.Settings
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** بتستقبل الإشارة الصامتة وتفتح شاشة جهاز البيت */
class WakeService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["action"] != "wake") return
        if (Prefs.role(this) != "home" || !Settings.canDrawOverlays(this)) return
        startActivity(
            Intent(this, StreamActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("role", "home")
                .putExtra("wake", true)
        )
    }
}
