package com.celllock.app.enforcement

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.celllock.app.domain.model.InstalledAppInfo

data class PermissionStatus(
    val isAccessibilityEnabled: Boolean,
    val hasUsageStatsPermission: Boolean,
    val hasOverlayPermission: Boolean,
    val hasNotificationPermission: Boolean
) {
    val allCorePermissionsGranted: Boolean
        get() = isAccessibilityEnabled && hasOverlayPermission
}

object PermissionHelper {

    fun getPermissionStatus(context: Context): PermissionStatus {
        return PermissionStatus(
            isAccessibilityEnabled = isAccessibilityServiceEnabled(context),
            hasUsageStatsPermission = hasUsageStatsPermission(context),
            hasOverlayPermission = Settings.canDrawOverlays(context),
            hasNotificationPermission = hasNotificationPermission(context)
        )
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(
            context,
            AppInterceptorAccessibilityService::class.java
        )
        val expectedFull = expectedComponent.flattenToString()
        val expectedShort = expectedComponent.flattenToShortString()

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        if (!enabledServices.isNullOrBlank()) {
            val matchesSetting = enabledServices
                .split(':')
                .any { entry ->
                    entry.equals(expectedFull, ignoreCase = true) ||
                        entry.equals(expectedShort, ignoreCase = true)
                }
            if (matchesSetting) return true
        }

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { serviceInfo ->
                val info = serviceInfo.resolveInfo?.serviceInfo ?: return@any false
                info.packageName == context.packageName &&
                    info.name == AppInterceptorAccessibilityService::class.java.name
            }
    }

    @Suppress("DEPRECATION")
    private fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openAccessibilitySettings(context: Context) {
        launchSettingsSafely(
            context = context,
            primary = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openUsageAccessSettings(context: Context) {
        launchSettingsSafely(
            context = context,
            primary = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            },
            fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        )
    }

    fun openOverlaySettings(context: Context) {
        launchSettingsSafely(
            context = context,
            primary = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ),
            fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        )
    }

    fun openNotificationSettings(context: Context) {
        launchSettingsSafely(
            context = context,
            primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            },
            fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )
    }

    private fun launchSettingsSafely(
        context: Context,
        primary: Intent,
        fallback: Intent
    ) {
        if (context !is Activity) {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(primary)
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(fallback) }
        }
    }

    @Suppress("DEPRECATION")
    fun getLaunchableInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            pm.queryIntentActivities(intent, 0)
        }

        val ownPackage = context.packageName
        return resolveInfos
            .asSequence()
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                if (pkg == ownPackage) return@mapNotNull null
                val label = runCatching { resolveInfo.loadLabel(pm).toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: pkg
                InstalledAppInfo(packageName = pkg, appName = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }
}
