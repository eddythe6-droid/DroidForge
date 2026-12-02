package ru.droidforge.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

private data class ApkEntry(val name: String, val size: Long, val compressed: Long, val directory: Boolean) {
    val category: String get() = when {
        directory -> "Папка"
        name == "AndroidManifest.xml" -> "Манифест"
        name.startsWith("res/") -> "Ресурсы"
        name.startsWith("assets/") -> "Assets"
        name.startsWith("lib/") -> "Библиотеки"
        name.endsWith(".dex") -> "DEX"
        name.endsWith(".so") -> "Native"
        name.endsWith(".xml") -> "XML"
        name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".webp") || name.endsWith(".jpeg") -> "Изображения"
        name.endsWith(".ttf") || name.endsWith(".otf") -> "Шрифты"
        else -> "Прочее"
    }
}

@Composable
fun ApkResourceExplorerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var displayName by remember { mutableStateOf("APK не выбран") }
    var entries by remember { mutableStateOf<List<ApkEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Все") }
    var selected by remember { mutableStateOf<ApkEntry?>(null) }
    var preview by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var compressedBytes by remember { mutableLongStateOf(0L) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            displayName = picked.lastPathSegment?.substringAfterLast('/') ?: "Выбранный APK"
            entries = emptyList(); selected = null; preview = null; error = null
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val temp = File.createTempFile("df-explorer-", ".apk", context.cacheDir)
                        try {
                            context.contentResolver.openInputStream(picked)?.use { input -> temp.outputStream().use { output -> copyBounded(input, output) } }
                                ?: throw IllegalStateException("Не удалось открыть APK")
                            ZipFile(temp).use { zip ->
                                val list = mutableListOf<ApkEntry>()
                                val enumeration = zip.entries()
                                var uncompressed = 0L
                                var compressed = 0L
                                while (enumeration.hasMoreElements() && list.size < 10000) {
                                    val e = enumeration.nextElement()
                                    val size = e.size.coerceAtLeast(0)
                                    val packed = e.compressedSize.coerceAtLeast(0)
                                    uncompressed += size; compressed += packed
                                    list += ApkEntry(e.name, size, packed, e.isDirectory)
                                }
                                Triple(list.sortedBy { it.name.lowercase() }, uncompressed, compressed)
                            }
                        } finally { temp.delete() }
                    }
                    entries = result.first
                    totalBytes = result.second
                    compressedBytes = result.third
                    if (entries.isEmpty()) error = "Архив пуст или не содержит читаемых записей"
                } catch (failure: Exception) {
                    error = failure.message ?: "Не удалось прочитать APK"
                } finally { busy = false }
            }
        }
    }

    val categories = listOf("Все", "Ресурсы", "Assets", "XML", "Изображения", "Шрифты", "Библиотеки", "DEX", "Манифест", "Native", "Прочее", "Папка")
    val filtered = remember(entries, query, category) {
        entries.filter { (category == "Все" || it.category == category) && (query.isBlank() || it.name.contains(query.trim(), true)) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Ресурсы APK", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Просмотр содержимого APK без изменения исходного файла.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать APK для просмотра") }
        Text(displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (entries.isNotEmpty()) {
            Text("Записей: ${entries.size} • Распаковано: ${formatBytes(totalBytes)} • Сжато: ${formatBytes(compressedBytes)}", style = MaterialTheme.typography.bodySmall)
            Text("Коэффициент сжатия: ${if (compressedBytes > 0) "%.2f".format(totalBytes.toDouble() / compressedBytes) else "—"}", style = MaterialTheme.typography.bodySmall)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Поиск по пути и имени файла") }, singleLine = true)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            categories.forEach { item ->
                FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) }, modifier = Modifier.padding(end = 4.dp))
            }
        }
        Text("Показано: ${filtered.size} из ${entries.size}", style = MaterialTheme.typography.labelMedium)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(filtered, key = { it.name }) { entry ->
                Card(Modifier.fillMaxWidth().clickable {
                    selected = entry
                    preview = null
                    if (!entry.directory && isPreviewable(entry.name)) {
                        val source = uri
                        if (source != null) scope.launch {
                            preview = "Загрузка…"
                            preview = try {
                                withContext(Dispatchers.IO) {
                                    val temp = File.createTempFile("df-preview-", ".apk", context.cacheDir)
                                    try {
                                        context.contentResolver.openInputStream(source)?.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
                                            ?: error("Не удалось открыть APK")
                                        ZipFile(temp).use { zip ->
                                            val z = zip.getEntry(entry.name) ?: throw IllegalStateException("Запись не найдена")
                                            if (z.size > 1_048_576) throw IllegalStateException("Предпросмотр ограничен 1 МБ")
                                            zip.getInputStream(z).use { stream ->
                                                val output = java.io.ByteArrayOutputStream()
                                                val buffer = ByteArray(8192)
                                                var total = 0
                                                while (true) {
                                                    val count = stream.read(buffer)
                                                    if (count < 0) break
                                                    total += count
                                                    if (total > 1_048_576) throw IllegalStateException("Предпросмотр ограничен 1 МБ")
                                                    output.write(buffer, 0, count)
                                                }
                                                val bytes = output.toByteArray()
                                                if (bytes.any { it == 0.toByte() }) throw IllegalStateException("Файл похож на бинарный; текстовый предпросмотр недоступен")
                                                bytes.toString(Charsets.UTF_8)
                                            }
                                        }
                                    } finally { temp.delete() }
                                }
                            } catch (e: Exception) { e.message ?: "Предпросмотр недоступен" }
                        }
                    }
                }) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(entry.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(if (entry.directory) "Папка" else formatBytes(entry.size), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { selected = null; preview = null },
            title = { Text(entry.name, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(Modifier.heightIn(max = 440.dp)) {
                    Text("Категория: ${entry.category}")
                    Text("Размер: ${formatBytes(entry.size)}")
                    Text("После сжатия: ${formatBytes(entry.compressed)}")
                    Text("Экономия: ${formatBytes((entry.size - entry.compressed).coerceAtLeast(0))}")
                    Text("Путь: ${entry.name.substringBeforeLast('/', "корень")}")
                    if (isPreviewable(entry.name)) {
                        Spacer(Modifier.height(8.dp))
                        Text("Текстовый предпросмотр", fontWeight = FontWeight.Bold)
                        Text(preview ?: "Предпросмотр загружается…", style = MaterialTheme.typography.bodySmall)
                    } else Text("Для этого формата доступна информация о файле; бинарное содержимое не отображается.")
                }
            },
            confirmButton = { TextButton(onClick = { selected = null; preview = null }) { Text("Закрыть") } }
        )
    }
}

private fun isPreviewable(name: String): Boolean {
    val lower = name.lowercase()
    return lower.endsWith(".xml") || lower.endsWith(".txt") || lower.endsWith(".json") || lower.endsWith(".html") || lower.endsWith(".js") || lower.endsWith(".properties") || lower.endsWith(".cfg") || lower.endsWith(".ini") || lower.endsWith(".md")
}

private fun formatBytes(value: Long): String {
    if (value < 1024) return "$value Б"
    val kb = value / 1024.0
    if (kb < 1024) return "%.1f КБ".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f МБ".format(mb)
    return "%.2f ГБ".format(mb / 1024.0)
}

private fun copyBounded(input: java.io.InputStream, output: java.io.OutputStream) {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        require(total <= 512L * 1024L * 1024L) { "APK превышает безопасный лимит 512 МБ" }
        output.write(buffer, 0, count)
    }
}
