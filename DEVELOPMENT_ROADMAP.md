# DroidForge — дорожная карта
Статусы: DONE — реализовано и проверено; IN_PROGRESS — код существует, требуется завершение/валидация; PLANNED — не начато.

## 0. Основа и интеграция — IN_PROGRESS
- [x] Kotlin/Compose проект, модули app/core-model/apk-inspector.
- [x] Единая рабочая ветка main и CI для main.
- [ ] Подтвердить полный CI после консолидации.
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

## 3. Приложения и отчёты — IN_PROGRESS
- [x] Каталог установленных приложений, поиск, фильтры и сведения.
- [x] Сравнение APK и обозреватель ресурсов.
- [x] История, журнал и JSON export.
- [ ] Проверка сценариев API 28–35.

## 4. Редактирование и выпуск — PLANNED
- [ ] Рабочая копия, Manifest/resource editor, diff и rollback.
- [ ] Сборка, подпись и проверка собственных/разрешённых APK.
- [ ] Расширенный security audit и проверенные Android adapters.
- [ ] Производительность, device tests и release build.

DONE требует кода, обработки ошибок, тестов и проверяемой сборки; макеты/заглушки не засчитываются.
