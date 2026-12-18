package com.am7.liquidglass

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class GlassNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Notification access is opt-in. A future UI can render notification metadata here.
    }
}
