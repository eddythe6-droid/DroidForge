# DroidForge — архитектура

## Текущие модули
- `:app`: Android entry point, Compose UI, навигация, APK picker, установленные приложения, сравнение, ресурсы, DEX, история и журнал.
- `:core-model`: общие модели операций и событий.
- `:apk-inspector`: ограниченное чтение APK/ZIP, Manifest и inventory содержимого; статические проверки Manifest.
- `:security-core`: платформенно-независимые контракты SecurityFinding/SecurityEvidence, категории, severity/confidence и детерминированная сборка отчёта.
- `:modification-core`: изолированные APK workspaces, проверка ZIP-структуры, контроль SHA-256, оригинал/рабочая копия и проверка целостности.

## Платформа
Kotlin, Compose, Material 3; compile/target SDK 35, minSdk 28; JDK 17, AGP 8.7.3, Gradle 8.9. applicationId `com.droidforge.app`, launcher `ru.droidforge.MainActivity`.

## Поток APK
SAF URI → bounded copy в app-private cache + SHA-256 → ZIP limits/path checks → Manifest/PackageManager metadata → UI/history/export → удаление временной копии. Исходный документ не изменяется.

## APK Modification Lab
Исходный APK копируется в отдельный каталог с двумя файлами: `original.apk` и `working-copy.apk`. Исходник никогда не открывается на запись. Перед созданием workspace проверяются ZIP-структура, AndroidManifest.xml, дублирующиеся записи, traversal-пути, количество записей и суммарный распакованный объём. SHA-256 обеих копий должен совпасть с исходным файлом. Последующая проверка сообщает, остался ли оригинал неизменным и менялась ли рабочая копия. Экран Modification Lab создаёт workspace из SAF URI, восстанавливает последнюю валидную сессию при открытии и позволяет повторно проверить оригинал/рабочую копию. Оригинал переводится в read-only после создания и повторного открытия. На текущем этапе модуль ещё не редактирует DEX/Manifest и не пересобирает APK.

## DEX
Ограниченный парсер DEX таблиц; поиск строк/типов/классов/методов/полей/prototypes; code_item opcode listing. Это пока не полноценный символьный Smali. Статический аудит эвристический и может давать false positives/negatives.

## Security Core contract
Каждое обнаружение содержит стабильный id, категорию, severity, confidence, описание, фактическое evidence и рекомендацию, а также analyzerId. Отчёт дедуплицируется по паре analyzerId+findingId и сортируется детерминированно. Анализаторы не должны скрывать ошибки или выдавать эвристические признаки за подтверждённые уязвимости.

## Безопасность
Не исполнять байт-код APK; оригиналы не менять; ограничивать архивное чтение и очищать временные файлы. Billing-модуль предназначен для аудита доверия и валидации, а также тестирования собственной серверной интеграции в sandbox. Не формировать фальшивые реальные покупки и не подменять платежи сторонних приложений. Root не нужен для базового анализа.

## Дальнейшее развитие
UI workspace и diff/rollback; редактор Manifest/resources; проверенный toolchain для сборки/подписи собственных APK; специализированные Billing, Network и Advertising анализаторы; авторизованные runtime adapters. Все изменения текущего цикла — только в main.

### Monetization audit boundaries
`BillingFlowAudit` and `AdvertisingSdkAudit` consume bounded DEX identifier/string tables and produce inventory signals only. The billing audit reports purchase-state, acknowledgement and token markers; it treats backend verification as inconclusive when it cannot be proven from client code. These modules do not forge purchases, alter entitlements, patch third-party APKs, or remove monetization. For owned applications, ad-free variants should be produced from source/build configuration and validated with a signed release build.


## Monetization Scenario Lab
The app module contains a deterministic, local-only negative-test harness (`ru.droidforge.monetization`). Synthetic purchase and rewarded-ad fixtures are evaluated against an in-memory entitlement ledger. Invalid attempts do not consume tokens/nonces; successful grants are idempotent and replay attempts are rejected. The Compose UI is diagnostic and does not connect to a payment provider or remote backend. A future backend adapter must target an explicitly configured owned-app test environment.
