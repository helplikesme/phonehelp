package com.vivek.phonehelper.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.vivek.phonehelper.data.ShieldPreferences

/**
 * Filters non-VIP notifications in real time when Quiet Shield is enabled,
 * while always preserving calls, alarms, ongoing tasks, and user-chosen VIP apps.
 */
class NotificationShieldService : NotificationListenerService() {

    private lateinit var prefs: ShieldPreferences

    override fun onCreate() {
        super.onCreate()
        prefs = ShieldPreferences(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val pkg = notification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val shieldOn = prefs.isShieldEnabled
        val isEssential = isAlwaysAllowed(notification, pkg)

        if (shieldOn && !isEssential) {
            cancelNotification(notification.key)
            prefs.recordNotification(pkg, wasBlocked = true)
        } else {
            prefs.recordNotification(pkg, wasBlocked = false)
        }
    }

    private fun isAlwaysAllowed(sbn: StatusBarNotification, pkg: String): Boolean {
        if (prefs.isVip(pkg)) return true
        if (sbn.isOngoing) return true
        val category = sbn.notification.category
        return category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM
    }
}
