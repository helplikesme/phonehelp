package com.vivek.phonehelper.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Local-only preferences for 1-click Notification Shield, VIP apps, and spam counters.
 */
class ShieldPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isShieldEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHIELD_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SHIELD_ENABLED, value).apply()

    fun getVipPackages(): Set<String> {
        val stored = prefs.getStringSet(KEY_VIP_PACKAGES, null)
        return stored ?: DEFAULT_VIP_PACKAGES
    }

    fun isVip(packageName: String): Boolean = getVipPackages().contains(packageName)

    fun setVip(packageName: String, vip: Boolean) {
        val updated = getVipPackages().toMutableSet()
        if (vip) updated.add(packageName) else updated.remove(packageName)
        prefs.edit().putStringSet(KEY_VIP_PACKAGES, updated).apply()
    }

    fun recordNotification(packageName: String, wasBlocked: Boolean) {
        val editor = prefs.edit()
        val current = prefs.getInt(KEY_COUNT_PREFIX + packageName, 0)
        editor.putInt(KEY_COUNT_PREFIX + packageName, current + 1)
        if (wasBlocked) {
            editor.putInt(KEY_BLOCKED_TOTAL, getBlockedTotal() + 1)
        }
        editor.apply()
    }

    fun getBlockedTotal(): Int = prefs.getInt(KEY_BLOCKED_TOTAL, 0)

    fun getTopNotificationCounts(): Map<String, Int> {
        return prefs.all.entries
            .filter { it.key.startsWith(KEY_COUNT_PREFIX) && it.value is Int }
            .associate { it.key.removePrefix(KEY_COUNT_PREFIX) to (it.value as Int) }
            .toList()
            .sortedByDescending { it.second }
            .take(15)
            .toMap()
    }

    fun resetNotificationCounts() {
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(KEY_COUNT_PREFIX) || it == KEY_BLOCKED_TOTAL }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "phone_helper_shield_prefs"
        private const val KEY_SHIELD_ENABLED = "shield_enabled"
        private const val KEY_VIP_PACKAGES = "vip_packages"
        private const val KEY_BLOCKED_TOTAL = "blocked_total"
        private const val KEY_COUNT_PREFIX = "notif_count_"

        val DEFAULT_VIP_PACKAGES = setOf(
            // Phone & Calls
            "com.android.dialer",
            "com.google.android.dialer",
            "com.sh.smart.caller",
            "com.android.incallui",
            "com.android.phone",
            // SMS & Messaging
            "com.google.android.apps.messaging",
            "com.android.mms",
            // WhatsApp & Messenger
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.facebook.orca",
            "com.facebook.mlite",
            // Clock / Alarms / System
            "com.android.deskclock",
            "com.google.android.deskclock",
            "android",
            "com.android.systemui"
        )
    }
}
