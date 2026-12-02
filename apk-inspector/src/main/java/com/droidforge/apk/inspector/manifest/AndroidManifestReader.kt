package com.droidforge.apk.inspector.manifest

import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.droidforge.apk.inspector.ApkInspectionError
import com.droidforge.apk.inspector.ApkInspectionException
import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ComponentType

/**
 * Parses the compiled binary AndroidManifest by asking Android's own package parser.
 * This intentionally does not try to read binary XML as ordinary text XML.
 */
class AndroidManifestReader(
    private val packageManager: PackageManager
) {
    fun read(apkPath: String): ManifestMetadata {
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or
            PackageManager.GET_META_DATA

        val packageInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(apkPath, flags)
            }
        } catch (e: Exception) {
            throw ApkInspectionException(
                ApkInspectionError.MANIFEST_PARSE_FAILED,
                "Android не смог разобрать AndroidManifest.xml",
                e
            )
        } ?: throw ApkInspectionException(
            ApkInspectionError.MANIFEST_PARSE_FAILED,
            "Android не смог разобрать AndroidManifest.xml"
        )

        return ManifestMetadataMapper.from(packageInfo)
    }
}

internal object ManifestMetadataMapper {
    fun from(packageInfo: PackageInfo): ManifestMetadata {
        val appInfo = packageInfo.applicationInfo
            ?: throw ApkInspectionException(
                ApkInspectionError.MANIFEST_PARSE_FAILED,
                "В Manifest отсутствует application metadata"
            )
        val packageName = packageInfo.packageName?.takeIf { it.isNotBlank() }
            ?: throw ApkInspectionException(
                ApkInspectionError.MANIFEST_PARSE_FAILED,
                "Не удалось определить package name"
            )

        val minSdk = appInfo.minSdkVersion.coerceAtLeast(1)
        val targetSdk = appInfo.targetSdkVersion.takeIf { it > 0 } ?: minSdk

        return ManifestMetadata(
            packageName = packageName,
            versionName = packageInfo.versionName,
            versionCode = packageInfo.longVersionCode,
            minSdkVersion = minSdk,
            targetSdkVersion = targetSdk,
            compileSdkVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appInfo.compileSdkVersion.takeIf { it > 0 }
            } else null,
            requestedPermissions = packageInfo.requestedPermissions
                ?.asSequence()
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.sorted()
                ?.toList()
                .orEmpty(),
            components = buildList {
                packageInfo.activities.orEmpty().forEach {
                    add(it.toApkComponent(ComponentType.ACTIVITY, it.permission))
                }
                packageInfo.services.orEmpty().forEach {
                    add(it.toApkComponent(ComponentType.SERVICE, it.permission))
                }
                packageInfo.receivers.orEmpty().forEach {
                    add(it.toApkComponent(ComponentType.RECEIVER, it.permission))
                }
                packageInfo.providers.orEmpty().forEach {
                    add(it.toApkComponent(
                        ComponentType.PROVIDER,
                        it.readPermission ?: it.writePermission,
                        it.readPermission,
                        it.writePermission
                    ))
                }
            }.sortedWith(compareBy({ it.type.ordinal }, { it.name }))
        )
    }

    private fun ComponentInfo.toApkComponent(
        type: ComponentType,
        permissionValue: String?,
        readPermissionValue: String? = null,
        writePermissionValue: String? = null
    ) = ApkComponent(
        name = name,
        type = type,
        exported = exported,
        enabled = enabled,
        permission = permissionValue,
        processName = processName,
        readPermission = readPermissionValue,
        writePermission = writePermissionValue
    )
}

data class ManifestMetadata(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val minSdkVersion: Int,
    val targetSdkVersion: Int,
    val compileSdkVersion: Int?,
    val requestedPermissions: List<String>,
    val components: List<ApkComponent>
)
