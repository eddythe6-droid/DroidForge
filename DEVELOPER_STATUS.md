# DroidForge — статус проекта
## Последнее обновление
2026-12-04 — начата реализация Security Core; исправлено неверное ожидание в DEX CFG regression test. Полный CI после изменений ожидает подтверждения.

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
- Новый модуль security-core: общие модели findings/evidence, категории, severity/confidence, analyzer contract, report builder и unit tests.
- Security Core включён в Gradle settings, app dependencies и CI.

## Открыто
- Успешный полный Actions run после изменений от 4 декабря.
- Миграция Manifest и DEX анализаторов на общий Security Core contract.
- Символьная декодировка DEX/Smali.
- Функциональные проверки API 28–35 и больших APK.
- Безопасное редактирование копии, сборка и подпись APK.
- Расширенный аудит и удаление устаревших веток.

Не считать сборку успешной без успешного Actions run; APK не готов без скачанного и проверенного артефакта.
