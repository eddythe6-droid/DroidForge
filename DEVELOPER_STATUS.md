# DroidForge — статус команды

## Последнее обновление
2026-12-01 — UI разработчика №2 интегрирован с APK Inspector в stacked PR #10.

## Разработчик №1 — ведущий
- Задачи: DF-001 / DF-004.
- Статус: IN_PROGRESS.
- Результат: согласованы API 28+, JDK 17, модули `:app` и `:core-model`, общие OperationId/Progress/LogEvent; создан Compose entry point.
- Блокеры: итоговая интеграция и выпуск общей сборки.

## Разработчик №2 — UI/UX
- Задачи: DF-002 / DF-005.
- Статус: IN_PROGRESS — PR #10, ветка `developer-2-ui`, базовая ветка PR: `developer-3-apk-tools`.
- Реализовано: русскоязычный Compose/Material 3 UI, выбор APK, отдельные вкладки результатов для разрешений, Activities, Services, Receivers, Providers и DEX; история и журнал.
- Интеграция: `:app` зависит от `:apk-inspector` и `:core-model`; UI использует канонический ApkInspectionReport и общие LogEvent/LogLevel/OperationId. Namespace и applicationId — `com.droidforge.app`; Activity указана полным именем `ru.droidforge.MainActivity`.
- SHA-256 и application label добавлены в отчёт Inspector при потоковом чтении, без повторного копирования APK.
- Проверки: ожидается GitHub Actions для PR #10; физическое устройство Android 9+ пока не проверено.

## Разработчик №3 — APK-инструменты
- Задачи: DF-003 / DF-006.
- Статус: IMPLEMENTATION SUBMITTED — PR #11, ветка `developer-3-apk-tools`.
- Реализовано: безопасная ZIP-инвентаризация, multidex, binary Manifest через PackageManager, package/version/SDK/permissions/components, типизированные ошибки, отмена и прогресс; добавлены app label, SHA-256 и inventory нативных библиотек для UI.
- Проверки: исходные тесты APK Inspector и сборка AAR ранее прошли в Actions run 46600891620; текущая интегрированная проверка выполняется PR #10.

## Правила статусов
Исследование/предложение не равно реализации. Не отмечать задачу DONE без кода, тестов и проверяемого результата.
