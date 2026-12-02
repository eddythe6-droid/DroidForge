package ru.droidforge.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build

data class InstalledApp(
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val targetSdk: Int,
    val requestedPermissionCount: Int,
    val lastUpdateTime: Long,
    val isSystem: Boolean,
    val enabled: Boolean,
    val hasLaunchIntent: Boolean,
    val firstInstallTime: Long = 0L,
    val minSdk: Int = 0,
    val installerPackage: String? = null,
    val requestedPermissions: List<String> = emptyList(),
    val sourceDir: String? = null,
    val dataDir: String? = null,
    val nativeLibraryDir: String? = null,
    val isUpdatedSystemApp: Boolean = false
)

class InstalledAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun load(includeSystem: Boolean = true): List<InstalledApp> {
        val applications = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(0)
        }

        return applications.asSequence()
            .filter { includeSystem || (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .mapNotNull(::toInstalledApp)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            .toList()
    }

    fun find(packageName: String): InstalledApp? = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
        toInstalledApp(info)
    }.getOrNull()

    private fun toInstalledApp(info: ApplicationInfo): InstalledApp? = runCatching {
        val packageInfo = getPackageInfo(info.packageName)
        val label = packageManager.getApplicationLabel(info).toString().ifBlank { info.packageName }
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= 30) packageManager.getInstallSourceInfo(info.packageName).installingPackageName
            else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(info.packageName)
            }
        }.getOrNull()
        InstalledApp(
            label = label,
            packageName = info.packageName,
            versionName = packageInfo.versionName,
            versionCode = packageInfo.longVersionCode,
            targetSdk = info.targetSdkVersion,
            requestedPermissionCount = packageInfo.requestedPermissions?.size ?: 0,
            lastUpdateTime = packageInfo.lastUpdateTime,
            isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            enabled = info.enabled,
            hasLaunchIntent = packageManager.getLaunchIntentForPackage(info.packageName) != null,
            firstInstallTime = packageInfo.firstInstallTime,
            minSdk = if (Build.VERSION.SDK_INT >= 24) info.minSdkVersion else 0,
            installerPackage = installer,
            requestedPermissions = packageInfo.requestedPermissions?.toList().orEmpty(),
            sourceDir = info.sourceDir,
            dataDir = info.dataDir,
            nativeLibraryDir = info.nativeLibraryDir,
            isUpdatedSystemApp = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        )
    }.getOrNull()

    private fun getPackageInfo(packageName: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        }

    fun launch(packageName: String): Boolean = runCatching {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openSystemDetails(packageName: String) {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
    }

    fun openAppStore(packageName: String): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)
}
