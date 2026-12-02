package ru.droidforge.dex

import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class DexBytecodeDisassemblerTest {
    @Test fun rejectsNonDexInputWithoutThrowing() {
        assertTrue(DexBytecodeDisassembler.disassemble(ByteArray(128)).isEmpty())
    }

    @Test fun acceptsMinimalDexWithNoClasses() {
        val bytes = ByteArray(0x71)
        byteArrayOf(100, 101, 120, 10, 48, 51, 53, 0).map { it.toByte() }.toByteArray().copyInto(bytes)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(32, bytes.size)
            putInt(36, 0x70)
            putInt(40, 0x12345678)
        }
        assertTrue(DexBytecodeDisassembler.disassemble(bytes).isEmpty())
    }

    @Test fun rejectsTruncatedHeaderWithoutThrowing() {
        assertTrue(DexBytecodeDisassembler.disassemble(ByteArray(40)).isEmpty())
    }
}
