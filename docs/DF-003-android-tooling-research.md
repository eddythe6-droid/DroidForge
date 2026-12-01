# DF-003 — исследование Android-совместимости JADX, Apktool и Smali

Дата: 2026-12-01  
Исполнитель: разработчик №3 (APK-инструменты)  
Статус: исследование выполнено частично; практическая проверка на Android-устройстве ещё не проводилась.

## Краткий вывод

Не следует переносить настольные CLI/GUI инструменты целиком внутрь APK DroidForge и считать их Android-совместимыми.

Рекомендуемая стратегия — гибридный APK engine:
1. Собственный Android-native слой чтения APK, ZIP, бинарного AndroidManifest.xml и базовых DEX-метаданных.
2. Smali/baksmali как первая библиотечная интеграция для DEX disassembly/assembly после проверки Android-библиотечных зависимостей.
3. JADX — отдельный экспериментальный адаптер: использовать jadx-core как библиотеку, без jadx-gui; проверять зависимости, файловые API, потоки и потребление памяти на Android. Не обещать поддержку до прототипа.
4. Apktool — не включать как обязательный встроенный движок первой версии. Официальная документация прямо указывает на несовместимость штатного запуска на Android из-за aapt и проблем старых Android с java.nio. Вернуться к нему после оценки замены/сборки aapt под Android либо выделить опциональный runtime.
5. Все долгие операции запускать через worker/dispatcher, читать APK потоково, сохранять оригинал и вести работу в отдельном каталоге.

## Подтверждённые сведения

### JADX
- Проект предоставляет CLI и GUI для декомпиляции DEX/APK, чтения Manifest/resources.arsc, поиска и навигации по коду.
- README указывает Java 11+ для запуска готового дистрибутива и JDK 17+ для сборки из исходников.
- JADX может декомпилировать не весь код; результат Java-представления не является гарантированно точной реконструкцией исходников.
- У проекта есть режим использования как библиотеки (jadx-core); это предпочтительнее запуска GUI в Android-приложении.
- Требуется проверить, какие транзитивные зависимости jadx-core используют API, недоступные или отличающиеся на Android (например, файловая система, AWT/Swing, процессы, нативные компоненты). README сам по себе не подтверждает Android-совместимость.

Источники:
- https://github.com/skylot/jadx
- https://github.com/skylot/jadx/wiki/Use-jadx-as-a-library

### Apktool
- Официальный FAQ: запуск на Android официально не поддерживается; названы несовместимости aapt и проблемы java.nio на старых версиях Android.
- Apktool может декодировать ресурсы и Manifest, но результат сборки после модификации обычно не подписан; подпись должна выполняться отдельным этапом.
- Существуют APK, собранные OEM-модифицированными инструментами (Magic APK), которые могут быть несовместимы с Apktool.
- Лицензия проекта — Apache 2.0 согласно официальному FAQ.

Источник:
- https://apktool.org/docs/faq/

### Smali / baksmali
- Smali/baksmali — ассемблер и дизассемблер формата DEX.
- Поддерживает инструкции, аннотации, debug/line info и другие структуры DEX.
- Поддерживаемый Google fork публикует отдельные артефакты smali, smali-dexlib2, smali-baksmali и smali-util в Google Maven под group com.android.tools.smali.
- Документация сборки указывает OpenJDK 11 для сборки самого проекта. Это не является доказательством Android runtime-совместимости готовых библиотек.
- Для DroidForge следует начать с dexlib2 API и проверить его зависимости на Android API 28+, не запускать fat-JAR через java -jar.

Источники:
- https://github.com/google/smali
- https://android.googlesource.com/platform/external/google-smali/

## Оценка вариантов

| Инструмент | Встроить в Android | Основной риск | Решение |
|---|---|---|---|
| JADX CLI | Не напрямую | JVM/desktop assumptions и ресурсоёмкость | Не запускать CLI как процесс; исследовать jadx-core |
| JADX GUI | Нет | GUI не предназначен для Android UI | Не включать; Compose UI будет собственным |
| JADX core | Возможно, требует адаптации | Транзитивные зависимости, память, файловые API | Прототипировать отдельно |
| Apktool | Неофициально/сложно | aapt binary и java.nio | Отложить; adapter boundary |
| Smali/baksmali | Наиболее перспективно | Совместимость dexlib2 и Android runtime | Проверить библиотечные API первым |
| ZIP/Manifest/metadata parser | Да, собственная реализация | ZIP bomb, malformed input, бинарный XML | Реализовать внутри apk-inspector |

## Размер, память и производительность

Точные размеры APK/AAR/JAR и RAM-профили не фиксируются без выбора версий и измерения на целевом устройстве. Публиковать численные оценки сейчас было бы недостоверно.

Обязательные измерения прототипа:
- размер добавляемых DEX/JAR зависимостей в debug и release APK;
- пиковая Java heap и native memory на небольших, средних и крупных APK;
- время индексации ZIP, Manifest и DEX;
- поведение при нескольких classes*.dex;
- отмена операции и восстановление после ошибки;
- APK с повреждёнными ZIP-записями, большим коэффициентом сжатия и большим числом записей.

