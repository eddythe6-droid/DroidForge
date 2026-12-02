package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexOpcodeAnalyzerTest {
    @Test fun countsInstructionFamiliesAndPerMethodMetrics() {
        val method = DisassembledMethod("demo.Sample#run()V", 4, 1, 2, listOf(
            "    #0000 const/4 0x0001",
            "    #0001 invoke-static 0x0001 0x0002",
            "    #0004 if-eqz 0x0000 0x0003",
            "    #0007 return-void "
        ))
        val metrics = DexOpcodeAnalyzer.analyze(listOf(method))
        assertEquals(4, metrics.totalInstructions)
        assertEquals(1, metrics.invokeInstructions)
        assertEquals(1, metrics.branchInstructions)
        assertEquals(1, metrics.constantInstructions)
        assertEquals(1, metrics.returnInstructions)
        assertEquals(4, DexMethodAnalyzer.summarize(listOf(method)).single().instructionCount)
    }

    @Test fun emptyInputHasZeroMetrics() {
        val metrics = DexOpcodeAnalyzer.analyze(emptyList())
        assertEquals(0, metrics.totalInstructions)
        assertTrue(metrics.opcodeCounts.isEmpty())
    }
}