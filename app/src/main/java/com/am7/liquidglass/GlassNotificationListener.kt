package com.am7.liquidglass

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

class GlassNotificationListener : NotificationListenerService() {
    companion object {
        val items = CopyOnWriteArrayList<Pair<String,String>>()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val n=sbn.notification
        val title=n.extras.getCharSequence("android.title")?.toString()?.take(100) ?: sbn.packageName
        val body=n.extras.getCharSequence("android.text")?.toString()?.take(240) ?: ""
        items.removeAll { it.first==title && it.second==body }
        items.add(0, title to body)
        while(items.size>30) items.removeAt(items.lastIndex)
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { }
    override fun onListenerConnected() {
        activeNotifications?.take(30)?.forEach { onNotificationPosted(it) }
    }
}