# DroidForge — дорожная карта
Статусы: DONE — реализовано и проверено; IN_PROGRESS — код существует, требуется завершение/валидация; PLANNED — не начато.

## 0. Основа и интеграция — IN_PROGRESS
- [x] Kotlin/Compose проект, модули app/core-model/apk-inspector.
- [x] Единая рабочая ветка main и CI для main.
- [ ] Подтвердить полный CI после текущих изменений.
- [ ] Очистить устаревшие ветки после проверки интеграции.

## 1. APK inspection — IN_PROGRESS
- [x] SAF picker, bounded copy, SHA-256.
- [x] ZIP limits, защита путей, проверка дубликатов и compression ratio.
- [x] Manifest/package metadata, SDK, permissions и компоненты.
- [x] DEX/native library inventory, typed errors, отмена и прогресс.
- [ ] Полный regression suite и проверка больших/повреждённых APK на устройстве.

## 2. DEX workbench — IN_PROGRESS
- [x] Строки, типы, классы, методы, поля и method prototypes.
- [x] Ограниченный opcode listing.
- [x] Эвристический аудит и JSON/text отчёты.
- [ ] Символьные регистры, branch labels, ссылки и payload decoding.
- [ ] Расширенные malformed DEX tests.

## 3. Security Core — IN_PROGRESS
- [x] Нормализованные модели finding/evidence, категории, severity и confidence.
- [x] Общий контракт анализатора.
- [x] Детерминированная сборка отчёта, сортировка и дедупликация.
- [x] Unit tests базового контракта и интеграция модуля в app/CI.
- [ ] Миграция существующего Manifest Analyzer на общий контракт.
- [ ] Подключение DEX findings и общего экрана Security Report.

## 4. Специализированные аудиторы — PLANNED
- [ ] Billing Analyzer: обнаружение Billing Library, аудит purchaseToken/validation flow и тестовые сценарии собственных приложений.
- [ ] Network Inspector: статические сетевые настройки, домены, cleartext и конфигурация TLS.
- [ ] Advertising SDK Analyzer: обнаружение SDK, adUnitId и проверка тестовой конфигурации.
- [ ] Secrets Audit: поиск токеноподобных строк с контекстом и контролем false positives.
- [ ] Runtime Lab: ADB/Logcat и авторизованные диагностические адаптеры.

## 5. Редактирование и выпуск — PLANNED
- [ ] Рабочая копия, Manifest/resource editor, diff и rollback.
- [ ] Сборка, подпись и проверка собственных/разрешённых APK.
- [ ] Производительность, device tests API 28–35 и release build.

DONE требует кода, обработки ошибок, тестов и проверяемой сборки; макеты/заглушки не засчитываются.