Не загружать весь APK/DEX в ByteArray без лимитов. Использовать ContentResolver/SAF, ZipFile/ZipInputStream или ограниченный random access через временную копию, лимиты на количество записей и распакованный размер. Для больших файлов — потоковое чтение и индексация по требованию.

## Предлагаемая архитектура

Сохранить границы ARCHITECTURE.md:
- apk-inspector — безопасное чтение контейнера, Manifest, сертификатной метаинформации и DEX inventory.
- apk-tooling — адаптеры JADX/Smali/Apktool. Никаких зависимостей от Compose.
- security-audit — правила, работающие поверх типизированной модели inspection.
- core-model — общие типы результата и событий, после согласования ведущим.

Рекомендуемые внутренние порты:
- ApkContainerReader: проверяет ZIP-контейнер и перечисляет записи с лимитами.
- ManifestInspector: извлекает package, SDK levels, application flags, permissions и компоненты.
- DexInventoryReader: определяет classes*.dex, version, размеры и базовую статистику.
- DexDisassembler: адаптер baksmali/dexlib2; возвращает список файлов Smali в рабочем каталоге.
- JavaDecompiler: адаптер JADX; capability=UNAVAILABLE/EXPERIMENTAL/AVAILABLE, чтобы UI не обещал неподдерживаемый режим.
- ResourceDecoder: адаптер Apktool, выключен до успешной Android-проверки.

### Предварительный контракт API

Ниже — предложение для согласования с ведущим, не окончательный кодовый API:

```kotlin
interface ApkInspectionService {
    suspend fun inspect(
        source: ApkSource,
        options: InspectionOptions,
        progress: (InspectionProgress) -> Unit,
        cancellation: CancellationSignal
    ): Result<ApkInspectionReport>
}

sealed interface ApkSource {
    data class ContentUri(val uri: Uri) : ApkSource
    data class LocalFile(val path: String) : ApkSource
}

data class InspectionOptions(
    val includeDexInventory: Boolean = true,
    val includeComponents: Boolean = true,
    val includeCertificateMetadata: Boolean = true,
    val maxArchiveEntries: Int = 100_000,
    val maxUncompressedBytes: Long = 1_073_741_824L
)

data class ApkInspectionReport(
    val packageName: String?,
    val versionName: String?,
    val versionCode: Long?,
    val minSdk: Int?,
    val targetSdk: Int?,
    val permissions: List<PermissionRecord>,
    val components: List<ComponentRecord>,
    val dexFiles: List<DexRecord>,
    val findings: List<AuditFinding>,
    val warnings: List<String>
)
```

Примечания:
- Типы Uri, CancellationSignal и Result выше — эскиз. Конкретный контракт core должен быть согласован с ведущим; общий core-model не должен случайно получить Android UI-зависимости.
- Лучше передавать абстракцию источника/потока из Android data boundary, если core должен оставаться платформенно-независимым.
- Для ошибок нужен sealed тип с кодом, этапом, понятным сообщением и исходной причиной; не терять диагностические данные.
- Progress должен включать этап, обработанные/общие элементы (если известны) и короткое сообщение.
- Исходный APK никогда не изменяется.

## Безопасность парсера

APK — недоверенный ZIP-контейнер. Обязательны:
- защита от ZIP bomb: лимит числа entries, суммарного распакованного размера и коэффициента сжатия;
- защита от path traversal: нормализация пути, запрет выхода из рабочей директории;
- запрет автоматического исполнения извлечённого содержимого;
- безопасный XML parser без внешних сущностей/DTD;
- лимиты глубины/размера XML и DEX;
- временный каталог приложения с гарантированной очисткой;
- не логировать содержимое потенциальных секретов.

## План реализации после согласования архитектуры

1. Реализовать APK container reader и валидацию ZIP.
2. Добавить тестовые APK fixtures (простые, multidex, malformed, ZIP bomb-like).
3. Реализовать Manifest parser (binary XML + text XML) и модель permissions/components.
4. Добавить DEX inventory.
5. Проверить dexlib2/smali на API 28 и 35; добавить disassembly тесты.
6. Сделать изолированный spike для jadx-core; принять решение по фактическим результатам.
7. Исследовать Android-совместимый путь Apktool/aapt; не включать до прохождения smoke tests.
8. Согласовать JSON report schema и event/progress contract с DF-001/DF-002.

## Что пока не проверено

- Сборка и запуск JADX core непосредственно на Android.
- Сборка и запуск Apktool непосредственно на Android.
- Runtime-совместимость smali артефактов Google Maven.
- Точные размеры зависимостей и профили RAM/CPU на Tecno Pova 6 Pro.
- Поддержка всех вариантов APK, split APK, APKS и OEM-модифицированных APK.

## Статус приёмки DF-003

Исследование официальной документации и предложение архитектуры подготовлены. Критерии практической совместимости, замеры и тестовый прототип остаются открытыми. Не считать интеграцию инструментов завершённой.
