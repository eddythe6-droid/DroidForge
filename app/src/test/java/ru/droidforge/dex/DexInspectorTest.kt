package ru.droidforge.dex

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

class DexInspectorTest {
    private fun header(): ByteArray {
        val bytes = ByteArray(0x71)
        byteArrayOf(100, 101, 120, 10, 48, 51, 53, 0).map { it.toByte() }.toByteArray().copyInto(bytes)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(32, bytes.size)
        buffer.putInt(36, 0x70)
        buffer.putInt(40, 0x12345678)
        return bytes
    }

    private fun seal(bytes: ByteArray): ByteArray {
        val signature = MessageDigest.getInstance("SHA-1").digest(bytes.copyOfRange(32, bytes.size))
        signature.copyInto(bytes, 12)
        val checksum = Adler32().apply { update(bytes, 12, bytes.size - 12) }.value
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(8, checksum.toInt())
        return bytes
    }

    @Test fun parsesMinimalHeader() {
        val result = DexInspector.inspect(header())
        assertEquals("035", result.version)
        assertEquals(0L, result.stringCount)
        assertTrue(result.classes.isEmpty())
        assertTrue(result.methods.isEmpty())
        assertTrue(result.fields.isEmpty())
        assertEquals(0x71L, result.fileSize)
    }

    @Test fun rejectsBadMagic() {
        assertTrue(runCatching { DexInspector.inspect(ByteArray(0x70)) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsTruncatedFile() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(32, 4096)
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsBadEndian() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(40, 0x78563412)
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsOutOfBoundsTable() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(56, 1); putInt(60, 0x6f)
        }
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsHugeTable() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(56, 300001); putInt(60, 0x70)
        }
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun exposesHeaderChecksumAndSha1() {
        val result = DexInspector.inspect(header())
        assertEquals(40, result.signatureSha1.length)
        assertFalse(result.checksumValid)
        assertFalse(result.signatureValid)
    }

    @Test fun acceptsValidChecksumAndSignature() {
        val result = DexInspector.inspect(seal(header()))
        assertTrue(result.checksumValid)
        assertTrue(result.signatureValid)
    }

    @Test fun detectsChecksumTampering() {
        val bytes = seal(header())
        bytes[112] = (bytes[112].toInt() xor 1).toByte()
        assertFalse(DexInspector.inspect(bytes).checksumValid)
    }

    @Test fun detectsSignatureTampering() {
        val bytes = seal(header())
        bytes[112] = (bytes[112].toInt() xor 1).toByte()
        assertFalse(DexInspector.inspect(bytes).signatureValid)
    }

    @Test fun rejectsMisalignedStringTable() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(56, 1); putInt(60, 0x71)
        }
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsNonZeroOffsetForEmptyTable() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(60, 0x70)
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsInvalidLinkSection() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(44, 8); putInt(48, 0x6c)
        }
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsInvalidMapOffset() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(52, 0x6f)
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsInvalidDataSection() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(104, 8); putInt(108, 0x6c)
        }
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun rejectsMismatchedDataSizeAndOffset() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(104, 8)
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun reportsStoredHeaderMetadata() {
        val bytes = header()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(44, 0); putInt(48, 0); putInt(52, 0)
        }
        val result = DexInspector.inspect(bytes)
        assertEquals(0L, result.linkSize)
        assertEquals(0L, result.linkOffset)
        assertEquals(0L, result.mapOffset)
        assertEquals(0x12345678L, result.endianTag)
    }

    @Test fun rejectsUnknownVersionCharacters() {
        val bytes = header()
        bytes[4] = 'x'.code.toByte()
        assertTrue(runCatching { DexInspector.inspect(bytes) }.exceptionOrNull() is DexFormatException)
    }

    @Test fun detectsBufferLongerThanDeclaredFile() {
        val bytes = header() + byteArrayOf(1, 2, 3)
        val result = DexInspector.inspect(bytes)
        assertTrue(result.warnings.any { it.contains("буфера") })
    }

    @Test fun returnsStableWarningListWithoutDuplicates() {
        val result = DexInspector.inspect(header())
        assertEquals(result.warnings.distinct(), result.warnings)
    }
}
