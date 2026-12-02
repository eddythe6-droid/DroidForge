package ru.droidforge.dex
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
class DexInspectorTest {
 private fun header():ByteArray { val a=ByteArray(0x70); byteArrayOf(100,101,120,10,48,51,53,0).map{it.toByte()}.toByteArray().copyInto(a); val b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);b.putInt(32,a.size);b.putInt(36,0x70);b.putInt(40,0x12345678);return a }
 @Test fun parsesMinimalHeader(){val r=DexInspector.inspect(header());assertEquals("035",r.version);assertEquals(0L,r.stringCount);assertTrue(r.classes.isEmpty())}
 @Test fun rejectsBadMagic(){assertTrue(runCatching{DexInspector.inspect(ByteArray(0x70))}.exceptionOrNull() is DexFormatException)}
 @Test fun rejectsTruncatedFile(){val a=header();ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN).putInt(32,4096);assertTrue(runCatching{DexInspector.inspect(a)}.exceptionOrNull() is DexFormatException)}
 @Test fun rejectsBadEndian(){val a=header();ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN).putInt(40,0x78563412);assertTrue(runCatching{DexInspector.inspect(a)}.exceptionOrNull() is DexFormatException)}
 @Test fun rejectsOutOfBoundsTable(){val a=header();val b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);b.putInt(56,1);b.putInt(60,0x6f);assertTrue(runCatching{DexInspector.inspect(a)}.exceptionOrNull() is DexFormatException)}
 @Test fun rejectsHugeTable(){val a=header();val b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);b.putInt(56,300001);b.putInt(60,0x70);assertTrue(runCatching{DexInspector.inspect(a)}.exceptionOrNull() is DexFormatException)}
 @Test fun exposesHeaderChecksumAndSha1(){val a=header();ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN).putInt(8,123);val r=DexInspector.inspect(a);assertEquals(123L,r.checksum);assertEquals(40,r.signatureSha1.length)}
}
