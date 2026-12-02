# DroidForge — статус команды

## Последнее обновление
2026-12-01 — ведущий утвердил первую версию общих моделей и создал минимальный Android/Gradle-каркас в ветке `developer-1-foundation`. Проверка CI ожидается после push/PR.

## Разработчик №1 — ведущий
- Задачи: DF-001 / DF-004.
- Статус: IN_PROGRESS.
- Результат: согласованы API 28+, JDK 17, модули `:app` и `:core-model`, общие OperationId/Progress/LogEvent; создан Compose entry point.
- Тесты: ещё не запускались; Gradle wrapper пока не добавлен.
- Блокеры: проверка Gradle/AGP в GitHub Actions; последующее расширение APK inspector.

## Разработчик №2 — UI/UX
- Задачи: DF-002 / DF-005.
- Статус: PROPOSAL SUBMITTED — PR #5.
- Результат: представлены навигация, экранные обязанности, SAF, Flow-based logging, фильтры и экспорт. Основные route IDs и схема LogEvent приняты; окончательные интерфейсы/реализация UI остаются следующей задачей после интеграции.
- Тесты: Compose-тесты неприменимы до UI-реализации.

## Разработчик №3 — APK-инструменты
- Задачи: DF-003 / DF-006.
- Статус: AUDIT IN PROGRESS — PR #11, ветка `developer-3-apk-tools`.
- Результат аудита: ограничено потребление памяти при ZIP inventory (не сохраняются все имена, лимит длины/суммы имён); добавлен отдельный лимит бинарного Manifest 16 MiB; исправлено распознавание multidex > 9; provider read/write permissions вынесены в отчёт отдельно; нормализованы SDK defaults; отмена поддержана при ZIP scan; SAF/IO ошибки типизированы.
- UI contract: добавлен `inspectSafely(uri)`, возвращающий `ApkInspectionResult.Success(report)` или `Failure(error, message)`; UI не должен ловить ожидаемые ошибки вручную. Текущий `MainActivity` всё ещё использует legacy ZIP-only helper, поэтому фактическое переключение экрана на новый API остаётся отдельной интеграционной задачей; layout MainActivity не менялся.
- Тесты: 19 JVM/JUnit tests PASSED; APK inspector `testDebugUnitTest` и `assembleDebug` PASSED в GitHub Actions run 46815851640. В том же run общие Android unit tests и `assembleDebug` приложения также PASSED; опубликованы AAR `apk-inspector-debug-aar` (artifact 15573810823) и debug APK `droidforge-debug-apk` (artifact 15572198813). Robolectric удалён после проблем скачивания android-all в CI; преобразование Manifest выделено в чистый JVM mapper.
- Ограничения: реальная binary Manifest parsing на физическом Android 9 устройстве отдельно не инструментирована; JADX/Apktool/Smali engines пока не подключены.

## Правила статусов
Исследование/предложение не равно реализации. Не отмечать задачу DONE без кода, тестов и проверяемого результата.
