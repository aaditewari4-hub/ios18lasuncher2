package com.aadi.ios18launcher

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString()?.trim().orEmpty()

        if (title.isEmpty() && text.isEmpty()) return

        val intent = Intent(DynamicIslandService.ACTION_SHOW_EVENT).apply {
            setPackage(packageName)
            putExtra(DynamicIslandService.EXTRA_TITLE, title.ifEmpty { "Notification" })
            putExtra(DynamicIslandService.EXTRA_SUBTITLE, text)
            putExtra(DynamicIslandService.EXTRA_PACKAGE, sbn.packageName)
            putExtra(DynamicIslandService.EXTRA_BADGE, "NOW")
        }
        sendBroadcast(intent)
    }
}
