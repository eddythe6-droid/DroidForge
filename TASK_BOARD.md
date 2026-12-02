# DroidForge — общая доска задач

GitHub Issues — первичный реестр задач; эта таблица отражает текущий статус.

| ID | Приоритет | Исполнитель | Задача | Статус |
|---|---|---|---|---|
| DF-001 | P0 | №1 | Зафиксировать архитектуру модулей и публичные интерфейсы | IN_PROGRESS |
| DF-002 | P0 | №2 | Предложить структуру Compose-навигации и UI-контракт | REVIEW — PR #5 |
| DF-003 | P0 | №3 | Исследовать запуск/адаптацию JADX и Apktool на Android | IMPLEMENTATION + AUDIT — PR #11 |
| DF-004 | P0 | №1 | Подготовить минимальный Gradle Android-проект и CI build | IN_PROGRESS |
| DF-005 | P1 | №2 | Спроектировать терминал и модель событий журнала | REVIEW — PR #5 |
| DF-006 | P1 | №3 | Спроектировать APK inspection API и формат отчёта | IMPLEMENTED; audit/tests — PR #11 |

## Следующие действия
- №1: подтвердить Gradle/AGP build в CI и добавить wrapper; реализовать APK container reader.
- №2: после интеграции каркаса реализовать Compose navigation и рабочий terminal UI на общих моделях.
- №3: реализовать APK inspection API/ZIP reader и провести библиотечные runtime-spikes на Android.
