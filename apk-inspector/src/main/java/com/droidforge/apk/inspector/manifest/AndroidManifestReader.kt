package com.droidforge.apk.inspector.manifest

import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.droidforge.apk.inspector.ApkInspectionError
import com.droidforge.apk.inspector.ApkInspectionException
import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkSigningInfo
import com.droidforge.apk.inspector.model.ComponentType
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Parses the compiled binary AndroidManifest by asking Android's own package parser.
 * This intentionally does not try to read binary XML as ordinary text XML.
 */
class AndroidManifestReader(private val packageManager: PackageManager) {
    fun read(apkPath: String): ManifestMetadata {
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or
            PackageManager.GET_META_DATA or PackageManager.GET_SIGNING_CERTIFICATES

        val packageInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(apkPath, flags)
            }
        } catch (e: Exception) {
            throw ApkInspectionException(ApkInspectionError.MANIFEST_PARSE_FAILED, "Android не смог разобрать AndroidManifest.xml", e)
        } ?: throw ApkInspectionException(ApkInspectionError.MANIFEST_PARSE_FAILED, "Android не смог разобрать AndroidManifest.xml")

        val appInfo = packageInfo.applicationInfo ?: throw ApkInspectionException(
            ApkInspectionError.MANIFEST_PARSE_FAILED, "В Manifest отсутствует application metadata"
        )
        appInfo.sourceDir = apkPath
        appInfo.publicSourceDir = apkPath
        val label = runCatching { packageManager.getApplicationLabel(appInfo).toString() }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: packageInfo.packageName.orEmpty()

        val signing = packageInfo.signingInfo?.let { info ->
            val signatures = info.apkContentsSigners.orEmpty()
            val certificate = signatures.firstOrNull()?.toByteArray()?.let { bytes ->
                runCatching {
                    CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as X509Certificate
                }.getOrNull()
            }
            ApkSigningInfo(
                signerCount = signatures.size,
                multipleSigners = info.hasMultipleSigners(),
                certificateSubject = certificate?.subjectX500Principal?.name,
                certificateIssuer = certificate?.issuerX500Principal?.name,
                certificateSerialNumber = certificate?.serialNumber?.toString(16),
                certificateSha256 = certificate?.encoded?.let { encoded ->
                    MessageDigest.getInstance("SHA-256").digest(encoded)
                        .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
                },
                certificateNotBefore = certificate?.notBefore?.toInstant()?.toString(),
                certificateNotAfter = certificate?.notAfter?.toInstant()?.toString()
            )
        }
        return ManifestMetadataMapper.from(
            packageInfo.toParsedManifest(label), signing,
            (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP) != 0 else null,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC) != 0 else null
        )
    }
}

private fun PackageInfo.toParsedManifest(applicationLabel: String): ParsedManifestMetadata {
    val appInfo = applicationInfo ?: throw ApkInspectionException(
        ApkInspectionError.MANIFEST_PARSE_FAILED, "В Manifest отсутствует application metadata"
    )
    val parsedComponents = buildList {
        activities.orEmpty().forEach { add(it.toParsedComponent(ComponentType.ACTIVITY, it.permission)) }
        services.orEmpty().forEach { add(it.toParsedComponent(ComponentType.SERVICE, it.permission)) }
        receivers.orEmpty().forEach { add(it.toParsedComponent(ComponentType.RECEIVER, it.permission)) }
        providers.orEmpty().forEach {
            add(it.toParsedComponent(ComponentType.PROVIDER, it.readPermission ?: it.writePermission, it.readPermission, it.writePermission))
        }
    }
    return ParsedManifestMetadata(
        packageName = packageName,
        applicationLabel = applicationLabel,
        versionName = versionName,
        versionCode = longVersionCode,
        minSdkVersion = appInfo.minSdkVersion,
        targetSdkVersion = appInfo.targetSdkVersion,
        compileSdkVersion = compileSdkVersionForRuntime(
            Build.VERSION.SDK_INT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) appInfo.compileSdkVersion else 0
        ),
        requestedPermissions = requestedPermissions?.toList().orEmpty(),
        components = parsedComponents
    )
}

private fun ComponentInfo.toParsedComponent(
    type: ComponentType,
    permissionValue: String?,
    readPermissionValue: String? = null,
    writePermissionValue: String? = null
) = ParsedComponentMetadata(
    name = name, type = type, exported = exported, enabled = enabled,
    permission = permissionValue, processName = processName,
    readPermission = readPermissionValue, writePermission = writePermissionValue
)

internal fun compileSdkVersionForRuntime(runtimeApi: Int, compileSdkVersion: Int): Int? =
    if (runtimeApi >= Build.VERSION_CODES.S) compileSdkVersion.takeIf { it > 0 } else null

internal data class ParsedManifestMetadata(
    val packageName: String?,
    val applicationLabel: String? = null,
    val versionName: String?,
    val versionCode: Long,
    val minSdkVersion: Int,
    val targetSdkVersion: Int,
    val compileSdkVersion: Int?,
    val requestedPermissions: List<String?>,
    val components: List<ParsedComponentMetadata>
)

internal data class ParsedComponentMetadata(
    val name: String?,
    val type: ComponentType,
    val exported: Boolean,
    val enabled: Boolean,
    val permission: String?,
    val processName: String?,
    val readPermission: String? = null,
    val writePermission: String? = null
)

internal object ManifestMetadataMapper {
    fun from(
        parsed: ParsedManifestMetadata,
        signing: ApkSigningInfo? = null,
        debuggable: Boolean = false,
        allowBackup: Boolean? = null,
        usesCleartextTraffic: Boolean? = null
    ): ManifestMetadata {
        val packageName = parsed.packageName?.takeIf { it.isNotBlank() }
            ?: throw ApkInspectionException(ApkInspectionError.MANIFEST_PARSE_FAILED, "Не удалось определить package name")
        val minSdk = parsed.minSdkVersion.coerceAtLeast(1)
        val targetSdk = parsed.targetSdkVersion.takeIf { it > 0 } ?: minSdk
        return ManifestMetadata(
            packageName = packageName,
            applicationLabel = parsed.applicationLabel?.takeIf { it.isNotBlank() } ?: packageName,
            versionName = parsed.versionName,
            versionCode = parsed.versionCode,
            minSdkVersion = minSdk,
            targetSdkVersion = targetSdk,
            compileSdkVersion = parsed.compileSdkVersion?.takeIf { it > 0 },
            requestedPermissions = parsed.requestedPermissions.filterNotNull().filter { it.isNotBlank() }.distinct().sorted(),
            components = parsed.components.filter { !it.name.isNullOrBlank() }.map {
                ApkComponent(it.name!!, it.type, it.exported, it.enabled, it.permission, it.processName, it.readPermission, it.writePermission)
            }.sortedWith(compareBy({ it.type.ordinal }, { it.name })),
            signing = signing,
            debuggable = debuggable,
            allowBackup = allowBackup,
            usesCleartextTraffic = usesCleartextTraffic
        )
    }
}

data class ManifestMetadata(
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val minSdkVersion: Int,
    val targetSdkVersion: Int,
    val compileSdkVersion: Int?,
    val requestedPermissions: List<String>,
    val components: List<ApkComponent>,
    val applicationLabel: String = packageName,
    val signing: ApkSigningInfo? = null,
    val debuggable: Boolean = false,
    val allowBackup: Boolean? = null,
    val usesCleartextTraffic: Boolean? = null
)
