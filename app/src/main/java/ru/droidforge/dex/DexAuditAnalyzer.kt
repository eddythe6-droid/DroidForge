package ru.droidforge.dex

data class DexFinding(
    val category: String,
    val severity: String,
    val title: String,
    val evidence: String,
    val recommendation: String
)

data class DexAuditReport(
    val findings: List<DexFinding>,
    val stringCount: Int,
    val classCount: Int,
    val methodCount: Int,
    val fieldCount: Int,
    val nativeIndicators: List<String>,
    val reflectionIndicators: List<String>,
    val dynamicLoadingIndicators: List<String>,
    val networkIndicators: List<String>,
    val cryptoIndicators: List<String>
) {
    fun toJson(): String {
        fun quote(value: String): String = buildString {
            append('"')
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\b' -> append("\\b")
                    '\u000C' -> append("\\f")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
                }
            }
            append('"')
        }
        val findingJson = findings.joinToString(",\n") { f ->
            "    {\n" +
                "      \"category\": ${quote(f.category)},\n" +
                "      \"severity\": ${quote(f.severity)},\n" +
                "      \"title\": ${quote(f.title)},\n" +
                "      \"evidence\": ${quote(f.evidence)},\n" +
                "      \"recommendation\": ${quote(f.recommendation)}\n" +
                "    }"
        }
        return buildString {
            appendLine("{")
            appendLine("  \"summary\": {")
            appendLine("    \"strings\": $stringCount,")
            appendLine("    \"classes\": $classCount,")
            appendLine("    \"methods\": $methodCount,")
            appendLine("    \"fields\": $fieldCount")
            appendLine("  },")
            appendLine("  \"findings\": [")
            append(findingJson)
            appendLine()
            appendLine("  ]")
            appendLine("}")
        }
    }

    fun toText(): String = buildString {
        appendLine("DroidForge — DEX security and behavior audit")
        appendLine("Strings: $stringCount | Classes: $classCount | Methods: $methodCount | Fields: $fieldCount")
        findings.forEachIndexed { index, f ->
            appendLine()
            appendLine("${index + 1}. [${f.severity}] ${f.title}")
            appendLine("Category: ${f.category}")
            appendLine("Evidence: ${f.evidence}")
            appendLine("Recommendation: ${f.recommendation}")
        }
        appendLine()
        appendLine("Heuristic static indicators only; manually verify findings.")
    }
}

/** Read-only heuristic triage. It never executes APK code. */
object DexAuditAnalyzer {
    private data class Rule(
        val category: String,
        val severity: String,
        val title: String,
        val recommendation: String,
        val needles: List<String>
    )

