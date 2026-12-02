package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexAuditAnalyzerTest {
    private fun summary(strings: List<String>) = DexSummary(
        version = "039", fileSize = 112, checksum = 0, signatureSha1 = "",
        stringCount = strings.size.toLong(), typeCount = 0, protoCount = 0,
        fieldCount = 0, methodCount = 0, classCount = 0, dataSize = 0,
        dataOffset = 0, linkSize = 0, linkOffset = 0, mapOffset = 0,
        endianTag = 0x12345678, checksumValid = true, signatureValid = true,
        strings = strings, classes = emptyList(), methods = emptyList(),
        fields = emptyList(), warnings = emptyList()
    )

    @Test fun detectsDynamicLoadingAndReflectionIndicators() {
        val report = DexAuditAnalyzer.analyze(summary(listOf(
            "dalvik.system.DexClassLoader", "java.lang.reflect.Method", "Class.forName"
        )))
        assertTrue(report.findings.any { it.category == "Динамическая загрузка" })
        assertTrue(report.findings.any { it.category == "Рефлексия" })
        assertTrue(report.dynamicLoadingIndicators.isNotEmpty())
        assertTrue(report.reflectionIndicators.isNotEmpty())
    }

    @Test fun detectsNetworkCryptoWebViewAndDebugIndicators() {
        val report = DexAuditAnalyzer.analyze(summary(listOf(
            "java.net.HttpURLConnection", "javax.crypto.Cipher", "android.webkit.WebView",
            "android.os.Debug.waitForDebugger"
        )))
        assertTrue(report.findings.any { it.category == "Сеть" })
        assertTrue(report.findings.any { it.category == "Криптография" })
        assertTrue(report.findings.any { it.category == "WebView" })
        assertTrue(report.findings.any { it.category == "Отладка" })
    }

    @Test fun emptyInputProducesCleanReport() {
        val report = DexAuditAnalyzer.analyze(summary(emptyList()))
        assertTrue(report.findings.isEmpty())
        assertEquals(0, report.stringCount)
        assertTrue(report.toText().contains("heuristic static indicators"))
        assertTrue(report.toJson().contains("\"findings\""))
    }
}
