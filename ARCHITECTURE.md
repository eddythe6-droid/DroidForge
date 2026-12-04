# DroidForge — архитектура

## Текущие модули
- `:app`: Android entry point, Compose UI, навигация, APK picker, установленные приложения, сравнение, ресурсы, DEX, история и журнал.
- `:core-model`: общие модели операций и событий.
- `:apk-inspector`: ограниченное чтение APK/ZIP, Manifest и inventory содержимого; статические проверки Manifest.
- `:security-core`: платформенно-независимые контракты SecurityFinding/SecurityEvidence, категории, severity/confidence и детерминированная сборка отчёта. Модуль подключён к app, но существующие анализаторы будут мигрировать на общий контракт отдельными небольшими шагами.

## Платформа
Kotlin, Compose, Material 3; compile/target SDK 35, minSdk 28; JDK 17, AGP 8.7.3, Gradle 8.9. applicationId `com.droidforge.app`, launcher `ru.droidforge.MainActivity`.

## Поток APK
SAF URI → bounded copy в app-private cache + SHA-256 → ZIP limits/path checks → Manifest/PackageManager metadata → UI/history/export → удаление временной копии. Исходный документ не изменяется.

## DEX
Ограниченный парсер DEX таблиц; поиск строк/типов/классов/методов/полей/prototypes; code_item opcode listing. Это пока не полноценный символьный Smali. Статический аудит эвристический и может давать false positives/negatives.

## Security Core contract
Каждое обнаружение содержит стабильный id, категорию, severity, confidence, описание, фактическое evidence и рекомендацию, а также analyzerId. Отчёт дедуплицируется по паре analyzerId+findingId и сортируется детерминированно. Анализаторы не должны скрывать ошибки или выдавать эвристические признаки за подтверждённые уязвимости.

## Безопасность
Не исполнять байт-код APK; оригиналы не менять; ограничивать архивное чтение и очищать временные файлы. Не реализовывать обход лицензий/оплаты, подделку покупок или кражу данных. Billing-модуль предназначен для аудита валидации и тестовых сценариев собственных приложений. Root не нужен для базового анализа.

## Дальнейшее развитие
Миграция Manifest/Dex findings на Security Core; символьный Smali; безопасная рабочая копия и diff; редактор Manifest/resources; сборка/подпись собственных APK; специализированные Billing, Network и Advertising анализаторы; авторизованные runtime adapters. Все изменения текущего цикла — только в main.
