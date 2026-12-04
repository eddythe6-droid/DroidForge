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
 * Finds billing/purchase SDK declarations in manifest metadata.
 * Presence is inventory evidence only; it is not proof of a vulnerable purchase flow.
 */
object BillingSdkAnalyzer : SecurityAnalyzer<ApkInspectionReport> {
    override val id: String = "billing-sdk-inventory"
    override val displayName: String = "Инвентаризация платёжных SDK"
    override val supportedCategories: Set<FindingCategory> = setOf(FindingCategory.BILLING)

    private data class Signature(val name: String, val componentPrefixes: List<String>)

    private val signatures = listOf(
        Signature("Google Play Billing", listOf("com.android.billingclient.api.")),
        Signature("RevenueCat", listOf("com.revenuecat.purchases.")),
        Signature("Adapty", listOf("io.adapty.")),
        Signature("Qonversion", listOf("com.qonversion.")),
        Signature("Stripe Android", listOf("com.stripe.android."))
    )

    override fun analyze(target: ApkInspectionReport): List<SecurityFinding> = buildList {
        val componentNames = target.components.map { it.name }
        signatures.forEach { signature ->
            val component = componentNames.firstOrNull { name ->
                signature.componentPrefixes.any(name::startsWith)
            }
            if (component != null) {
                add(SecurityFinding(
                    id = "billing-sdk:${signature.name.lowercase().replace(' ', '-')}",
                    category = FindingCategory.BILLING,
                    severity = FindingSeverity.INFO,
                    confidence = FindingConfidence.HIGH,
                    title = "Обнаружен платёжный SDK: ${signature.name}",
                    description = "В манифесте объявлен характерный компонент SDK. Это подтверждает наличие интеграции, но не показывает, как проверяется подлинность покупки.",
                    evidence = listOf(SecurityEvidence("AndroidManifest.xml component", component, component)),
                    recommendation = "Проверьте серверную верификацию purchase token/подписки, package name, product ID, состояние и срок действия. Не выдавайте entitlement только по локальному флагу или callback клиента.",
                    analyzerId = id
                ))
            }
        }

        if ("com.android.vending.BILLING" in target.requestedPermissions &&
            none { it.id == "billing-sdk:google-play-billing" }
        ) {
            add(SecurityFinding(
                id = "billing-permission",
                category = FindingCategory.BILLING,
                severity = FindingSeverity.INFO,
                confidence = FindingConfidence.MEDIUM,
                title = "Объявлено разрешение Google Play Billing",
                description = "Разрешение com.android.vending.BILLING указывает на вероятную интеграцию Google Play Billing, но не доказывает наличие уязвимости.",
                evidence = listOf(SecurityEvidence("AndroidManifest.xml permission", "com.android.vending.BILLING")),
                recommendation = "Проверьте полный purchase flow и серверную верификацию. Клиентское приложение не должно самостоятельно быть источником истины о платеже.",
                analyzerId = id
            ))
        }
    }.sortedBy { it.title }

    fun buildReport(target: ApkInspectionReport): SecurityReport =
        SecurityReportBuilder.build(target.packageName, listOf(id), analyze(target))
}
