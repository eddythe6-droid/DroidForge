package ru.droidforge.dex

data class DexControlFlowBlock(val startAddress: Int, val endAddressExclusive: Int, val successors: List<Int>, val instructionCount: Int)
data class DexControlFlowResult(val blocks: List<DexControlFlowBlock>, val branchTargets: Set<Int>, val invalidTargets: Set<Int>, val exitAddresses: Set<Int>)

/** Builds a bounded basic-block map from decoded DEX instruction listings. It never executes bytecode. */
object DexControlFlowAnalyzer {
    private val addressPattern = Regex("^#([0-9a-fA-F]+)\\s+([^\\s]+)(?:\\s+(.*))?$")
    private val targetPattern = Regex(":([0-9a-fA-F]+)")
    private val conditional = setOf("if-eq", "if-ne", "if-lt", "if-ge", "if-gt", "if-le", "if-eqz", "if-nez", "if-ltz", "if-gez", "if-gtz", "if-lez")

    fun analyze(method: DisassembledMethod): DexControlFlowResult {
        val rows = method.instructions.mapNotNull { line ->
            val match = addressPattern.find(line.trim()) ?: return@mapNotNull null
            val address = match.groupValues[1].toIntOrNull(16) ?: return@mapNotNull null
            Triple(address, match.groupValues[2], match.groupValues[3])
        }.sortedBy { it.first }.distinctBy { it.first }
        if (rows.isEmpty()) return DexControlFlowResult(emptyList(), emptySet(), emptySet(), emptySet())
        val addresses = rows.map { it.first }.toSet()
        val targets = linkedSetOf<Int>()
        val leaders = sortedSetOf(rows.first().first)
        val exits = linkedSetOf<Int>()
        rows.forEachIndexed { index, row ->
            val address = row.first
            val opcode = row.second
            val operand = row.third
            val target = targetPattern.find(operand)?.groupValues?.get(1)?.toIntOrNull(16)
            if (target != null) { targets += target; if (target in addresses) leaders += target }
            val terminal = opcode.startsWith("return") || opcode == "throw"
            val unconditional = opcode == "goto" || opcode == "goto/16" || opcode == "goto/32"
            val conditionalBranch = opcode in conditional || opcode.contains("switch")
            if (terminal || unconditional) exits += address
            if ((terminal || unconditional || conditionalBranch) && index + 1 < rows.size) leaders += rows[index + 1].first
        }
        val leaderList = leaders.toList()
        val blocks = leaderList.mapIndexed { index, start ->
            val end = leaderList.getOrNull(index + 1) ?: (rows.last().first + 1)
            val blockRows = rows.filter { it.first >= start && it.first < end }
            val last = blockRows.lastOrNull()
            val successors = linkedSetOf<Int>()
            if (last != null) {
                val opcode = last.second
                val target = targetPattern.find(last.third)?.groupValues?.get(1)?.toIntOrNull(16)
                if (target != null && target in addresses) successors += target
                val fallsThrough = !(opcode.startsWith("return") || opcode == "throw" || opcode == "goto" || opcode == "goto/16" || opcode == "goto/32")
                if (fallsThrough) rows.firstOrNull { it.first >= end }?.let { successors += it.first }
            }
            DexControlFlowBlock(start, end, successors.toList(), blockRows.size)
        }
        return DexControlFlowResult(blocks, targets, targets - addresses, exits)
    }
}
