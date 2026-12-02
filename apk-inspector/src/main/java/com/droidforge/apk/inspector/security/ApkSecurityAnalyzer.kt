package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType

enum class FindingSeverity { HIGH, MEDIUM, LOW, INFO }

data class SecurityFinding(
    val id: String,
    val severity: FindingSeverity,
    val title: String,
    val description: String,
    val evidence: String,
    val recommendation: String
)

/**
 * Conservative, evidence-based static checks over manifest metadata.
 * Findings are indicators for manual review, not proof of exploitability.
 */
object ApkSecurityAnalyzer {
    private val sensitivePermissions = mapOf(
        "READ_SMS" to "Доступ к входящим SMS",
        "RECEIVE_SMS" to "Получение SMS",
        "SEND_SMS" to "Отправка SMS",
        "READ_CALL_LOG" to "Чтение журнала вызовов",
        "WRITE_CALL_LOG" to "Изменение журнала вызовов",
        "READ_CONTACTS" to "Чтение контактов",
        "WRITE_CONTACTS" to "Изменение контактов",
        "RECORD_AUDIO" to "Запись аудио",
        "CAMERA" to "Доступ к камере",
        "ACCESS_FINE_LOCATION" to "Точное местоположение",
        "ACCESS_BACKGROUND_LOCATION" to "Местоположение в фоне",
        "READ_EXTERNAL_STORAGE" to "Чтение общего хранилища",
        "WRITE_EXTERNAL_STORAGE" to "Запись в общее хранилище",
        "REQUEST_INSTALL_PACKAGES" to "Запрос установки APK"
    )

    fun analyze(report: ApkInspectionReport): List<SecurityFinding> = buildList {
        report.requestedPermissions.forEach { permission ->
            val shortName = permission.substringAfterLast('.').uppercase()
            sensitivePermissions[shortName]?.let { label ->
                add(SecurityFinding(
                    id = "permission:$permission",
                    severity = if (shortName in setOf("SEND_SMS", "READ_SMS", "RECEIVE_SMS", "WRITE_CALL_LOG")) FindingSeverity.HIGH else FindingSeverity.MEDIUM,
                    title = label,
                    description = "Приложение объявляет чувствительное разрешение. Само объявление не доказывает, что функция используется.",
                    evidence = permission,
                    recommendation = "Проверьте, нужна ли эта возможность приложению, и выдавайте разрешение только при необходимости."
                ))
            }
        }
        report.components.filter {
            it.type != ComponentType.PROVIDER && it.exported && it.enabled && it.permission.isNullOrBlank()
        }.forEach { component ->
            add(SecurityFinding(
                id = "exported:${component.type}:${component.name}",
                severity = FindingSeverity.MEDIUM,
                title = "Экспортируемый компонент без общей защиты",
                description = "Компонент доступен другим приложениям; отдельные ограничения доступа могут отсутствовать.",
                evidence = "${component.type}: ${component.name}",
                recommendation = "Проверьте intent-фильтры и назначьте android:permission, если внешний доступ не требуется."
            ))
        }

        // A provider-level android:permission protects both read and write.
        // Without it, each operation needs its own readPermission/writePermission.
        report.components.filter { component ->
            component.type == ComponentType.PROVIDER &&
                component.exported &&
                component.enabled &&
                component.permission.isNullOrBlank() &&
                (component.readPermission.isNullOrBlank() || component.writePermission.isNullOrBlank())
        }.forEach { component ->
            add(SecurityFinding(
                id = "provider:${component.name}",
                severity = FindingSeverity.HIGH,
                title = "Открытый Content Provider",
                description = "Экспортируемый провайдер не защищает чтение и/или запись разрешениями.",
                evidence = component.name,
                recommendation = "Ограничьте доступ через android:permission либо отдельно через readPermission/writePermission, или отключите экспорт."
            ))
        }
        if (report.debuggable) add(SecurityFinding(
            id = "application:debuggable",
            severity = FindingSeverity.MEDIUM,
            title = "Приложение собрано в режиме отладки",
            description = "Флаг debuggable включён в метаданных приложения.",
            evidence = "android:debuggable=true",
            recommendation = "Отключите debuggable в release-сборке."
        ))
        if (report.usesCleartextTraffic == true) add(SecurityFinding(
            id = "application:cleartext",
            severity = FindingSeverity.MEDIUM,
            title = "Разрешён незашифрованный сетевой трафик",
            description = "Манифест приложения разрешает cleartext-трафик.",
            evidence = "usesCleartextTraffic=true",
            recommendation = "Используйте HTTPS и отключите cleartext, если он не требуется."
        ))
        if (report.allowBackup == true) add(SecurityFinding(
            id = "application:backup",
            severity = FindingSeverity.LOW,
            title = "Разрешено резервное копирование данных",
            description = "Флаг allowBackup включён; фактическое поведение зависит от Android и backup rules.",
            evidence = "allowBackup=true",
            recommendation = "Проверьте правила резервного копирования и исключите чувствительные данные."
        ))
        if (report.targetSdkVersion in 1..27) {
            add(SecurityFinding(
                id = "target-sdk",
                severity = FindingSeverity.MEDIUM,
                title = "Устаревший целевой Android API",
                description = "Target SDK ниже 28; приложение может не использовать современные ограничения платформы.",
                evidence = "targetSdkVersion=${report.targetSdkVersion}",
                recommendation = "Обновите targetSdkVersion и протестируйте совместимость с актуальными версиями Android."
            ))
        }
        if (isEmpty()) add(SecurityFinding(
            id = "no-findings",
            severity = FindingSeverity.INFO,
            title = "Проверенные признаки не обнаружены",
            description = "В рамках доступных статических проверок замечаний нет. Это не гарантирует безопасность APK.",
            evidence = "Проверены разрешения, экспорт компонентов и target SDK.",
            recommendation = "Для более глубокой оценки изучите код, сетевое поведение и подпись приложения."
        ))
    }.distinctBy { it.id }.sortedWith(compareBy<SecurityFinding>({ it.severity.ordinal }, { it.title }))
}
