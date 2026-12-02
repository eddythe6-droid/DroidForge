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

    @Test fun detectsAdditionalPrivacyAndDeviceControlIndicators() {
        val report = DexAuditAnalyzer.analyze(summary(listOf(
            "android.telephony.SmsManager", "android.provider.ContactsContract",
            "android.location.LocationManager", "android.hardware.camera2.CameraManager",
            "android.content.ClipboardManager", "android.net.VpnService",
            "android.app.admin.DevicePolicyManager", "android.service.notification.NotificationListenerService"
        )))
        val categories = report.findings.map { it.category }.toSet()
        assertTrue(categories.contains("SMS и звонки"))
        assertTrue(categories.contains("Контакты"))
        assertTrue(categories.contains("Геолокация"))
        assertTrue(categories.contains("Камера и микрофон"))
        assertTrue(categories.contains("Буфер обмена"))
        assertTrue(categories.contains("VPN и прокси"))
        assertTrue(categories.contains("Администратор устройства"))
        assertTrue(categories.contains("Уведомления"))
    }

    @Test fun jsonEscapesControlCharactersAndQuotes() {
        val report = DexAuditAnalyzer.analyze(summary(listOf("Class.forName")))
        val json = report.copy(findings = listOf(
            DexFinding("test", "low", "quote \" slash \\ tab\t", "line\nbreak", "ok")
        )).toJson()
        assertTrue(json.contains("\\\""))
        assertTrue(json.contains("\\\\"))
        assertTrue(json.contains("\\n"))
        assertTrue(json.startsWith("{"))
        assertTrue(json.trimEnd().endsWith("}"))
    }

    @Test fun emptyInputProducesCleanReport() {
        val report = DexAuditAnalyzer.analyze(summary(emptyList()))
        assertTrue(report.findings.isEmpty())
        assertEquals(0, report.stringCount)
        assertTrue(report.toText().contains("heuristic static indicators", ignoreCase = true))
        assertTrue(report.toJson().contains("\"findings\""))
    }
}
