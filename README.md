# DroidForge

DroidForge — Android-приложение для локального анализа APK с русскоязычным интерфейсом.

## Технологии
- Kotlin, Android SDK 35, minSdk 28 (Android 9).
- Jetpack Compose и Material 3.
- Модули `:app`, `:core-model` и `:apk-inspector`.
- JDK 17, Android Gradle Plugin 8.7.3, Gradle 8.9.

## Реализовано
- Тёмный интерфейс на русском языке, адаптированный для смартфонов.
- Выбор APK через системный Storage Access Framework.
- Интеграция экрана с реальным `ApkInspector.inspect(uri)`; анализ выполняется на IO dispatcher.
- Отчёт: application label, package name, version name/code, minSdk, targetSdk и доступный compileSdk.
- Полный список requested permissions и отдельные списки Activities, Services, Receivers, Providers.
- ZIP inventory, multidex DEX-файлы, нативные библиотеки и SHA-256 исходного APK.
- Защищённое чтение архива: лимиты размера/числа записей, проверка путей, дубликатов и compression ratio.
- История последних 100 анализов и журнал на основе общих `:core-model` LogEvent/OperationId.

## Сборка и тесты
В среде с JDK 17 и Android SDK 35:
```bash
gradle :app:testDebugUnitTest :apk-inspector:testDebugUnitTest
gradle :app:assembleDebug :apk-inspector:assembleDebug
```
GitHub Actions выполняет те же проверки и публикует APK/AAR как артефакты.

## Ограничения
Это статическая инвентаризация APK, а не полный аудит безопасности. JADX, Apktool и Smali пока представлены контрактами и не объявляются подключёнными движками. Реальное тестирование на физическом Android-устройстве выполняется отдельно.
