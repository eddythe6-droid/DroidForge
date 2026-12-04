package ru.droidforge.dex

import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import com.droidforge.security.core.FindingSeverity
import com.droidforge.security.core.SecurityAnalyzer
import com.droidforge.security.core.SecurityEvidence
import com.droidforge.security.core.SecurityFinding
import com.droidforge.security.core.SecurityReport
import com.droidforge.security.core.SecurityReportBuilder

/** Normalizes heuristic DEX triage; an identifier is not proof of runtime behavior. */
object DexSecurityAnalyzer : SecurityAnalyzer<DexSummary> {
    override val id = "dex-static"
    override val displayName = "Эвристический анализ DEX"
    override val supportedCategories = setOf(
        FindingCategory.DEX, FindingCategory.NETWORK, FindingCategory.STORAGE,
        FindingCategory.RUNTIME, FindingCategory.PERMISSIONS, FindingCategory.SECRETS
    )

    override fun analyze(target: DexSummary): List<SecurityFinding> =
        DexAuditAnalyzer.analyze(target).findings.map { finding ->
            SecurityFinding(
                id = "dex:${finding.category}:${finding.title}",
                category = categoryFor(finding.category),
                severity = severityFor(finding.severity),
                confidence = FindingConfidence.LOW,
                title = finding.title,
                description = "Эвристический индикатор в таблицах DEX. Наличие ссылки не доказывает фактическое выполнение или уязвимость.",
                evidence = listOf(SecurityEvidence("DEX identifier/string tables", finding.evidence)),
                recommendation = finding.recommendation,
                analyzerId = id
            )
        }

    fun buildReport(targetName: String, target: DexSummary): SecurityReport =
        SecurityReportBuilder.build(targetName, listOf(id), analyze(target))

    private fun severityFor(value: String): FindingSeverity = when (value) {
        "Высокий" -> FindingSeverity.HIGH
        "Средний" -> FindingSeverity.MEDIUM
        else -> FindingSeverity.INFO
    }

    private fun categoryFor(value: String): FindingCategory = when (value) {
        "Сеть" -> FindingCategory.NETWORK
        "Хранение данных" -> FindingCategory.STORAGE
        "SMS и звонки", "Контакты", "Геолокация", "Камера и микрофон", "Буфер обмена" ->
            FindingCategory.PERMISSIONS
        "Удалённое управление", "Динамическая загрузка", "Рефлексия", "Отладка",
        "Accessibility", "Администратор устройства" -> FindingCategory.RUNTIME
        "Криптография" -> FindingCategory.SECRETS
        else -> FindingCategory.DEX
    }
}
