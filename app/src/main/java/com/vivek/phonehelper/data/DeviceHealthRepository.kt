package com.vivek.phonehelper.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.RecoverableSecurityException
import android.app.usage.UsageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.TimeUnit

data class DeviceHealthInfo(
    val uptimeDays: Long,
    val uptimeHours: Long,
    val needsReboot: Boolean,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val ramUsedPercent: Int,
    val totalStorageGb: Float,
    val freeStorageGb: Float,
    val storageUsedPercent: Int,
    val batteryLevel: Int,
    val batteryTempC: Float,
    val isCharging: Boolean,
    val hasNotificationAccess: Boolean,
    val hasUsageAccess: Boolean
)

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Long,
    val isVip: Boolean
)

data class InstalledAppEntry(
    val packageName: String,
    val appName: String,
    val isVip: Boolean
)

data class OldStorageFile(
    val id: Long,
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val ageDays: Long,
    val relativePath: String
)

sealed class DeleteFileResult {
    data object Deleted : DeleteFileResult()
    data class NeedsUserConfirmation(val intentSender: IntentSender) : DeleteFileResult()
    data class Failed(val reason: String) : DeleteFileResult()
}

class DeviceHealthRepository(private val context: Context) {

    fun getDeviceHealth(): DeviceHealthInfo {
        val uptimeMs = SystemClock.elapsedRealtime()
        val uptimeDays = TimeUnit.MILLISECONDS.toDays(uptimeMs)
        val uptimeHours = TimeUnit.MILLISECONDS.toHours(uptimeMs) % 24

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024 * 1024)
        val availableRamMb = memInfo.availMem / (1024 * 1024)
        val ramUsedPercent = if (totalRamMb > 0) {
            (((totalRamMb - availableRamMb) * 100) / totalRamMb).toInt().coerceIn(0, 100)
        } else 0

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalBytes = statFs.totalBytes
        val freeBytes = statFs.availableBytes
        val totalStorageGb = totalBytes / (1024f * 1024f * 1024f)
        val freeStorageGb = freeBytes / (1024f * 1024f * 1024f)
        val storageUsedPercent = if (totalBytes > 0) {
            (((totalBytes - freeBytes) * 100) / totalBytes).toInt().coerceIn(0, 100)
        } else 0

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryLevel = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        return DeviceHealthInfo(
            uptimeDays = uptimeDays,
            uptimeHours = uptimeHours,
            needsReboot = uptimeDays >= 5,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            ramUsedPercent = ramUsedPercent,
            totalStorageGb = totalStorageGb,
            freeStorageGb = freeStorageGb,
            storageUsedPercent = storageUsedPercent,
            batteryLevel = batteryLevel,
            batteryTempC = batteryTempC,
            isCharging = isCharging,
            hasNotificationAccess = hasNotificationAccess(),
            hasUsageAccess = hasUsageAccess()
        )
    }

    fun hasNotificationAccess(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getHeavyAppsLast24Hours(vipPackages: Set<String>): List<AppUsageEntry> {
        if (!hasUsageAccess()) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - TimeUnit.HOURS.toMillis(24)
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
            ?: return emptyList()

        val pm = context.packageManager
        val aggregated = mutableMapOf<String, Long>()
        for (entry in stats) {
            if (entry.totalTimeInForeground <= 0L) continue
            aggregated[entry.packageName] =
                (aggregated[entry.packageName] ?: 0L) + entry.totalTimeInForeground
        }

        return aggregated.entries
            .mapNotNull { (pkg, totalMs) ->
                val minutes = TimeUnit.MILLISECONDS.toMinutes(totalMs)
                if (minutes < 1 || pkg == context.packageName) return@mapNotNull null
                val label = resolveAppName(pm, pkg)
                AppUsageEntry(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = minutes,
                    isVip = vipPackages.contains(pkg)
                )
            }
            .sortedByDescending { it.foregroundMinutes }
            .take(25)
    }

    fun getInstalledApps(vipPackages: Set<String>): List<InstalledAppEntry> {
        val pm = context.packageManager
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        return apps
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
            .map { info ->
                InstalledAppEntry(
                    packageName = info.packageName,
                    appName = pm.getApplicationLabel(info).toString(),
                    isVip = vipPackages.contains(info.packageName)
                )
            }
            .sortedWith(compareByDescending<InstalledAppEntry> { it.isVip }.thenBy { it.appName.lowercase() })
    }

    fun resolveAppName(pm: PackageManager = context.packageManager, packageName: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    /**
     * Finds media/download files older than [minAgeDays] (default 60 days) that take > 1 MB
     * or are APK installers. Read-only scan; never deletes anything automatically.
     */
    fun scanOldFiles(minAgeDays: Long = 60L): List<OldStorageFile> {
        val nowSeconds = System.currentTimeMillis() / 1000L
        val cutoffSeconds = nowSeconds - TimeUnit.DAYS.toSeconds(minAgeDays)
        val minSizeBytes = 1L * 1024L * 1024L // 1 MB

        val results = mutableListOf<OldStorageFile>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
        }

        val selection = "${MediaStore.Files.FileColumns.DATE_MODIFIED} > 0 AND " +
            "${MediaStore.Files.FileColumns.DATE_MODIFIED} < ? AND " +
            "(${MediaStore.Files.FileColumns.SIZE} >= ? OR ${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.apk')"
        val selectionArgs = arrayOf(cutoffSeconds.toString(), minSizeBytes.toString())
        val sortOrder = "${MediaStore.Files.FileColumns.SIZE} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext() && results.size < 100) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    val modSec = cursor.getLong(dateCol)
                    val ageDays = TimeUnit.SECONDS.toDays(nowSeconds - modSec).coerceAtLeast(minAgeDays)
                    val relPath = if (pathCol >= 0) cursor.getString(pathCol) ?: "" else ""
                    val uri = ContentUris.withAppendedId(collection, id)
                    results.add(
                        OldStorageFile(
                            id = id,
                            uri = uri,
                            name = name,
                            sizeBytes = size,
                            ageDays = ageDays,
                            relativePath = relPath
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return results
    }

    fun deleteFileSafely(uri: Uri): DeleteFileResult {
        return try {
            val rows = context.contentResolver.delete(uri, null, null)
            if (rows > 0) DeleteFileResult.Deleted
            else DeleteFileResult.Failed("File could not be deleted or no longer exists.")
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                DeleteFileResult.NeedsUserConfirmation(e.userAction.actionIntent.intentSender)
            } else {
                DeleteFileResult.Failed(e.localizedMessage ?: "Permission required to delete.")
            }
        }
    }

    fun openAppDetailsSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppNotificationSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
