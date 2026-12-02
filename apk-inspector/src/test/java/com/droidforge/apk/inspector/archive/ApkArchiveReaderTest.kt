package com.droidforge.apk.inspector.archive

import com.droidforge.apk.inspector.ApkInspectionError
import com.droidforge.apk.inspector.ApkInspectionException
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkArchiveReaderTest {
    @Test
    fun readsManifestAndMultidexInNumericOrderAndCountsEntries() {
        val apk = zip(
            "classes10.dex" to byteArrayOf(1),
            "classes2.dex" to byteArrayOf(2),
            "AndroidManifest.xml" to byteArrayOf(3),
            "classes.dex" to byteArrayOf(4),
            "classes1.dex" to byteArrayOf(5),
            "classes02.dex" to byteArrayOf(6),
            "assets/readme.txt" to byteArrayOf(7)
        )
        try {
            val result = ApkArchiveReader().read(apk)
            assertTrue(result.hasManifest)
            assertEquals(
                listOf("classes.dex", "classes2.dex", "classes10.dex"),
                result.dexFiles.map { it.entryName }
            )
            assertEquals(7, result.entryCount)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun reportsNativeLibrariesByAbi() {
        val apk = zip(
            "lib/arm64-v8a/libsample.so" to byteArrayOf(1, 2),
            "lib/armeabi-v7a/libsample.so" to byteArrayOf(3),
            "assets/readme.txt" to byteArrayOf(4)
        )
        try {
            val result = ApkArchiveReader().read(apk)
            assertEquals(
                listOf("lib/arm64-v8a/libsample.so", "lib/armeabi-v7a/libsample.so").sorted(),
                result.nativeLibraries
            )
        } finally {
            apk.delete()
        }
    }

    @Test
    fun rejectsPathTraversalAndAbsolutePaths() {
        listOf("../outside.txt", "folder/../outside.txt", "/absolute.txt", "C:/outside.txt", "..\\\\outside.txt")
            .forEach { name ->
                val apk = zip(name to byteArrayOf(1))
                try {
                    val error = expectInspectionError { ApkArchiveReader().read(apk) }
                    assertEquals("entry=$name", ApkInspectionError.UNSAFE_ENTRY_NAME, error.error)
                } finally {
                    apk.delete()
                }
            }
    }

    @Test
    fun scansLargeEntryCountWithinConfiguredLimit() {
        val entries = Array(1_500) { index -> "assets/item-$index.bin" to byteArrayOf(index.toByte()) }
        val apk = zip(*entries)
        try {
            val result = ApkArchiveReader(ApkArchiveLimits(maxEntries = 1_500)).read(apk)
            assertEquals(1_500, result.entryCount)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun enforcesEntryCountLimit() {
        val apk = zip("one" to byteArrayOf(1), "two" to byteArrayOf(2))
        try {
            val reader = ApkArchiveReader(ApkArchiveLimits(maxEntries = 1))
            val error = expectInspectionError { reader.read(apk) }
            assertEquals(ApkInspectionError.TOO_MANY_ENTRIES, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun enforcesSingleEntryAndTotalExpandedSizeLimits() {
        val singleEntryApk = zip("large.bin" to ByteArray(32) { 1 })
        try {
            val error = expectInspectionError {
                ApkArchiveReader(ApkArchiveLimits(maxSingleEntryBytes = 16)).read(singleEntryApk)
            }
            assertEquals(ApkInspectionError.ENTRY_TOO_LARGE, error.error)
        } finally {
            singleEntryApk.delete()
        }

        val totalApk = zip("one.bin" to ByteArray(12) { 1 }, "two.bin" to ByteArray(12) { 2 })
        try {
            val error = expectInspectionError {
                ApkArchiveReader(
                    ApkArchiveLimits(
                        maxSingleEntryBytes = 16,
                        maxTotalUncompressedBytes = 20,
                        maxCompressionRatio = 200.0
                    )
                ).read(totalApk)
            }
            assertEquals(ApkInspectionError.ARCHIVE_TOO_LARGE, error.error)
        } finally {
            totalApk.delete()
        }
    }

    @Test
    fun rejectsOversizedManifestBeforePackageManagerParsing() {
        val apk = zip("AndroidManifest.xml" to ByteArray(17 * 1024 * 1024) { (it % 251).toByte() })
        try {
            val error = expectInspectionError {
                ApkArchiveReader(
                    ApkArchiveLimits(maxCompressionRatio = Double.MAX_VALUE)
                ).read(apk)
            }
            assertEquals(ApkInspectionError.MANIFEST_TOO_LARGE, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun capsZipEntryNameLengthBeforeRetainingNames() {
        val apk = zip(("a".repeat(80) + ".txt") to byteArrayOf(1))
        try {
            val error = expectInspectionError {
                ApkArchiveReader(ApkArchiveLimits(maxEntryNameBytes = 32)).read(apk)
            }
            assertEquals(ApkInspectionError.ENTRY_NAME_LIMIT_EXCEEDED, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun rejectsSuspiciousCompressionRatio() {
        val apk = zip("payload.bin" to ByteArray(32_000))
        try {
            val reader = ApkArchiveReader(ApkArchiveLimits(maxCompressionRatio = 5.0))
            val error = expectInspectionError { reader.read(apk) }
            assertEquals(ApkInspectionError.SUSPICIOUS_COMPRESSION_RATIO, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun rejectsDuplicateCentralDirectoryNames() {
        val apk = zip("one.txt" to byteArrayOf(1), "two.txt" to byteArrayOf(2))
        try {
            val bytes = apk.readBytes()
            val original = "two.txt".toByteArray(Charsets.US_ASCII)
            val replacement = "one.txt".toByteArray(Charsets.US_ASCII)
            var replaced = 0
            for (index in 0..bytes.size - original.size) {
                if (original.indices.all { bytes[index + it] == original[it] }) {
                    replacement.copyInto(bytes, index)
                    replaced++
                }
            }
            assertTrue("expected local and central directory names", replaced >= 2)
            apk.writeBytes(bytes)
            val error = expectInspectionError { ApkArchiveReader().read(apk) }
            assertEquals(ApkInspectionError.DUPLICATE_ENTRY, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun observesCancellationWhileScanning() {
        val apk = zip("one.bin" to byteArrayOf(1))
        try {
            val error = expectInspectionError {
                ApkArchiveReader().read(apk) { true }
            }
            assertEquals(ApkInspectionError.ANALYSIS_CANCELLED, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun reportsCorruptZip() {
        val apk = File.createTempFile("bad-apk", ".apk")
        try {
            apk.writeBytes("not a zip archive".toByteArray())
            val error = expectInspectionError { ApkArchiveReader().read(apk) }
            assertEquals(ApkInspectionError.INVALID_ZIP, error.error)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun validArchiveWithoutManifestIsReportedAsSuch() {
        val apk = zip("classes.dex" to byteArrayOf(1))
        try {
            assertFalse(ApkArchiveReader().read(apk).hasManifest)
        } finally {
            apk.delete()
        }
    }

    private fun expectInspectionError(block: () -> Unit): ApkInspectionException {
        try {
            block()
        } catch (error: ApkInspectionException) {
            return error
        }
        throw AssertionError("Expected ApkInspectionException")
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): File {
        val file = File.createTempFile("apk-reader-test", ".apk")
        ZipOutputStream(file.outputStream()).use { output ->
            entries.forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }
        return file
    }
}
