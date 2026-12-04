package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexControlFlowAnalyzerTest {
    @Test fun splitsConditionalBranchIntoBasicBlocks() {
        val method = method("#0000 const/4 v0, #1", "#0001 if-eqz v0, :0003", "#0003 return-void")
        val result = DexControlFlowAnalyzer.analyze(method)
        assertEquals(listOf(0, 3), result.blocks.map { it.startAddress })
        assertEquals(listOf(3, 4), result.blocks.map { it.endAddressExclusive })
        assertEquals(listOf(2, 1), result.blocks.map { it.instructionCount })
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


    @Test fun sequentialInstructionsStayInOneBlock() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 nop", "#0001 const/4 v0, #1", "#0002 return-void"))
        assertEquals(1, result.blocks.size)
        assertEquals(3, result.blocks.single().instructionCount)
    }

    @Test fun conditionalBranchKeepsFallThroughEdge() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 if-eqz v0, :0002", "#0001 nop", "#0002 return-void"))
        assertEquals(setOf(1, 2), result.blocks.first().successors.toSet())
    }

    @Test fun unconditionalJumpHasNoFallThroughEdge() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 goto :0002", "#0001 nop", "#0002 return-void"))
        assertEquals(listOf(2), result.blocks.first().successors)
    }

    @Test fun throwTerminatesBlock() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 throw v0", "#0001 return-void"))
        assertTrue(result.blocks.first().successors.isEmpty())
        assertEquals(setOf(0, 1), result.exitAddresses)
    }

    @Test fun recordsReturnAddressesAsExits() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 return-void"))
        assertEquals(setOf(0), result.exitAddresses)
    }

    @Test fun ignoresMalformedAddressRows() {
        val result = DexControlFlowAnalyzer.analyze(method("#zzzz nop", "#0001 return-void"))
        assertEquals(listOf(1), result.blocks.map { it.startAddress })
    }

    @Test fun deduplicatesRepeatedInstructionAddresses() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 nop", "#0000 return-void"))
        assertEquals(1, result.blocks.size)
        assertEquals(1, result.blocks.single().instructionCount)
    }

    @Test fun reportsBranchTargetsAcrossMethodsIndependently() {
        val first = DexControlFlowAnalyzer.analyze(method("#0000 goto :0004", "#0001 return-void"))
        val second = DexControlFlowAnalyzer.analyze(method("#0000 return-void"))
        assertEquals(setOf(4), first.invalidTargets)
        assertTrue(second.invalidTargets.isEmpty())
    }

    @Test fun emptySuccessorListIsStableForTerminalInstruction() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 return-void", "#0001 nop"))
        assertTrue(result.blocks.first().successors.isEmpty())
    }

    @Test fun switchLikeInstructionCreatesFallThroughBlock() {
        val result = DexControlFlowAnalyzer.analyze(method("#0000 packed-switch v0, :0003", "#0003 return-void"))
        assertEquals(listOf(0, 3), result.blocks.map { it.startAddress })
    }

    private fun method(vararg lines: String) = DisassembledMethod("LExample;->run()V", 2, 1, 1, lines.toList())
}
