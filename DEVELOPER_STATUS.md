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
- Статус: IMPLEMENTATION SUBMITTED — ветка `developer-3-apk-tools`.
- Результат: добавлен модуль `:apk-inspector`: потоковое копирование URI с лимитом размера, безопасная ZIP-инвентаризация, multidex, binary Manifest через PackageManager, package/version/SDK/permissions/components, интерфейсы адаптеров JADX/Apktool/Smali.
- Тесты: GitHub Actions run 46600891620 — APK inspector unit tests PASSED, Android library assembleDebug PASSED; AAR artifact опубликован (apk-inspector-debug-aar). В полном app job run 46600496787 найден отдельный блокер базовой ветки: MainActivity.kt:199 Missing return statement; этот файл не изменялся.
- Ограничения: MainActivity не изменялась; подключение экрана к API и runtime-spike внешних декомпиляторов остаются отдельными этапами.

## Правила статусов
Исследование/предложение не равно реализации. Не отмечать задачу DONE без кода, тестов и проверяемого результата.
