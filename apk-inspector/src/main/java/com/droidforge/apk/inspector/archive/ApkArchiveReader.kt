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
    val maxCompressionRatio: Double = 200.0
) {
    init {
        require(maxEntries > 0)
        require(maxTotalUncompressedBytes > 0)
        require(maxSingleEntryBytes > 0)
        require(maxCompressionRatio >= 1.0)
    }
}

data class ApkArchiveInventory(
    val entryNames: List<String>,
    val dexFiles: List<DexFileInfo>,
    val nativeLibraries: List<String>,
    val hasManifest: Boolean
)

/** Reads ZIP metadata only; it never extracts entries to disk. */
class ApkArchiveReader(
    private val limits: ApkArchiveLimits = ApkArchiveLimits()
) {
    fun read(apk: File): ApkArchiveInventory {
        if (!apk.isFile) {
            throw ApkInspectionException(ApkInspectionError.SOURCE_UNAVAILABLE, "APK-файл не найден")
        }

        try {
            ZipFile(apk).use { zip ->
                val names = ArrayList<String>()
                val dex = ArrayList<DexFileInfo>()
                val nativeLibraries = ArrayList<String>()
                val seen = HashSet<String>()
                var totalUncompressed = 0L
                var hasManifest = false
                val entries = zip.entries()

                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (names.size >= limits.maxEntries) {
                        throw ApkInspectionException(
                            ApkInspectionError.TOO_MANY_ENTRIES,
                            "В APK больше ${limits.maxEntries} ZIP-записей"
                        )
                    }
                    validateEntryName(entry.name)
                    if (!seen.add(entry.name)) {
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

                    names += entry.name
                    if (entry.name == "AndroidManifest.xml") hasManifest = true
                    if (!entry.isDirectory && DEX_PATTERN.matches(entry.name)) {
                        dex += DexFileInfo(entry.name, size, compressed)
                    }
                    if (!entry.isDirectory && entry.name.startsWith("lib/") && entry.name.endsWith(".so")) {
                        nativeLibraries += entry.name
                    }
                }

                dex.sortBy { dexIndex(it.entryName) }
                return ApkArchiveInventory(names, dex, nativeLibraries.sorted(), hasManifest)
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
        val unsafe = name.startsWith('/') ||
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

    private fun dexIndex(name: String): Int =
        name.removePrefix("classes").removeSuffix(".dex").ifEmpty { "1" }.toIntOrNull() ?: Int.MAX_VALUE

    private companion object {
        val DEX_PATTERN = Regex("classes([0-9]*)[.]dex")
    }
}
