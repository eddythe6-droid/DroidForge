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
- [x] Общий контракт анализатора и deterministic report builder.
- [x] Manifest adapter и отображение findings в UI.
- [x] DEX adapter с LOW confidence для эвристических индикаторов.
- [ ] Объединить Manifest + DEX findings на общем экране.
- [ ] Secrets, Network, Advertising SDK и Billing analyzers.

## 4. APK Modification Lab — IN_PROGRESS
- [x] Новый `:modification-core` модуль.
- [x] Изолированная рабочая сессия: оригинал + отдельная рабочая копия.
- [x] SHA-256 проверка исходника и обеих копий, обнаружение изменений.
- [x] APK/ZIP validation, лимиты записей/объёма и защита путей.
- [x] UI выбора APK и создания рабочей сессии.
- [x] Автоматическое восстановление последней сессии после перезапуска.
- [x] Read-only защита оригинала и ручная проверка целостности из UI.
- [ ] Список и управление несколькими сессиями, diff/rollback.
- [ ] Manifest/resource editor с preview, diff и rollback.
- [x] Базовый аудит Gradle-рекламных зависимостей и шаблон withAds/adFree build flavors с ADS_ENABLED gate (ввод фрагмента вручную).
- [ ] Автоматический импорт Gradle-файлов проекта и безопасное редактирование конфигурации.
- [ ] Интеграция проверенного Apktool/Smali toolchain.
- [ ] Сборка и подпись изменённой собственной APK.
- [ ] Повторный анализ, сравнение и установка тестовой сборки.

## 5. Billing Security Lab — PLANNED
- [ ] Обнаружение Google Play Billing и сторонних платёжных SDK.
- [ ] Анализ purchaseToken, подписи, серверной валидации и доверия к локальным флагам.
- [ ] Тестовый Billing provider/sandbox для отрицательных и повторных сценариев.
- [ ] Проверка выдачи платного контента только после серверного подтверждения.
- [ ] Отчёт с доказательствами и конкретными исправлениями.

## 6. Advertising Audit — PLANNED
- [ ] Обнаружение рекламных SDK, adUnitId и точек показа.
- [ ] Анализ rewarded callbacks, серверного подтверждения награды и fail-open логики.
- [ ] Редактирование собственной рекламной конфигурации и сборка тестового APK.
- [ ] Сравнение поведения до/после и отчёт.

DONE требует кода, обработки ошибок, тестов и проверяемой сборки; макеты/заглушки не засчитываются.

### Monetization security work (2026-12-04)
- [x] Manifest inventory for common advertising and billing SDK declarations.
- [x] DEX inventory for common advertising SDK namespaces.
- [x] DEX billing-flow triage: purchase state, acknowledgement, purchase token and inconclusive backend verification.
- [ ] Add source/build-variant guidance and release configuration checks for an app owner who wants an ad-free build.
- [x] Deterministic local purchase/reward negative-test engine with replay, invalid signature, package/product mismatch, pending, refund and expiry fixtures.
- [x] Add an HTTPS-only synthetic-fixture backend test client with test-route guard and response-contract checks.
- [ ] Add a repeatable Play Billing sandbox workflow using provider test accounts and backend test fixtures.
- [ ] Add signed APK rebuild pipeline for legitimate source-level changes and controlled test builds.
