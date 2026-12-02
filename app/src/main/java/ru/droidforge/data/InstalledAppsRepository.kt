package ru.droidforge.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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
    val hasLaunchIntent: Boolean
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
            .mapNotNull { info -> toInstalledApp(info) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            .toList()
    }

    private fun toInstalledApp(info: ApplicationInfo): InstalledApp? = runCatching {
        val packageInfo = getPackageInfo(info.packageName)
        val label = packageManager.getApplicationLabel(info).toString()
            .ifBlank { info.packageName }
        val launchable = packageManager.getLaunchIntentForPackage(info.packageName) != null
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
            hasLaunchIntent = launchable
        )
    }.getOrNull()

    private fun getPackageInfo(packageName: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        }

    fun exportBaseApk(packageName: String, destination: Uri): Long {
        val app = getApplicationInfo(packageName)
        val source = java.io.File(app.sourceDir)
        require(source.isFile && source.canRead()) { "Основной APK недоступен для чтения" }
        val output = requireNotNull(appContext.contentResolver.openOutputStream(destination, "w")) { "Не удалось открыть файл назначения" }
        output.use { sink -> source.inputStream().buffered().use { input -> input.copyTo(sink) } }
        return source.length()
    }

    fun exportApkBundle(packageName: String, destination: Uri): Int {
        val app = getApplicationInfo(packageName)
        val sources = (listOf(app.sourceDir) + (app.splitSourceDirs?.toList() ?: emptyList()))
            .map { java.io.File(it) }.filter { it.isFile && it.canRead() }
        require(sources.isNotEmpty()) { "Не найдены доступные APK-файлы приложения" }
        val output = requireNotNull(appContext.contentResolver.openOutputStream(destination, "w")) { "Не удалось открыть файл назначения" }
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            sources.forEachIndexed { index, file ->
                zip.putNextEntry(ZipEntry(if (index == 0) "base.apk" else "splits/${file.name}"))
                BufferedInputStream(file.inputStream()).use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return sources.size
    }

    private fun getApplicationInfo(packageName: String): ApplicationInfo = if (Build.VERSION.SDK_INT >= 33) {
        packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getApplicationInfo(packageName, 0)
    }

    fun launch(packageName: String): Boolean = runCatching {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openSystemDetails(packageName: String) {
        val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:$packageName")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
    }
}
