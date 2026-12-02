package com.droidforge.apk.inspector.archive

import com.droidforge.apk.inspector.ApkInspectionError
import com.droidforge.apk.inspector.ApkInspectionException
import com.droidforge.apk.inspector.model.DexFileInfo
import java.io.File
import java.util.zip.ZipFile

data class ApkArchiveLimits(
    val maxEntries: Int = 20_000,
    val maxTotalUncompressedBytes: Long = 1_500L * 1024L * 1024L,
    val maxSingleEntryBytes: Long = 512L * 1024L * 1024L,
    val maxManifestBytes: Long = 16L * 1024L * 1024L,
    val maxEntryNameBytes: Int = 4_096,
    val maxTotalEntryNameBytes: Long = 16L * 1024L * 1024L,
    val maxCompressionRatio: Double = 200.0
) {
    init {
        require(maxEntries > 0)
        require(maxTotalUncompressedBytes > 0)
        require(maxSingleEntryBytes > 0)
        require(maxManifestBytes > 0)
        require(maxEntryNameBytes > 0)
        require(maxTotalEntryNameBytes > 0)
        require(maxCompressionRatio.isFinite() && maxCompressionRatio >= 1.0)
    }
}

data class ApkArchiveInventory(
    val entryCount: Int,
    val dexFiles: List<DexFileInfo>,
    val hasManifest: Boolean,
    val nativeLibraries: List<String> = emptyList()
)

/**
 * Reads ZIP central-directory metadata only; it never extracts entries.
 * The entry names are validated but not retained, keeping memory bounded by DEX/native inventory.
 */
class ApkArchiveReader(
    private val limits: ApkArchiveLimits = ApkArchiveLimits()
) {
    fun read(
        apk: File,
        isCancelled: () -> Boolean = { Thread.currentThread().isInterrupted }
    ): ApkArchiveInventory {
        if (!apk.isFile) {
            throw ApkInspectionException(ApkInspectionError.SOURCE_UNAVAILABLE, "APK-файл не найден")
        }

        try {
            ZipFile(apk).use { zip ->
                val seenNames = HashSet<String>()
                val dex = ArrayList<DexFileInfo>()
                val nativeLibraries = ArrayList<String>()
                var entryCount = 0
                var totalUncompressed = 0L
                var totalEntryNameBytes = 0L
                var hasManifest = false
                val entries = zip.entries()

                while (entries.hasMoreElements()) {
                    if (isCancelled()) cancelled()
                    val entry = entries.nextElement()
                    if (entryCount >= limits.maxEntries) {
                        throw ApkInspectionException(
                            ApkInspectionError.TOO_MANY_ENTRIES,
                            "В APK больше ${limits.maxEntries} ZIP-записей"
                        )
                    }
                    validateEntryName(entry.name)
                    val entryNameBytes = entry.name.toByteArray(Charsets.UTF_8).size
                    if (entryNameBytes > limits.maxEntryNameBytes ||
                        entryNameBytes.toLong() > limits.maxTotalEntryNameBytes - totalEntryNameBytes
                    ) {
                        throw ApkInspectionException(
                            ApkInspectionError.ENTRY_NAME_LIMIT_EXCEEDED,
                            "Слишком длинное имя ZIP-записи или превышен общий лимит имён"
                        )
                    }
                    totalEntryNameBytes += entryNameBytes
                    if (!seenNames.add(entry.name)) {
                        throw ApkInspectionException(
                            ApkInspectionError.DUPLICATE_ENTRY,
                            "Повторяющаяся запись ZIP: ${entry.name}"
                        )
                    }

                    val size = entry.size
                    val compressed = entry.compressedSize
                    if (size < 0L || compressed < 0L) {
                        throw ApkInspectionException(
                            ApkInspectionError.INVALID_ZIP,
                            "Некорректный размер ZIP-записи: ${entry.name}"
                        )
                    }
                    if (entry.name == "AndroidManifest.xml" && size > limits.maxManifestBytes) {
                        throw ApkInspectionException(
                            ApkInspectionError.MANIFEST_TOO_LARGE,
                            "AndroidManifest.xml превышает безопасный лимит"
                        )
                    }
                    if (size > limits.maxSingleEntryBytes) {
                        throw ApkInspectionException(
                            ApkInspectionError.ENTRY_TOO_LARGE,
                            "ZIP-запись превышает допустимый размер: ${entry.name}"
                        )
                    }
                    if (size > limits.maxTotalUncompressedBytes - totalUncompressed) {
                        throw ApkInspectionException(
                            ApkInspectionError.ARCHIVE_TOO_LARGE,
                            "Суммарный распакованный размер APK превышает лимит"
                        )
                    }
                    totalUncompressed += size

                    if (size > 0L) {
                        val ratio = if (compressed == 0L) Double.POSITIVE_INFINITY
                        else size.toDouble() / compressed.toDouble()
                        if (ratio > limits.maxCompressionRatio) {
                            throw ApkInspectionException(
                                ApkInspectionError.SUSPICIOUS_COMPRESSION_RATIO,
                                "Подозрительная степень сжатия у записи: ${entry.name}"
                            )
                        }
                    }

                    entryCount++
                    if (entry.name == "AndroidManifest.xml") hasManifest = true
                    if (!entry.isDirectory) {
                        dexIndex(entry.name)?.let { dex += DexFileInfo(entry.name, size, compressed) }
                        if (entry.name.startsWith("lib/") && entry.name.endsWith(".so")) {
                            nativeLibraries += entry.name
                        }
                    }
                }

                dex.sortBy { dexIndex(it.entryName) ?: Int.MAX_VALUE }
                nativeLibraries.sort()
                return ApkArchiveInventory(entryCount, dex, hasManifest, nativeLibraries)
            }
        } catch (e: ApkInspectionException) {
            throw e
        } catch (e: Exception) {
            throw ApkInspectionException(
                ApkInspectionError.INVALID_ZIP,
                "Не удалось прочитать ZIP-контейнер APK",
                e
            )
        }
    }

    private fun validateEntryName(name: String) {
        val backslash = 92.toChar()
        val segments = name.replace(backslash, '/').split('/')
        val unsafe = name.isEmpty() ||
            name.startsWith('/') ||
            name.startsWith(backslash.toString()) ||
            name.contains(backslash) ||
            name.indexOf(0.toChar()) >= 0 ||
            Regex("^[A-Za-z]:").containsMatchIn(name) ||
            segments.any { it == ".." }
        if (unsafe) {
            throw ApkInspectionException(
                ApkInspectionError.UNSAFE_ENTRY_NAME,
                "Небезопасный путь ZIP-записи: $name"
            )
        }
    }

    /** Android multidex convention: classes.dex, classes2.dex, classes3.dex, ... */
    private fun dexIndex(name: String): Int? {
        if (name == "classes.dex") return 1
        if (!name.startsWith("classes") || !name.endsWith(".dex")) return null
        val suffix = name.removePrefix("classes").removeSuffix(".dex")
        if (suffix.length > 9 || suffix.isEmpty() || suffix[0] !in '1'..'9' || suffix.any { it !in '0'..'9' }) {
            return null
        }
        return suffix.toIntOrNull()?.takeIf { it >= 2 }
    }

    private fun cancelled(): Nothing {
        throw ApkInspectionException(
            ApkInspectionError.ANALYSIS_CANCELLED,
            "Анализ APK отменён"
        )
    }
}
