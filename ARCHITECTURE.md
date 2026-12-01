# DroidForge — архитектура и согласованные контракты

## Целевая схема
- `app`: Android entry point, Compose UI, навигация и lifecycle.
- `core-model`: платформенно-нейтральные модели операций, прогресса и событий.
- `apk-inspector`: безопасное чтение APK, Manifest, DEX inventory и статические проверки (следующий этап).
- `apk-tooling`: адаптеры декомпиляции/сборки после проверки Android-совместимости (следующий этап).
- `security-audit`: статические правила и формат находок (следующий этап).
- `data`: история операций, настройки и локальные отчёты (следующий этап).
- `logging`: публикация, ограниченное хранение и экспорт событий (следующий этап; UI не владеет retention).

## Реализованная основа
Текущий Gradle-проект содержит `:app`, `:core-model` и `:apk-inspector`. Модуль `:apk-inspector` реализует ограниченное чтение ZIP-контейнера, inventory DEX и чтение бинарного Manifest через Android PackageManager; UI пока не переподключён к новому API. Минимальная версия Android — API 28; compile/target SDK — 35; JDK — 17.

## Канонические общие модели
Пакет `com.droidforge.core`:
- `OperationId` — общий идентификатор операции.
- `OperationStage` — QUEUED, VALIDATING, INSPECTING, COMPLETED, FAILED, CANCELLED.
- `OperationProgress` — этап, необязательные completed/total и сообщение.
- `LogLevel` — DEBUG, INFO, WARN, ERROR.
- `LogEvent` — id, timestamp, level, tag, message, optional OperationId, безопасные details и throwableSummary.

Модели не зависят от Compose. Запрещено записывать секреты подписи, токены и полное содержимое APK в события.

## UI-контракт (согласованная первая версия)
Стабильные route IDs: dashboard, installed-apps, apk-analyzer, apk-modifier, security, terminal, history, settings. Компактные экраны используют нижнюю навигацию; широкие — rail. ViewModel владеют состоянием экранов; UI отображает состояние и отправляет intents. APK передаётся между экранами по URI/document ID, не byte array. Для доступа к файлам предпочтителен SAF.

Domain-facing API должны использовать `OperationId`, `OperationProgress` и общие модели. Предложенные интерфейсы ApkDocumentPicker, OperationLauncher, OperationRepository и LogEventSource принимаются как направление, но будут добавлены после согласования конкретной реализации и тестов.

## Контракт APK inspection
Следовать гибридной стратегии из DF-003: собственный ограниченный ZIP/Manifest/DEX inventory reader; Smali/dexlib2 — первый кандидат для runtime-spike; JADX core — экспериментальный адаптер; Apktool/aapt не входит в обязательный runtime первой версии до подтверждения совместимости. Не заявлять доступность инструмента без smoke test на Android API 28+.

## Длительные операции и безопасность
Операции выполняются вне main thread, сообщают прогресс и структурированные события, поддерживают отмену где возможно, возвращают типизированный результат/ошибку. Исходный APK неизменен; модификации только в рабочей копии. Для недоверенных архивов обязательны лимиты записей/распакованного размера/коэффициента сжатия, защита от path traversal, безопасный XML и очистка временных файлов.

## Открытые решения
- Интеграция `ApkInspector` в экран анализа APK через ViewModel/domain API.
- OperationRepository/LogEventSource persistence и retention.
- Практические runtime-проверки Smali/dexlib2, JADX core и Apktool.
- Формат отчёта аудита и правила безопасности.
