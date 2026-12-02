package com.droidforge.apk.inspector

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.droidforge.apk.inspector.archive.ApkArchiveLimits
import com.droidforge.apk.inspector.archive.ApkArchiveReader
import com.droidforge.apk.inspector.manifest.AndroidManifestReader
import com.droidforge.apk.inspector.model.ApkInspectionReport
import java.io.File
import java.io.FileOutputStream
import java.io.InterruptedIOException
import java.security.MessageDigest

data class ApkInspectionLimits(
    val maxInputBytes: Long = 512L * 1024L * 1024L,
    val archiveLimits: ApkArchiveLimits = ApkArchiveLimits()
) {
    init { require(maxInputBytes > 0L) }
}

data class ApkInspectionProgress(
    val stage: Stage,
    val bytesCopied: Long = 0L
) {
    enum class Stage { COPYING, READING_ARCHIVE, PARSING_MANIFEST, COMPLETE }
}

/**
 * Read-only APK inspection. Call from Dispatchers.IO.
 * The selected URI is copied to an app-private temporary file and the original is never modified.
 */
class ApkInspector(
    context: Context,
    private val limits: ApkInspectionLimits = ApkInspectionLimits()
) {
    private val resolver = context.contentResolver
    private val packageManager = context.packageManager
    private val cacheDir = context.cacheDir

    /**
     * Non-throwing entry point for UI/ViewModel consumers. Expected IO, SAF, ZIP and
     * Manifest failures are returned as a typed value; fatal VM errors are not swallowed.
     */
    fun inspectSafely(
        uri: Uri,
        isCancelled: () -> Boolean = { Thread.currentThread().isInterrupted },
        onProgress: (ApkInspectionProgress) -> Unit = {}
    ): ApkInspectionResult = runInspectionSafely {
        inspect(uri, isCancelled, onProgress)
    }

    fun inspect(
        uri: Uri,
        isCancelled: () -> Boolean = { Thread.currentThread().isInterrupted },
        onProgress: (ApkInspectionProgress) -> Unit = {}
    ): ApkInspectionReport {
        try {
            val displayName = try {
                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index) else null
                    } else null
                } ?: "selected.apk"
            } catch (e: Exception) {
                throw ApkInspectionException(
                    ApkInspectionError.SOURCE_UNAVAILABLE,
                    "Не удалось получить сведения о выбранном APK",
                    e
                )
            }

            val tempFile = try {
                File.createTempFile("droidforge-inspect-", ".apk", cacheDir)
            } catch (e: Exception) {
                throw ApkInspectionException(
                    ApkInspectionError.IO_FAILURE,
                    "Не удалось создать временный файл для анализа APK",
                    e
                )
            }

            try {
                val sha256 = copyBounded(uri, tempFile, isCancelled, onProgress)
                onProgress(ApkInspectionProgress(ApkInspectionProgress.Stage.READING_ARCHIVE))
                val inventory = ApkArchiveReader(limits.archiveLimits).read(tempFile, isCancelled)
                if (!inventory.hasManifest) {
                    throw ApkInspectionException(
                        ApkInspectionError.MANIFEST_MISSING,
                        "В APK отсутствует AndroidManifest.xml"
                    )
                }

                if (isCancelled()) cancelled()
                onProgress(ApkInspectionProgress(ApkInspectionProgress.Stage.PARSING_MANIFEST))
                val manifest = AndroidManifestReader(packageManager).read(tempFile.absolutePath)
                onProgress(ApkInspectionProgress(ApkInspectionProgress.Stage.COMPLETE))

                return ApkInspectionReport(
                    sourceName = displayName,
                    applicationLabel = manifest.applicationLabel,
                    fileSizeBytes = tempFile.length(),
                    packageName = manifest.packageName,
                    versionName = manifest.versionName,
                    versionCode = manifest.versionCode,
                    minSdkVersion = manifest.minSdkVersion,
                    targetSdkVersion = manifest.targetSdkVersion,
                    compileSdkVersion = manifest.compileSdkVersion,
                    requestedPermissions = manifest.requestedPermissions,
                    components = manifest.components,
                    dexFiles = inventory.dexFiles,
                    nativeLibraries = inventory.nativeLibraries,
                    archiveEntryCount = inventory.entryCount,
                    sha256 = sha256,
                    signing = manifest.signing,
                    debuggable = manifest.debuggable,
                    allowBackup = manifest.allowBackup,
                    usesCleartextTraffic = manifest.usesCleartextTraffic
                )
            } finally {
                // Best-effort cleanup: this is an app-private cache file, never the source URI.
                tempFile.delete()
            }
        } catch (e: ApkInspectionException) {
            throw e
        } catch (e: InterruptedIOException) {
            throw ApkInspectionException(
                ApkInspectionError.ANALYSIS_CANCELLED,
                "Анализ APK прерван",
                e
            )
        } catch (e: Exception) {
            throw ApkInspectionException(
                ApkInspectionError.IO_FAILURE,
                "Не удалось выполнить анализ выбранного APK",
                e
            )
        }
    }

    private fun copyBounded(
        uri: Uri,
        destination: File,
        isCancelled: () -> Boolean,
        onProgress: (ApkInspectionProgress) -> Unit
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = try {
            resolver.openInputStream(uri)
        } catch (e: Exception) {
            throw ApkInspectionException(
                ApkInspectionError.SOURCE_UNAVAILABLE,
                "Не удалось открыть выбранный APK",
                e
            )
        } ?: throw ApkInspectionException(
            ApkInspectionError.SOURCE_UNAVAILABLE,
            "Не удалось открыть выбранный APK"
        )

        input.use { source ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    if (isCancelled()) cancelled()
                    val read = source.read(buffer)
                    if (read < 0) break
                    if (read == 0) {
                        val single = source.read()
                        if (single < 0) break
                        if (total >= limits.maxInputBytes) inputTooLarge()
                        output.write(single)
                        digest.update(single.toByte())
                        total++
                    } else {
                        if (read.toLong() > limits.maxInputBytes - total) inputTooLarge()
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        total += read
                    }
                    onProgress(ApkInspectionProgress(ApkInspectionProgress.Stage.COPYING, total))
                }
                output.flush()
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private fun inputTooLarge(): Nothing = throw ApkInspectionException(
        ApkInspectionError.INPUT_TOO_LARGE,
        "APK превышает лимит ${limits.maxInputBytes / (1024L * 1024L)} МБ"
    )

    private fun cancelled(): Nothing {
        throw ApkInspectionException(
            ApkInspectionError.ANALYSIS_CANCELLED,
            "Анализ APK отменён",
            InterruptedIOException("Анализ APK отменён")
        )
    }
}
