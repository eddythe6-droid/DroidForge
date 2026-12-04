package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import com.droidforge.security.core.FindingSeverity
import com.droidforge.security.core.SecurityAnalyzer
import com.droidforge.security.core.SecurityEvidence
import com.droidforge.security.core.SecurityFinding
import com.droidforge.security.core.SecurityReport
import com.droidforge.security.core.SecurityReportBuilder

/**
 * Conservative advertising SDK inventory based on explicit manifest component and
 * native-library signatures. A match indicates SDK presence, not that an ad was shown.
 */
object AdvertisingSdkAnalyzer : SecurityAnalyzer<ApkInspectionReport> {
    override val id: String = "advertising-sdk-inventory"
    override val displayName: String = "Инвентаризация рекламных SDK"
    override val supportedCategories: Set<FindingCategory> = setOf(FindingCategory.ADVERTISING)

    private data class Signature(val name: String, val componentPrefixes: List<String>, val libraryTokens: List<String>)

    private val signatures = listOf(
        Signature("Google Mobile Ads", listOf("com.google.android.gms.ads.", "com.google.ads."), listOf("gma", "googlemobileads")),
        Signature("Meta Audience Network", listOf("com.facebook.ads."), listOf("facebookaudience", "audiencenetwork")),
        Signature("AppLovin", listOf("com.applovin."), listOf("applovin")),
        Signature("Unity Ads", listOf("com.unity3d.services.ads."), listOf("unityads")),
        Signature("ironSource", listOf("com.ironsource."), listOf("ironsource")),
        Signature("Vungle", listOf("com.vungle."), listOf("vungle")),
        Signature("Chartboost", listOf("com.chartboost."), listOf("chartboost")),
        Signature("Pangle", listOf("com.bytedance.sdk.openadsdk."), listOf("pangle", "bytedance")),
        Signature("Mintegral", listOf("com.mbridge.msdk."), listOf("mbridge", "mintegral")),
        Signature("AdColony", listOf("com.adcolony."), listOf("adcolony"))
    )

    override fun analyze(target: ApkInspectionReport): List<SecurityFinding> = buildList {
        val components = target.components.map { it.name.removePrefix(".") }
        val libraries = target.nativeLibraries.map { it.substringAfterLast('/').lowercase() }

        signatures.forEach { signature ->
            val component = components.firstOrNull { name ->
                signature.componentPrefixes.any { prefix -> name.startsWith(prefix) }
            }
            val library = libraries.firstOrNull { name ->
                signature.libraryTokens.any { token -> name.contains(token) }
            }
            if (component != null || library != null) {
                val evidence = buildList {
                    component?.let { add(SecurityEvidence("AndroidManifest.xml component", it, it)) }
                    library?.let { add(SecurityEvidence("APK native library", library, "lib/$library")) }
                }
                add(SecurityFinding(
                    id = "ad-sdk:${signature.name.lowercase().replace(' ', '-')}",
                    category = FindingCategory.ADVERTISING,
                    severity = FindingSeverity.INFO,
                    confidence = if (component != null) FindingConfidence.HIGH else FindingConfidence.MEDIUM,
                    title = "Обнаружен рекламный SDK: ${signature.name}",
                    description = "Найдена характерная запись SDK. Это подтверждает присутствие компонента/библиотеки, но не доказывает фактический показ рекламы или возможность её отключения.",
                    evidence = evidence,
                    recommendation = "Проверьте места инициализации SDK, конфигурацию ad unit и callbacks. Для собственного приложения управляйте рекламой через исходный код и release-конфигурацию, затем пересоберите и протестируйте APK.",
                    analyzerId = id
                ))
            }
        }

        if ("com.google.android.gms.permission.AD_ID" in target.requestedPermissions &&
            none { it.id == "ad-sdk:google-mobile-ads" }
        ) {
            add(SecurityFinding(
                id = "ad-id-permission",
                category = FindingCategory.ADVERTISING,
                severity = FindingSeverity.INFO,
                confidence = FindingConfidence.LOW,
                title = "Объявлено разрешение Advertising ID",
                description = "Разрешение AD_ID используется рекламной аналитикой и атрибуцией, но само по себе не доказывает наличие конкретного рекламного SDK.",
                evidence = listOf(SecurityEvidence("AndroidManifest.xml permission", "com.google.android.gms.permission.AD_ID")),
                recommendation = "Проверьте зависимости и фактическое использование Advertising ID. Удаляйте разрешение только если оно не требуется используемыми SDK.",
                analyzerId = id
            ))
        }
    }.sortedBy { it.title }

    fun buildReport(target: ApkInspectionReport): SecurityReport =
        SecurityReportBuilder.build(target.packageName, listOf(id), analyze(target))
}
