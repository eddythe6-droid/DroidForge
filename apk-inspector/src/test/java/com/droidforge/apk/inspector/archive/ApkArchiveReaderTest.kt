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
    fun readsManifestAndMultidexInNumericOrder() {
        val apk = zip(
            "classes2.dex" to byteArrayOf(1, 2),
            "AndroidManifest.xml" to byteArrayOf(3, 4),
            "classes.dex" to byteArrayOf(5, 6)
        )
        try {
            val result = ApkArchiveReader().read(apk)
            assertTrue(result.hasManifest)
            assertEquals(listOf("classes.dex", "classes2.dex"), result.dexFiles.map { it.entryName })
            assertEquals(3, result.entryNames.size)
        } finally {
            apk.delete()
        }
    }

    @Test
    fun rejectsPathTraversalEntries() {
        val apk = zip("../outside.txt" to byteArrayOf(1))
        try {
            val error = expectInspectionError { ApkArchiveReader().read(apk) }
            assertEquals(ApkInspectionError.UNSAFE_ENTRY_NAME, error.error)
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