    private val rules = listOf(
        Rule("Динамическая загрузка", "Высокий", "Динамическая загрузка DEX",
            "Проверьте источник модулей, подпись, TLS и целостность загружаемого кода.",
            listOf("DexClassLoader", "PathClassLoader", "InMemoryDexClassLoader", "loadDex")),
        Rule("Рефлексия", "Средний", "Динамический поиск классов и методов",
            "Проверьте динамически вызываемые классы и методы.",
            listOf("java.lang.reflect", "Class.forName", "getDeclaredMethod", "getDeclaredField")),
        Rule("Сеть", "Информация", "Сетевые API",
            "Проверьте TLS, домены и обработку пользовательских данных.",
            listOf("java.net.", "okhttp", "retrofit2", "HttpURLConnection", "Socket", "WebSocket")),
        Rule("Криптография", "Информация", "Криптографические API",
            "Проверьте алгоритмы, режимы шифрования и хранение ключей.",
            listOf("javax.crypto", "MessageDigest", "KeyStore", "Cipher", "SecretKey")),
        Rule("Нативный код", "Средний", "Загрузка JNI/native кода",
            "Проверьте происхождение библиотек и ABI; машинный код здесь не анализируется.",
            listOf("System.loadLibrary", "System.load", " native ")),
        Rule("Хранение данных", "Средний", "Локальное хранилище",
            "Проверьте, не сохраняются ли токены и персональные данные открытым текстом.",
            listOf("SharedPreferences", "openFileOutput", "SQLiteDatabase", "getExternalStorage", "RoomDatabase")),
        Rule("WebView", "Средний", "Встроенный WebView",
            "Проверьте JavaScript bridge, origins и разрешения доступа к файлам.",
            listOf("android.webkit.WebView", "addJavascriptInterface", "setJavaScriptEnabled", "setAllowFileAccess")),
        Rule("Установка пакетов", "Средний", "API установки приложений",
            "Проверьте обоснованность установки пакетов и системные ограничения.",
            listOf("PackageInstaller", "REQUEST_INSTALL_PACKAGES")),
        Rule("Accessibility", "Информация", "Службы специальных возможностей",
            "Проверьте прозрачность назначения и согласие пользователя.",
            listOf("AccessibilityService", "performGlobalAction", "AccessibilityNodeInfo")),
        Rule("Отладка", "Средний", "Отладочные API",
            "Отключите отладочные интерфейсы и подробные логи в release-сборке.",
            listOf("android.os.Debug", "waitForDebugger", "isDebuggerConnected")),
        Rule("SMS и звонки", "Высокий", "API SMS/телефонии",
            "Сопоставьте вызовы с заявленными функциями и разрешениями приложения.",
            listOf("SmsManager", "sendTextMessage", "TelephonyManager", "READ_SMS")),
        Rule("Контакты", "Средний", "Доступ к контактам",
            "Проверьте необходимость чтения и передачи адресной книги.",
            listOf("ContactsContract", "READ_CONTACTS", "WRITE_CONTACTS")),
        Rule("Геолокация", "Средний", "Получение местоположения",
            "Проверьте точность, частоту и прозрачность сбора координат.",
            listOf("LocationManager", "FusedLocationProviderClient", "ACCESS_FINE_LOCATION")),
        Rule("Камера и микрофон", "Средний", "Доступ к сенсорам записи",
            "Проверьте сценарии включения камеры/микрофона и индикаторы согласия.",
            listOf("CameraManager", "MediaRecorder", "AudioRecord", "CAMERA", "RECORD_AUDIO")),
        Rule("Буфер обмена", "Средний", "Чтение буфера обмена",
            "Избегайте чтения буфера без явного действия пользователя.",
            listOf("ClipboardManager", "getPrimaryClip")),
        Rule("Уведомления", "Информация", "Доступ к уведомлениям",
            "Проверьте, требуется ли приложению читать уведомления других приложений.",
            listOf("NotificationListenerService", "BIND_NOTIFICATION_LISTENER_SERVICE")),
        Rule("Администратор устройства", "Высокий", "Административные API устройства",
            "Проверьте объяснение полномочий и корректный отказ от администрирования.",
            listOf("DevicePolicyManager", "BIND_DEVICE_ADMIN")),
        Rule("VPN и прокси", "Средний", "Сетевой туннель или прокси",
            "Проверьте маршрутизацию трафика, защиту DNS и информирование пользователя.",
            listOf("VpnService", "ProxySelector", "setProxy")),
        Rule("Запуск при старте", "Информация", "Автозапуск после загрузки",
            "Проверьте необходимость фоновой активности и её настройки.",
            listOf("BOOT_COMPLETED", "RECEIVE_BOOT_COMPLETED")),
        Rule("Скрытие интерфейса", "Средний", "Управление видимостью компонентов",
            "Проверьте, не скрываются ли действия приложения от пользователя.",
            listOf("setComponentEnabledSetting", "COMPONENT_ENABLED_STATE_DISABLED")),
        Rule("Удалённое управление", "Высокий", "API удалённого управления/команд",
            "Проверьте аутентификацию команд, авторизацию и журналирование.",
            listOf("Runtime.getRuntime", "ProcessBuilder", "exec(")),
        Rule("Архивы и распаковка", "Информация", "Распаковка внешних файлов",
            "Проверьте защиту от path traversal и проверку содержимого архивов.",
            listOf("ZipInputStream", "ZipFile", "unzip")),
        Rule("Биометрия", "Информация", "Биометрическая аутентификация",
            "Проверьте использование системного BiometricPrompt и fallback.",
            listOf("BiometricPrompt", "FingerprintManager")),
        Rule("DRM и медиазащита", "Информация", "DRM/media crypto API",
            "Проверьте корректное управление лицензиями и ключами.",
            listOf("MediaDrm", "MediaCrypto", "Widevine"))
    )

    fun analyze(summary: DexSummary): DexAuditReport {
        val corpus = (summary.strings + summary.classes + summary.methods + summary.fields).distinct()
        val findings = rules.mapNotNull { rule ->
            val matches = corpus.filter { value ->
                rule.needles.any { needle -> value.contains(needle, ignoreCase = true) }
            }.distinct().take(12)
            if (matches.isEmpty()) null else DexFinding(
                rule.category, rule.severity, rule.title, matches.joinToString("; "), rule.recommendation
            )
        }
        fun matches(vararg tokens: String) = corpus.filter { value ->
            tokens.any { value.contains(it, ignoreCase = true) }
        }.distinct().take(100)
        return DexAuditReport(
            findings, summary.strings.size, summary.classes.size, summary.methods.size, summary.fields.size,
            matches("native ", "System.load"), matches("java.lang.reflect", "Class.forName", "getDeclaredMethod"),
            matches("DexClassLoader", "PathClassLoader", "InMemoryDexClassLoader"),
            matches("java.net.", "okhttp", "retrofit", "HttpURLConnection", "Socket"),
            matches("javax.crypto", "MessageDigest", "KeyStore", "Cipher")
        )
    }
}