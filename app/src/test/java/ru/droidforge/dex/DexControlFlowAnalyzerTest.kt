package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexControlFlowAnalyzerTest {
    @Test fun splitsConditionalBranchIntoBasicBlocks() {
        val method = method("#0000 const/4 v0, #1", "#0001 if-eqz v0, :0003", "#0003 return-void")
        val result = DexControlFlowAnalyzer.analyze(method)
        assertEquals(listOf(0, 3), result.blocks.map { it.startAddress })
        assertEquals(listOf(3, 3), result.blocks.map { it.endAddressExclusive })
        assertEquals(listOf(1, 0), result.blocks.map { it.instructionCount })
        assertEquals(setOf(3), result.branchTargets)
        assertTrue(result.invalidTargets.isEmpty())
    }

    @Test fun detectsInvalidBranchTargets() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 goto :00ff", "#0001 return-void"))
        assertEquals(setOf(255), result.invalidTargets)
        assertTrue(result.blocks.first().successors.isEmpty())
    }

    @Test fun doesNotAddFallThroughAfterReturnOrGoto() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 goto :0002", "#0001 nop", "#0002 return-void"))
        assertEquals(listOf(2), result.blocks.first().successors)
        assertTrue(result.blocks.last().successors.isEmpty())
    }

    @Test fun emptyAndMalformedListingsProduceEmptyResult() {
        assertTrue(DexControlFlowAnalyzer.analyze(method()).blocks.isEmpty())
        assertTrue(DexControlFlowAnalyzer.analyze(method("not an instruction")).blocks.isEmpty())
    }

    private fun method(vararg lines: String) = DisassembledMethod("LExample;->run()V", 2, 1, 1, lines.toList())
}
