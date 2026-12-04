package ru.droidforge.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvertisingSdkAuditTest {
    private fun summary(strings: List<String>) = DexSummary(
        version = "039", fileSize = 112, checksum = 0, signatureSha1 = "",
        stringCount = strings.size.toLong(), typeCount = 0, protoCount = 0,
        fieldCount = 0, methodCount = 0, classCount = 0, dataSize = 0,
        dataOffset = 0, linkSize = 0, linkOffset = 0, mapOffset = 0,
        endianTag = 0x12345678, checksumValid = true, signatureValid = true,
        strings = strings, classes = emptyList(), methods = emptyList(),
        fields = emptyList(), warnings = emptyList()
    )

    @Test fun detectsKnownAdvertisingSdkNamespaces() {
        val matches = AdvertisingSdkAudit.analyze(summary(listOf(
            "Lcom/google/android/gms/ads/AdView;",
            "com.applovin.sdk.AppLovinSdk",
            "com.facebook.ads.AdView"
        )))
        assertEquals(3, matches.size)
        assertTrue(matches.any { it.sdkName == "Google Mobile Ads" })
        assertTrue(matches.any { it.sdkName == "AppLovin" })
        assertTrue(matches.any { it.sdkName == "Meta Audience Network" })
    }

    @Test fun noMatchesProducesCautiousNotFoundMessage() {
        val rows = AdvertisingSdkAudit.toDisplayRows(summary(listOf("com.example.MainActivity")))
        assertEquals(1, rows.size)
        assertTrue(rows.single().contains("не доказывает отсутствие рекламы"))
    }

    @Test fun damagedOrOversizedEntriesAreIgnored() {
        val matches = AdvertisingSdkAudit.analyze(summary(listOf(
            "<повреждённая строка #1>",
            "x".repeat(3000),
            "com.unity3d.services.ads.UnityAds"
        )))
        assertEquals(1, matches.size)
        assertEquals("Unity Ads", matches.single().sdkName)
    }
}
