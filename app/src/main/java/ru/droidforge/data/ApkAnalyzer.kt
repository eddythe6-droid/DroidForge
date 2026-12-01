package ru.droidforge.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class ApkAnalyzer(private val context: Context) {
    suspend fun analyze(uri: Uri): ApkReport = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryName(uri) ?: "application.apk"
        val temp = File.createTempFile("droidforge-", ".apk", context.cacheDir)
        try {
            resolver.openInputStream(uri)?.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
                ?: error("Не удалось открыть выбранный APK")
            require(temp.length() > 0) { "Выбранный файл пуст" }
            require(temp.length() <= 1024L * 1024L * 1024L) { "Размер APK превышает 1 ГБ" }
            val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
            @Suppress("DEPRECATION")
            val info = context.packageManager.getPackageArchiveInfo(temp.absolutePath, flags)
                ?: error("Файл не распознан как корректный APK")
            info.applicationInfo?.let {
                it.sourceDir = temp.absolutePath
                it.publicSourceDir = temp.absolutePath
            }
            val appName = info.applicationInfo?.let { context.packageManager.getApplicationLabel(it).toString() }
                ?.takeIf { it.isNotBlank() } ?: displayName
            val permissions = info.requestedPermissions?.toList().orEmpty().sorted()
            val components = buildList {
                info.activities?.forEach { add(ApkComponent("Активность", it.name, it.exported)) }
                info.services?.forEach { add(ApkComponent("Сервис", it.name, it.exported)) }
                info.receivers?.forEach { add(ApkComponent("Приёмник", it.name, it.exported)) }
                info.providers?.forEach { add(ApkComponent("Провайдер", it.name, it.exported)) }
            }.sortedWith(compareBy<ApkComponent> { it.type }.thenBy { it.name })
            val dex = mutableListOf<String>()
            val libs = mutableListOf<String>()
            var entries = 0
            ZipFile(temp).use { zip ->
                val enumeration = zip.entries()
                while (enumeration.hasMoreElements()) {
                    val name = enumeration.nextElement().name
                    entries++
                    if (name.matches(Regex("classes(\\d*)\\.dex"))) dex += name
                    if (name.startsWith("lib/") && name.endsWith(".so")) libs += name
                }
            }
            val minSdk = if (Build.VERSION.SDK_INT >= 24) info.applicationInfo?.minSdkVersion else null
            val targetSdk = info.applicationInfo?.targetSdkVersion
            val versionCode = readVersionCode(info)
            ApkReport(
                uri.toString(), displayName, temp.length(), info.packageName, appName,
                info.versionName ?: "не указана", versionCode, minSdk, targetSdk,
                permissions, components, dex.sorted(), libs.sorted(), entries, sha256(temp)
            )
        } finally { temp.delete() }
    }

    @Suppress("DEPRECATION")
    private fun readVersionCode(info: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    private fun queryName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) { val read = input.read(buffer); if (read < 0) break; digest.update(buffer, 0, read) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
