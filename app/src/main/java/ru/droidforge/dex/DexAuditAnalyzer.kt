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
        fun quote(value: String): String = "\"" + value
            .replace("\\\\", "\\\\\\\\")
            .replace("\"", "\\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r") + "\""
        val findingJson = findings.joinToString(",\n") { f ->
            "    {\n" +
                "      \"category\": ${quote(f.category)},\n" +
                "      \"severity\": ${quote(f.severity)},\n" +
                "      \"title\": ${quote(f.title)},\n" +
                "      \"evidence\": ${quote(f.evidence)},\n" +
                "      \"recommendation\": ${quote(f.recommendation)}\n" +
                "    }"
        }
        return """{
  "summary": {
    "strings": $stringCount,
    "classes": $classCount,
    "methods": $methodCount,
    "fields": $fieldCount
  },
  "findings": [
$ findingJson
  ]
}""".replace("$ findingJson", findingJson)
    }

    fun toText(): String = buildString {
        appendLine("DroidForge — DEX security and behavior audit")
        appendLine("Strings: $stringCount | Classes: $classCount | Methods: $methodCount | Fields: $fieldCount")
        appendLine()
        findings.forEachIndexed { index, f ->
            appendLine("${index + 1}. [${f.severity}] ${f.title}")
            appendLine("   Category: ${f.category}")
            appendLine("   Evidence: ${f.evidence}")
            appendLine("   Recommendation: ${f.recommendation}")
            appendLine()
        }
        appendLine("Note: heuristic static indicators only; findings require manual verification.")
    }
}

/** Heuristic-only audit over DEX identifier strings. It never executes or modifies APK code. */
object DexAuditAnalyzer {
    private data class Rule(
        val category: String,
        val severity: String,
        val title: String,
        val recommendation: String,
        val needles: List<String>
    )

    private val rules = listOf(
        Rule("Динамическая загрузка", "Высокий", "Обнаружены API динамической загрузки кода",
            "Проверьте источник загружаемого кода, TLS, подпись и целостность загружаемых модулей.",
            listOf("DexClassLoader", "PathClassLoader", "InMemoryDexClassLoader", "loadDex")),
        Rule("Рефлексия", "Средний", "Обнаружено использование reflection",
            "Проверьте динамически вызываемые классы и методы; reflection может скрывать фактические зависимости.",
            listOf("java.lang.reflect", "Class.forName", "getDeclaredMethod", "getDeclaredField")),
        Rule("Сеть", "Информация", "Обнаружены сетевые API",
            "Проверьте домены, TLS-проверку сертификатов и обработку пользовательских данных.",
            listOf("java.net.", " okhttp3", "retrofit2", "HttpURLConnection", "Socket")),
        Rule("Криптография", "Информация", "Обнаружены криптографические API",
            "Убедитесь, что используются современные алгоритмы и безопасное хранение ключей.",
            listOf("javax.crypto", "MessageDigest", "KeyStore", "Cipher.getInstance")),
        Rule("Нативный код", "Средний", "Обнаружены JNI/native indicators",
            "Проверьте происхождение native-библиотек и ABI-сборки; DEX-аудит не анализирует их машинный код.",
            listOf("System.loadLibrary", "System.load", "native ")),
        Rule("Хранение данных", "Средний", "Обнаружены API локального хранения",
            "Проверьте, не сохраняются ли токены и персональные данные в открытом виде.",
            listOf("SharedPreferences", "openFileOutput", "SQLiteDatabase", "getExternalStorage")),
        Rule("WebView", "Средний", "Обнаружены WebView API",
            "Проверьте JavaScript bridge, разрешённые origins и настройки file access.",
            listOf("android.webkit.WebView", "addJavascriptInterface", "setJavaScriptEnabled")),
        Rule("Установка пакетов", "Средний", "Обнаружены API установки APK",
            "Проверьте обоснованность установки пакетов и соблюдение системных ограничений.",
            listOf("PackageInstaller", "REQUEST_INSTALL_PACKAGES")),
        Rule("Accessibility", "Информация", "Обнаружены Accessibility API",
            "Проверьте, что доступность используется прозрачно и только по назначению.",
            listOf("AccessibilityService", "performGlobalAction")),
        Rule("Отладка", "Средний", "Обнаружены отладочные API",
            "Убедитесь, что отладочные интерфейсы и подробные логи отключены в release-сборке.",
            listOf("android.os.Debug", "waitForDebugger", "isDebuggerConnected"))
    )

    fun analyze(summary: DexSummary): DexAuditReport {
        val corpus = (summary.strings + summary.classes + summary.methods + summary.fields)
            .distinct()
        val findings = rules.mapNotNull { rule ->
            val matches = corpus.filter { value ->
                rule.needles.any { needle -> value.contains(needle, ignoreCase = true) }
            }.distinct().take(8)
            if (matches.isEmpty()) null else DexFinding(
                rule.category, rule.severity, rule.title,
                matches.joinToString("; "),
                rule.recommendation
            )
        }
        val native = corpus.filter { it.contains("native ", true) || it.contains("System.load", true) }.distinct().take(100)
        val reflection = corpus.filter { listOf("java.lang.reflect", "Class.forName", "getDeclaredMethod")
            .any { token -> it.contains(token, true) } }.distinct().take(100)
        val dynamic = corpus.filter { listOf("DexClassLoader", "PathClassLoader", "InMemoryDexClassLoader")
            .any { token -> it.contains(token, true) } }.distinct().take(100)
        val network = corpus.filter { listOf("java.net.", "okhttp", "retrofit", "HttpURLConnection", "Socket")
            .any { token -> it.contains(token, true) } }.distinct().take(100)
        val crypto = corpus.filter { listOf("javax.crypto", "MessageDigest", "KeyStore", "Cipher")
            .any { token -> it.contains(token, true) } }.distinct().take(100)
        return DexAuditReport(findings, summary.strings.size, summary.classes.size,
            summary.methods.size, summary.fields.size, native, reflection, dynamic, network, crypto)
    }
}
