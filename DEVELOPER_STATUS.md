# DroidForge — статус проекта
## Последнее обновление
2026-12-04 — добавлен базовый модуль APK Modification Lab: изолированная рабочая сессия, оригинал и рабочая копия, SHA-256 и ZIP validation. CI для нового модуля ожидает подтверждения.

## Рабочий режим
Один исполнитель — ChatGPT. Одна рабочая ветка — main. Старые ветки пока существуют на GitHub; их удаление не подтверждено.

## Реализовано в main
- Compose/Material 3 русскоязычный интерфейс и навигация.
- SAF APK picker, анализ вне UI-потока, прогресс и типизированные ошибки.
- ZIP inventory с лимитами и защитой от path traversal/аномального сжатия.
- Package metadata, Manifest, SDK, permissions и Android components.
- SHA-256, multidex и native library inventory.
- Каталог установленных приложений, сравнение APK и обозреватель ресурсов.
- DEX strings/types/classes/methods/fields/prototypes, ограниченный opcode listing и эвристический аудит.
- История, журнал и JSON export.
- Security Core: нормализованные findings/evidence, категории, severity/confidence, analyzer contract и report builder.
- Manifest Analyzer adapter подключён к общему Security Core; DEX adapter сохраняет LOW confidence для эвристических признаков.
- APK Modification Lab: отдельный экран в навигации; workspace создаётся из выбранного SAF APK, оригинал переводится в read-only, рабочая копия хранится отдельно; SHA-256, ZIP validation, лимиты, восстановление последней сессии после перезапуска и повторная проверка целостности.

## Открыто
- Полный Actions run после добавления Modification Lab UI и восстановления сессий.
- Diff/rollback и история нескольких рабочих сессий.
- Manifest/resource editor.
- Проверенный APK decode/build/sign toolchain.
- Advertising SDK analyzer и безопасная конфигурация рекламы в собственных приложениях.
- Billing audit, серверная валидация и тестовый sandbox.
- Символьная DEX/Smali декодировка и regression suite API 28–35.

Не считать сборку успешной без успешного Actions run; APK не готов без скачанного и проверенного артефакта.

## 2026-12-04 — Monetization security audit
- Added read-only DEX Billing Flow Audit: inventories BillingClient, purchase-state, token, acknowledgement and server-verification indicators.
- Server-side verification is explicitly reported as inconclusive when it cannot be established from client DEX; absence of a client marker is not classified as a vulnerability.
- Added DEX advertising SDK inventory for Google Mobile Ads, Meta Audience Network, AppLovin, Unity Ads, ironSource, Vungle, Chartboost, Pangle, Mintegral and AdColony.
- Both audits are visible in DEX Workbench → «Аудит» and include bounded evidence. They do not patch purchase logic, alter entitlements, or disable monetization.
- Added unit tests for billing-flow and advertising SDK indicators; latest CI validation is pending.


## Monetization Scenario Lab (2026-12-04)
- Added executable local purchase entitlement policy tests using synthetic fixtures: pending, invalid signature, package/product mismatch, refund, expiry, missing server verification, replay and missing acknowledgement warning.
- Added rewarded-ad grant policy tests: client-only callback rejection, server validation/signature, amount mismatch and nonce replay protection.
- Added a Russian Compose screen with per-scenario expected/actual decisions and rerun action.
- This is a deterministic local policy harness, not a live backend integration; no real purchase or payment-provider transaction is generated.


## Backend test adapter and Ad-Free build audit (2026-12-04)
- Added HTTPS-only client for an owner-controlled test/sandbox/staging/QA endpoint. It refuses non-HTTPS URLs, URLs containing credentials/query/fragment, and paths without an explicit test-environment marker; redirects are disabled and request/response sizes are bounded.
- Sends eight synthetic purchase-policy fixtures and validates HTTP status, response scenarioId, testMode=true and expected GRANT/REJECT decision.
- Added a documented JSON contract in docs/MONETIZATION_TEST_ENDPOINT.md. This adapter does not create provider receipts or contact a payment provider.
- Added Gradle text audit for common ad SDK dependencies, ADS_ENABLED buildConfigField and conditional initialization; provides withAds/adFree flavor and source-gate templates. It is an advisory scan of supplied text, not an automatic project patch.
- Added unit tests for endpoint safety validation and Gradle audit rules. CI validation pending.
