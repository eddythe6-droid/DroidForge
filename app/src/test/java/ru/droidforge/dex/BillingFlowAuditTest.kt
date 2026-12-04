package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingFlowAuditTest {
    private fun summary(strings: List<String>) = DexSummary(
        version = "039", fileSize = 112, checksum = 0, signatureSha1 = "",
        stringCount = strings.size.toLong(), typeCount = 0, protoCount = 0,
        fieldCount = 0, methodCount = 0, classCount = 0, dataSize = 0,
        dataOffset = 0, linkSize = 0, linkOffset = 0, mapOffset = 0,
        endianTag = 0x12345678, checksumValid = true, signatureValid = true,
        strings = strings, classes = emptyList(), methods = emptyList(),
        fields = emptyList(), warnings = emptyList()
    )

    @Test fun findsBillingClientPurchaseAndAcknowledgementMarkers() {
        val report = BillingFlowAudit.analyze(summary(listOf(
            "com.android.billingclient.api.BillingClient",
            "launchBillingFlow",
            "acknowledgePurchase",
            "getPurchaseToken",
            "queryPurchasesAsync"
        )))
        assertTrue(report.billingSdkDetected)
        assertEquals(BillingFlowSignal.Status.FOUND, report.signals.first { it.id == "purchase-acknowledgement" }.status)
        assertEquals(BillingFlowSignal.Status.FOUND, report.signals.first { it.id == "purchase-token" }.status)
        assertEquals(BillingFlowSignal.Status.FOUND, report.signals.first { it.id == "purchase-state" }.status)
    }

    @Test fun serverVerificationIsInconclusiveWhenNotVisibleInClient() {
        val report = BillingFlowAudit.analyze(summary(listOf("BillingClient")))
        val server = report.signals.first { it.id == "server-verification" }
        assertEquals(BillingFlowSignal.Status.INCONCLUSIVE, server.status)
        assertTrue(server.explanation.contains("вне APK"))
    }

    @Test fun noBillingMarkersDoesNotClaimAnExploit() {
        val report = BillingFlowAudit.analyze(summary(listOf("com.example.MainActivity", "hello")))
        assertFalse(report.billingSdkDetected)
        assertEquals(BillingFlowSignal.Status.NOT_FOUND_IN_CLIENT, report.signals.first { it.id == "purchase-token" }.status)
        assertTrue(report.signals.all { it.recommendation.isNotBlank() })
    }

    @Test fun obfuscatedOrDamagedEntriesAreNotTreatedAsEvidence() {
        val report = BillingFlowAudit.analyze(summary(listOf("<повреждённая строка #1>", "a".repeat(3000))))
        assertTrue(report.signals.all { it.evidence.isEmpty() })
    }
}
