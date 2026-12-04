package ru.droidforge.dex

/**
 * Read-only purchase-flow triage from DEX identifier/string tables.
 *
 * This deliberately does not emulate, forge, alter or replay purchases. A missing client-side
 * marker is inconclusive because validation may be implemented in a backend or obfuscated.
 */
data class BillingFlowSignal(
    val id: String,
    val title: String,
    val status: Status,
    val evidence: List<String>,
    val explanation: String,
    val recommendation: String
) {
    enum class Status { FOUND, NOT_FOUND_IN_CLIENT, INCONCLUSIVE }
}

data class BillingFlowAuditReport(val signals: List<BillingFlowSignal>) {
    val billingSdkDetected: Boolean
        get() = signals.any { it.id == "billing-sdk" && it.status == BillingFlowSignal.Status.FOUND }

    val requiresManualReview: Boolean
        get() = signals.any { it.status != BillingFlowSignal.Status.FOUND }

    fun toDisplayRows(): List<String> = signals.map { signal ->
        val state = when (signal.status) {
            BillingFlowSignal.Status.FOUND -> "НАЙДЕНО"
            BillingFlowSignal.Status.NOT_FOUND_IN_CLIENT -> "НЕ НАЙДЕНО В DEX"
            BillingFlowSignal.Status.INCONCLUSIVE -> "НЕОПРЕДЕЛЁННО"
        }
        "$state • ${signal.title}: ${signal.explanation} " +
            if (signal.evidence.isEmpty()) "" else "Признаки: ${signal.evidence.joinToString()}"
    }
}

object BillingFlowAudit {
    private data class Rule(
        val id: String,
        val title: String,
        val tokens: List<String>,
        val recommendation: String
    )

    private val corpusRules = listOf(
        Rule(
            "billing-sdk", "Google Play Billing API",
            listOf("com.android.billingclient", "BillingClient", "launchBillingFlow"),
            "Убедитесь, что приложение использует актуальный Billing Library и обрабатывает все состояния покупки."
        ),
        Rule(
            "purchase-acknowledgement", "Подтверждение покупки",
            listOf("acknowledgePurchase", "AcknowledgePurchaseParams", "isAcknowledged"),
            "Проверьте подтверждение покупки в установленный Google Play срок; повторная обработка должна быть идемпотентной."
        ),
        Rule(
            "purchase-token", "Обработка purchase token",
            listOf("getPurchaseToken", "purchaseToken", "Purchase$"),
            "Передавайте purchase token на доверенный backend по защищённому каналу и не записывайте его в открытые логи."
        ),
        Rule(
            "purchase-state", "Проверка состояния покупки",
            listOf("getPurchaseState", "PURCHASED", "PENDING", "queryPurchasesAsync"),
            "Выдавайте entitlement только после проверки подтверждённого состояния; PENDING не означает оплаченную покупку."
        ),
        Rule(
            "server-verification", "Признаки серверной проверки",
            listOf("purchases.products.get", "purchases.subscriptionsv2.get", "verifyPurchase", "verify_purchase"),
            "Проверьте backend: верификация токена через Google Play Developer API, package/product binding, срок подписки, отмену и повторное использование токена."
        )
    )

    fun analyze(summary: DexSummary): BillingFlowAuditReport {
        val corpus = (summary.strings + summary.classes + summary.methods + summary.fields)
            .asSequence()
            .filter { it.length <= 2048 && !it.startsWith("<повреждённая") }
            .distinct()
            .toList()

        val signals = corpusRules.map { rule ->
            val matches = corpus.filter { value ->
                rule.tokens.any { token -> value.contains(token, ignoreCase = true) }
            }.distinct().take(8)
            val status = when {
                matches.isNotEmpty() -> BillingFlowSignal.Status.FOUND
                rule.id == "server-verification" -> BillingFlowSignal.Status.INCONCLUSIVE
                else -> BillingFlowSignal.Status.NOT_FOUND_IN_CLIENT
            }
            val explanation = when (status) {
                BillingFlowSignal.Status.FOUND -> "Обнаружены статические признаки; это не доказывает корректность реализации."
                BillingFlowSignal.Status.NOT_FOUND_IN_CLIENT -> "В доступных DEX-таблицах маркеры не обнаружены; возможны обфускация или другой путь реализации."
                BillingFlowSignal.Status.INCONCLUSIVE -> "Серверная проверка может находиться вне APK; по клиентскому DEX её наличие установить нельзя."
            }
            BillingFlowSignal(rule.id, rule.title, status, matches, explanation, rule.recommendation)
        }

        return BillingFlowAuditReport(signals)
    }
}
