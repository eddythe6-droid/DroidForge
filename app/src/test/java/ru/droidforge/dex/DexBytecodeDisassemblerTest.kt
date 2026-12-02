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

    @Test fun decodesRegisterLiteralsAndInstructionOffsets() {
        val bytes = ByteArray(0xc8)
        byteArrayOf(100, 101, 120, 10, 48, 51, 53, 0).map { it.toByte() }.toByteArray().copyInto(bytes)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(32, bytes.size)
        b.putInt(36, 0x70)
        b.putInt(40, 0x12345678)
        // One string_id, type_id, method_id and class_def.
        b.putInt(56, 1); b.putInt(60, 0x70)
        b.putInt(64, 1); b.putInt(68, 0x74)
        b.putInt(88, 1); b.putInt(92, 0x78)
        b.putInt(96, 1); b.putInt(100, 0x80)
        b.putInt(0x70, 0xa0) // string_data_off
        b.putInt(0x74, 0) // descriptor string_idx
        b.putShort(0x78, 0); b.putShort(0x7a, 0); b.putInt(0x7c, 0)
        b.putInt(0x80, 0) // class_idx
        b.putInt(0x84, 1) // access_flags
        b.putInt(0x88, -1) // superclass_idx
        b.putInt(0x8c, 0); b.putInt(0x90, -1)
        b.putInt(0x94, 0); b.putInt(0x98, 0xa8) // class_data_off
        b.putInt(0x9c, 0)
        // MUTF-8 string "run".
        bytes[0xa0] = 3; bytes[0xa1] = 'r'.code.toByte()
        bytes[0xa2] = 'u'.code.toByte(); bytes[0xa3] = 'n'.code.toByte()
        bytes[0xa4] = 0
        // class_data: no fields, one direct method, no virtual methods.
        byteArrayOf(0, 0, 1, 0, 0, 1, 0xb0.toByte(), 1).copyInto(bytes, 0xa8)
        // code_item: const/4 v2, #3; return v0.
        b.putShort(0xb0, 2); b.putShort(0xb2, 1); b.putShort(0xb4, 0)
        b.putShort(0xb6, 0); b.putInt(0xb8, 0); b.putInt(0xbc, 2)
        b.putShort(0xc0, 0x3212); b.putShort(0xc2, 0x000f)

        val method = DexBytecodeDisassembler.disassemble(bytes).single()
        assertTrue(method.instructions.any { it.contains("const/4 v2, #3") })
        assertTrue(method.instructions.any { it.contains("return v0") })
    }

    @Test fun skipsReservedOpcodesInsteadOfTreatingThemAsInstructions() {
        // Reserved opcode 0x73 must not consume following code units as a valid instruction.
        val bytes = minimalMethodDex(shortArrayOf(0x0073, 0x000e))
        val method = DexBytecodeDisassembler.disassemble(bytes).single()
        assertTrue(method.instructions.first().contains(".word 0x73"))
        assertTrue(method.instructions.last().contains("return-void"))
    }

    private fun minimalMethodDex(instructions: ShortArray): ByteArray {
        val bytes = ByteArray(0xc0 + instructions.size * 2)
        byteArrayOf(100, 101, 120, 10, 48, 51, 53, 0).map { it.toByte() }.toByteArray().copyInto(bytes)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(32, bytes.size); b.putInt(36, 0x70); b.putInt(40, 0x12345678)
        b.putInt(56, 1); b.putInt(60, 0x70); b.putInt(64, 1); b.putInt(68, 0x74)
        b.putInt(88, 1); b.putInt(92, 0x78); b.putInt(96, 1); b.putInt(100, 0x80)
        b.putInt(0x70, 0xa0); b.putInt(0x74, 0)
        b.putShort(0x78, 0); b.putShort(0x7a, 0); b.putInt(0x7c, 0)
        b.putInt(0x80, 0); b.putInt(0x84, 1); b.putInt(0x88, -1)
        b.putInt(0x8c, 0); b.putInt(0x90, -1); b.putInt(0x94, 0)
        b.putInt(0x98, 0xa8); b.putInt(0x9c, 0)
        bytes[0xa0] = 3; bytes[0xa1] = 'r'.code.toByte()
        bytes[0xa2] = 'u'.code.toByte(); bytes[0xa3] = 'n'.code.toByte(); bytes[0xa4] = 0
        byteArrayOf(0, 0, 1, 0, 0, 1, 0xc0.toByte(), 1).copyInto(bytes, 0xa8)
        b.putShort(0xb0, 2); b.putShort(0xb2, 1); b.putShort(0xb4, 0)
        b.putShort(0xb6, 0); b.putInt(0xb8, 0); b.putInt(0xbc, instructions.size)
        instructions.forEachIndexed { index, value -> b.putShort(0xc0 + index * 2, value.toInt()) }
        return bytes
    }

}
