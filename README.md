# DroidForge

DroidForge — Android-мастерская для анализа и безопасной работы с собственными APK и приложениями, на которые у пользователя есть разрешение.

## Платформа
- Kotlin, Jetpack Compose, Material 3; Android SDK 35, minSdk 28, targetSdk 35.
- JDK 17, AGP 8.7.3, Gradle 8.9.
- Модули: `:app`, `:core-model`, `:apk-inspector`; applicationId `com.droidforge.app`.

## Реализованные инструменты
- SAF APK picker, анализ вне UI-потока, bounded copy и SHA-256.
- ZIP inventory с лимитами размера/записей, проверкой путей, дубликатов и compression ratio.
- Package metadata, Manifest, SDK, permissions, Activities/Services/Receivers/Providers.
- Multidex и native library inventory.
- Каталог установленных приложений, поиск/фильтры и сведения о пакетах.
- Сравнение APK и обозреватель ресурсов.
- DEX workbench: строки, типы, классы, методы, поля, prototypes, ограниченный opcode listing и эвристический аудит.
- История, журнал и JSON export.

## Ограничения и следующие этапы
Opcode listing пока не является полноценным символьным Smali. Эвристический аудит не является антивирусным вердиктом. Безопасное редактирование рабочей копии, сборка и подпись собственных APK остаются следующими этапами. Оригинальные APK не изменяются.

## Сборка
CI использует JDK 17 и Gradle 8.9:
```bash
gradle :app:testDebugUnitTest :apk-inspector:testDebugUnitTest :core-model:testDebugUnitTest --no-daemon
gradle :app:assembleDebug :apk-inspector:assembleDebug --no-daemon
```
Смотрите актуальный результат в GitHub Actions. APK готов только после успешной сборки и проверки артефакта.

## Разработка
Текущий рабочий процесс использует одну ветку — `main`. Подробности: PROJECT_CONTROL.md, ARCHITECTURE.md, DEVELOPMENT_ROADMAP.md.


## Монетизация и тестирование собственных backend
- Локальная лаборатория синтетических purchase/reward сценариев.
- HTTPS тестовый endpoint для проверки серверных решений по контракту docs/MONETIZATION_TEST_ENDPOINT.md.
- Аудит Gradle-фрагмента на рекламные SDK и шаблоны вариантов withAds/adFree.
- Вводимый endpoint должен быть отдельной тестовой средой; production маршруты не принимаются клиентом.
