# DroidForge — статус команды

## Последнее обновление
2026-12-02 — PR #10 синхронизирован с актуальным base developer-1-apk-picker (содержит PR #11); UI переведён на inspectSafely, интегрирован полный отчёт Inspector.

## Разработчик №1 — ведущий
- Задачи: DF-001 / DF-004.
- Статус: IN_PROGRESS.
- Результат: согласованы API 28+, JDK 17, модули `:app` и `:core-model`, общие OperationId/Progress/LogEvent; создан Compose entry point.
- Блокеры: итоговая интеграция и выпуск общей сборки.

## Разработчик №2 — UI/UX
- Задачи: DF-002 / DF-005.
- Статус: IN_PROGRESS — PR #10, ветка `developer-2-ui`, base: `developer-1-apk-picker`.
- Реализовано: русскоязычный Compose/Material 3 UI, выбор APK, отдельные вкладки результатов для разрешений, Activities, Services, Receivers, Providers и DEX; история и журнал.
- Интеграция: `:app` зависит от `:apk-inspector` и `:core-model`; `ApkAnalyzer` вызывает `ApkInspector.inspectSafely(uri)` на IO dispatcher, UI обрабатывает Success/Failure. Namespace и applicationId — `com.droidforge.app`; launcher Activity — `ru.droidforge.MainActivity`.
- В актуальную hardened-версию Inspector добавлены application label, SHA-256 (в ходе bounded copy) и native library inventory; исходные ZIP limits, typed errors, cancellation, progress и provider read/write metadata сохранены.
- Аудит 2026-12-02: исправлены обработка отмены/ошибок и отображение этапов анализа, стабильные ключи больших списков, горизонтальная прокрутка фильтров журнала и сброс вкладки нового отчёта; добавлены unit-тесты сводных показателей.
- Проверка устройства: пользователь подтвердил базовый сценарий на Tecno Pova 6 Pro (установка, запуск, выбор APK, анализ, отображение результата).
- Синхронизация: merge commit `eca013050c72e7b7d8b3b68d62e65ade08bc49a6`; PR #10 теперь основан на `developer-1-apk-picker`, сравнение показывает 0 commits behind.
- Тесты: добавлены тесты application label fallback и native library inventory; 19 тестов Inspector из PR #11 сохранены.
- CI: workflow теперь запускает полный набор app/Inspector unit tests и debug builds и публикует APK/AAR. Ожидается результат для последнего HEAD. Подробности — reports/DEVELOPER-2-UI.md.

## Разработчик №3 — APK-инструменты
- Задачи: DF-003 / DF-006.
- Статус: IMPLEMENTATION SUBMITTED — PR #11, ветка `developer-3-apk-tools`.
- Реализовано: безопасная ZIP-инвентаризация, multidex, binary Manifest через PackageManager, package/version/SDK/permissions/components, типизированные ошибки, отмена и прогресс; добавлены app label, SHA-256 и inventory нативных библиотек для UI.
- Проверки: исходные тесты APK Inspector и сборка AAR ранее прошли в Actions run 46600891620; текущая интегрированная проверка выполняется PR #10.

## Правила статусов
Исследование/предложение не равно реализации. Не отмечать задачу DONE без кода, тестов и проверяемого результата.
