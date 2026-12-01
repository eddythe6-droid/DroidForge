package ru.droidforge.data

data class ApkComponent(val type: String, val name: String, val exported: Boolean)

data class ApkReport(
    val uri: String,
    val fileName: String,
    val sizeBytes: Long,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int?,
    val permissions: List<String>,
    val components: List<ApkComponent>,
    val dexFiles: List<String>,
    val nativeLibraries: List<String>,
    val archiveEntries: Int,
    val sha256: String
) {
    val exportedCount: Int get() = components.count { it.exported }
    val riskCount: Int get() = permissions.count {
        it.substringAfterLast('.').uppercase() in setOf(
            "READ_SMS", "SEND_SMS", "RECEIVE_SMS", "READ_CONTACTS",
            "READ_CALL_LOG", "RECORD_AUDIO", "CAMERA", "ACCESS_FINE_LOCATION",
            "ACCESS_BACKGROUND_LOCATION", "REQUEST_INSTALL_PACKAGES"
        )
    }
}
