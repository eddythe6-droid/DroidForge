package ru.droidforge.dex

data class DexOpcodeMetrics(
    val totalInstructions: Int,
    val branchInstructions: Int,
    val invokeInstructions: Int,
    val fieldInstructions: Int,
    val constantInstructions: Int,
    val returnInstructions: Int,
    val unknownInstructions: Int,
    val opcodeCounts: Map<String, Int>
)

/** Computes deterministic instruction statistics from the disassembler's emitted listing. */
object DexOpcodeAnalyzer {
    fun analyze(methods: List<DisassembledMethod>): DexOpcodeMetrics {
        val counts = linkedMapOf<String, Int>()
        var branches = 0
        var invokes = 0
        var fields = 0
        var constants = 0
        var returns = 0
        var unknown = 0
        var total = 0
        methods.forEach { method ->
            method.instructions.forEach { line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("#")) return@forEach
                val mnemonic = trimmed.substringAfter(' ').substringBefore(' ').trim()
                if (mnemonic.isEmpty()) return@forEach
                total++
                counts[mnemonic] = (counts[mnemonic] ?: 0) + 1
                when {
                    mnemonic.startsWith("if-") || mnemonic.startsWith("goto") || mnemonic.contains("switch") -> branches++
                    mnemonic.startsWith("invoke-") -> invokes++
                    mnemonic.startsWith("iget") || mnemonic.startsWith("iput") || mnemonic.startsWith("sget") || mnemonic.startsWith("sput") -> fields++
                    mnemonic.startsWith("const") || mnemonic.contains("literal") -> constants++
                    mnemonic.startsWith("return") -> returns++
                    mnemonic.startsWith("opcode-") || mnemonic == ".word" -> unknown++
                }
            }
        }
        return DexOpcodeMetrics(total, branches, invokes, fields, constants, returns, unknown, counts.toList().sortedByDescending { it.second }.toMap())
    }
}

data class DexMethodSummary(
    val signature: String,
    val registers: Int,
    val incomingRegisters: Int,
    val outgoingRegisters: Int,
    val instructionCount: Int,
    val branchCount: Int,
    val invokeCount: Int
)

object DexMethodAnalyzer {
    fun summarize(methods: List<DisassembledMethod>): List<DexMethodSummary> = methods.map { method ->
        val mnemonics = method.instructions.map { it.trim().substringAfter(' ').substringBefore(' ') }
        DexMethodSummary(
            method.signature, method.registers, method.incoming, method.outgoing,
            mnemonics.count { it.isNotBlank() },
            mnemonics.count { it.startsWith("if-") || it.startsWith("goto") || it.contains("switch") },
            mnemonics.count { it.startsWith("invoke-") }
        )
    }
}