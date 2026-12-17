package com.fasa.launcher

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Badges {
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
}

/** Optional: counts notifications per package to draw badges. */
class NotifService : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val m = HashMap<String, Int>()
        try {
            activeNotifications?.forEach { n ->
                if (n.isOngoing) return@forEach
                if (n.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@forEach
                m[n.packageName] = (m[n.packageName] ?: 0) + 1
            }
        } catch (_: Exception) { }
        Badges.counts = m
    }
}

/** Optional: only used to lock the screen (and as a reliable way to open the notification shade). */
class GestureService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    companion object { var instance: GestureService? = null }
}

object Actions {
    fun expandNotifications(ctx: Context) {
        val svc = GestureService.instance
        if (svc != null) { svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS); return }
        try {
            val sb = ctx.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
        } catch (_: Throwable) { }
    }

    fun lock(): Boolean = GestureService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true
}

object WidgetHost {
    lateinit var host: AppWidgetHost
    lateinit var mgr: AppWidgetManager
    fun init(ctx: Context) {
        if (::host.isInitialized) return
        host = AppWidgetHost(ctx.applicationContext, 1024)
        mgr = AppWidgetManager.getInstance(ctx.applicationContext)
    }
}
