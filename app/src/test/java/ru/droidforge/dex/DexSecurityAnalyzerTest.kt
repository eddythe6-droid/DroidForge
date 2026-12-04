package ru.droidforge.dex

import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import com.droidforge.security.core.FindingSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexSecurityAnalyzerTest {
    private fun summary() = DexSummary(
        version = "039", fileSize = 112, checksum = 0, signatureSha1 = "",
        stringCount = 2, typeCount = 1, protoCount = 0, fieldCount = 0,
        methodCount = 1, classCount = 1, dataSize = 0, dataOffset = 0,
        linkSize = 0, linkOffset = 0, mapOffset = 0, endianTag = 0x12345678,
        checksumValid = true, signatureValid = true,
        strings = listOf("okhttp3.OkHttpClient", "java.net.Socket"),
        classes = listOf("Lsample/NetworkClient;"),
        methods = listOf("Lsample/NetworkClient;->connect()V"),
        fields = emptyList(), warnings = emptyList()
    )

    @Test fun findingsAreNormalizedAndExplicitlyHeuristic() {
        val network = DexSecurityAnalyzer.analyze(summary()).single { it.category == FindingCategory.NETWORK }
        assertEquals("dex-static", network.analyzerId)
        assertEquals(FindingSeverity.INFO, network.severity)
        assertEquals(FindingConfidence.LOW, network.confidence)
        assertEquals("DEX identifier/string tables", network.evidence.single().source)
        assertTrue(network.description.contains("не доказывает"))
    }

    @Test fun reportUsesStableAnalyzerAttribution() {
        val report = DexSecurityAnalyzer.buildReport("sample.apk", summary())
        assertEquals("sample.apk", report.targetName)
        assertEquals(listOf("dex-static"), report.analyzerIds)
        assertTrue(report.findings.all { it.analyzerId == "dex-static" })
    }

    @Test fun highRiskHeuristicIsNotPromotedToConfirmed() {
        val dynamic = summary().copy(strings = listOf("dalvik.system.DexClassLoader"))
        val finding = DexSecurityAnalyzer.analyze(dynamic).single()
        assertEquals(FindingSeverity.HIGH, finding.severity)
        assertEquals(FindingConfidence.LOW, finding.confidence)
    }
}
