# Постоянная подпись APK DroidForge

CI подписывает debug APK постоянным ключом, восстановленным из GitHub Actions Secrets. Файл keystore и пароли не должны попадать в Git.

## 1. Создать ключ

На компьютере с установленным JDK выполните:

```bash
keytool -genkeypair -v \
  -keystore droidforge-release.jks \
  -alias droidforge \
  -keyalg RSA -keysize 4096 -validity 10000
```

Задайте надёжный пароль хранилища и ключа. Запомните alias (в примере `droidforge`) и оба пароля. Сделайте резервную копию `droidforge-release.jks` в надёжном месте. Потеря приватного ключа означает невозможность выпускать обновления с той же подписью.

## 2. Получить Base64

Linux/macOS:
```bash
base64 -w 0 droidforge-release.jks > droidforge-keystore-base64.txt
```

macOS, если `-w` не поддерживается:
```bash
base64 < droidforge-release.jks | tr -d '\\n' > droidforge-keystore-base64.txt
```

PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("droidforge-release.jks")) | Set-Content -NoNewline droidforge-keystore-base64.txt
```

## 3. Добавить GitHub Secrets

Откройте репозиторий **Settings → Secrets and variables → Actions → New repository secret** и создайте:

| Secret | Значение |
|---|---|
| `DROIDFORGE_KEYSTORE_BASE64` | Полное содержимое файла `droidforge-keystore-base64.txt` |
| `DROIDFORGE_KEYSTORE_PASSWORD` | Пароль keystore |
| `DROIDFORGE_KEY_ALIAS` | Alias, например `droidforge` |
| `DROIDFORGE_KEY_PASSWORD` | Пароль ключа |

Не отправляйте эти значения в Issues, Pull Requests, коммиты или обычные сообщения. Не загружайте сам keystore в репозиторий.

## 4. Сборка

Workflow DroidForge CI завершится ошибкой до сборки APK, если любой из четырёх Secrets отсутствует. После добавления Secrets запустите Actions повторно. Временный debug-ключ GitHub runner не используется для CI APK.

## 5. Проверить сертификат

```bash
apksigner verify --print-certs app-debug.apk
```

Сравните SHA-256 digest сертификата у двух APK. Он должен совпадать. Не путайте SHA-256 самого APK-файла с SHA-256 сертификата.

> Важно: этот ключ задаёт подпись будущих CI-сборок. Он не может автоматически совпасть с сертификатом уже установленного APK, если приватный ключ старой сборки был потерян. Для проверки старого APK нужно сравнить сертификаты до удаления приложения.
