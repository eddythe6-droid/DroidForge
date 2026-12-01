package com.droidforge.app

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DroidForgeApp() }
    }
}

private data class ApkReport(
    val name: String,
    val sizeBytes: Long,
    val entries: List<String>,
    val dexFiles: List<String>,
    val hasManifest: Boolean
)

@Composable
private fun DroidForgeApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("Главная") }
    var report by remember { mutableStateOf<ApkReport?>(null) }
    var status by remember { mutableStateOf("Выберите APK-файл, чтобы начать анализ.") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            status = "Читаю структуру APK…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { inspectApk(context, uri) }
                }
                result.onSuccess {
                    report = it
                    status = "Контейнер APK прочитан. Метаданные Manifest будут добавлены следующим этапом."
                    selectedTab = "Анализ APK"
                }.onFailure {
                    report = null
                    status = "Не удалось прочитать APK: ${it.message ?: "неизвестная ошибка"}"
                }
                busy = false
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("DroidForge", style = MaterialTheme.typography.headlineLarge)
                Text("Инструменты анализа Android-приложений", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Главная", "Анализ APK", "Журнал").forEach { tab ->
                        if (selectedTab == tab) {
                            Button(onClick = { selectedTab = tab }) { Text(tab) }
                        } else {
                            OutlinedButton(onClick = { selectedTab = tab }) { Text(tab) }
                        }
                    }
                }
                when (selectedTab) {
                    "Анализ APK" -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Анализ APK", style = MaterialTheme.typography.titleLarge)
                                Text("Откройте APK из памяти устройства. Исходный файл не изменяется.")
                                Button(onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }, enabled = !busy) {
                                    Text(if (busy) "Обработка…" else "Выбрать APK")
                                }
                                Text(status, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        report?.let { ApkDetails(it) }
                    }
                    "Журнал" -> {
                        Card {
                            Column(Modifier.padding(16.dp)) {
                                Text("Журнал операций", style = MaterialTheme.typography.titleLarge)
                                Text("Здесь будут отображаться этапы анализа и диагностические сообщения.")
                            }
                        }
                    }
                    else -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Рабочая панель", style = MaterialTheme.typography.titleLarge)
                                Text("Быстрый доступ к инструментам проверки APK.")
                                Button(onClick = { selectedTab = "Анализ APK" }) { Text("Открыть анализатор") }
                                OutlinedButton(onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }, enabled = !busy) {
                                    Text("Выбрать APK")
                                }
                            }
                        }
                        report?.let { ApkDetails(it) }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text("DroidForge • локальная обработка", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ApkDetails(report: ApkReport) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(report.name, style = MaterialTheme.typography.titleMedium)
            Text("Размер: ${report.sizeBytes / 1024} КБ")
            Text("Записей в архиве: ${report.entries.size}")
            Text("AndroidManifest.xml: ${if (report.hasManifest) "найден" else "не найден"}")
            Text("DEX-файлы: ${report.dexFiles.size}")
            if (report.dexFiles.isNotEmpty()) {
                Text("Список DEX:", style = MaterialTheme.typography.titleSmall)
                report.dexFiles.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            Text("Содержимое APK:", style = MaterialTheme.typography.titleSmall)
            LazyColumn(modifier = Modifier.height(180.dp)) {
                items(report.entries.take(150)) { entry -> Text(entry, style = MaterialTheme.typography.bodySmall) }
            }
            if (report.entries.size > 150) Text("Показаны первые 150 записей.")
        }
    }
}

private fun inspectApk(context: android.content.Context, uri: Uri): ApkReport {
    val resolver = context.contentResolver
    val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: "selected.apk"
    val tempFile = File.createTempFile("droidforge-", ".apk", context.cacheDir)
    return try {
        resolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Файл недоступен для чтения")
        require(tempFile.length() <= 512L * 1024L * 1024L) { "APK превышает лимит 512 МБ" }
        val names = mutableListOf<String>()
        val dex = mutableListOf<String>()
        var hasManifest = false
        ZipFile(tempFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                require(names.size < 20_000) { "Слишком много записей в APK" }
                names += entry.name
                if (entry.name == "AndroidManifest.xml") hasManifest = true
                if (entry.name.matches(Regex("classes(\\d*)\\.dex"))) dex += entry.name
            }
        }
        ApkReport(displayName, tempFile.length(), names, dex, hasManifest)
    } finally {
        tempFile.delete()
    }
}
