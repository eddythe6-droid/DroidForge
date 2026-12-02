package com.droidforge.apk.inspector.model

data class ApkInspectionReport(
    val sourceName: String,
    val fileSizeBytes: Long,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val minSdkVersion: Int,
    val targetSdkVersion: Int,
    val compileSdkVersion: Int?,
    val requestedPermissions: List<String>,
    val components: List<ApkComponent>,
    val dexFiles: List<DexFileInfo>,
    val archiveEntryCount: Int,
    val applicationLabel: String = packageName,
    val nativeLibraries: List<String> = emptyList(),
    val sha256: String = "",
    val signing: ApkSigningInfo? = null,
    val debuggable: Boolean = false,
    val allowBackup: Boolean? = null,
    val usesCleartextTraffic: Boolean? = null
)

data class ApkSigningInfo(
    val signerCount: Int,
    val multipleSigners: Boolean,
    val certificateSubject: String?,
    val certificateIssuer: String?,
    val certificateSerialNumber: String?,
    val certificateSha256: String?,
    val certificateNotBefore: String?,
    val certificateNotAfter: String?
)

data class ApkComponent(
    val name: String,
    val type: ComponentType,
    val exported: Boolean,
    val enabled: Boolean,
    val permission: String?,
    val processName: String?,
    val readPermission: String? = null,
    val writePermission: String? = null
)

enum class ComponentType { ACTIVITY, SERVICE, RECEIVER, PROVIDER }

data class DexFileInfo(
    val entryName: String,
    val uncompressedSizeBytes: Long,
    val compressedSizeBytes: Long
)
