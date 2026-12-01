package com.droidforge.apk.inspector.model

data class ApkInspectionReport(
    val sourceName: String,
    val applicationLabel: String,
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
    val nativeLibraries: List<String>,
    val archiveEntryCount: Int,
    val sha256: String
)

data class ApkComponent(
    val name: String,
    val type: ComponentType,
    val exported: Boolean,
    val enabled: Boolean,
    val permission: String?,
    val processName: String?
)

enum class ComponentType { ACTIVITY, SERVICE, RECEIVER, PROVIDER }

data class DexFileInfo(
    val entryName: String,
    val uncompressedSizeBytes: Long,
    val compressedSizeBytes: Long
)
