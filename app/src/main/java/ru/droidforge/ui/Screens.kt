package ru.droidforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.droidforge.data.ApkReport
import ru.droidforge.data.HistoryItem
import ru.droidforge.data.LogLevel
import ru.droidforge.data.OperationLog
import java.text.DateFormat
import java.util.Date

@Composable
private fun PageTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun HomeScreen(uri: android.net.Uri?, busy: Boolean, error: String?, onPick: () -> Unit, onAnalyze: () -> Unit, onClearError: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp)) {
        PageTitle("DroidForge", "Инструменты анализа Android-приложений")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Android, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Рабочее пространство", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Безопасный анализ APK-файлов", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Panel(Modifier.fillMaxWidth()) {
            Text("Выберите APK", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Откройте файл из памяти устройства или облачного хранилища. Оригинал не изменяется.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
            OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(10.dp)); Text("Выбрать APK")
            }
            if (uri != null) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(uri.lastPathSegment?.substringAfterLast('/') ?: "Файл выбран", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAnalyze, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Начать анализ")
                }
            }
        }
        if (busy) {
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Изучаем структуру APK…", modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (error != null) {
            Spacer(Modifier.height(16.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(error, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                    TextButton(onClick = onClearError) { Text("Закрыть") }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("DroidForge • Android 9 и новее", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ResultsScreen(report: ApkReport, onBack: () -> Unit) {
    var section by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Назад") }
            Column(Modifier.weight(1f)) {
                Text("Результаты анализа", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(report.fileName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        ScrollableTabRow(selectedTabIndex = section, edgePadding = 12.dp) {
            listOf("Обзор", "Разрешения", "Компоненты", "Файлы").forEachIndexed { index, label ->
                Tab(selected = section == index, onClick = { section = index }, text = { Text(label) })
            }
        }
        when (section) {
            0 -> Overview(report)
            1 -> PermissionList(report)
            2 -> ComponentList(report)
            else -> FileList(report)
        }
    }
}

@Composable
private fun Overview(r: ApkReport) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text(r.appName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(r.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric("Разрешения", r.permissions.size.toString(), Modifier.weight(1f))
                    Metric("Компоненты", r.components.size.toString(), Modifier.weight(1f))
                    Metric("DEX", r.dexFiles.size.toString(), Modifier.weight(1f))
                }
            }
        }
        item { Panel(Modifier.fillMaxWidth()) {
            Text("Сведения о приложении", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            InfoRow("Версия", r.versionName); InfoRow("Код версии", r.versionCode.toString())
            InfoRow("Минимальный SDK", r.minSdk?.toString() ?: "—"); InfoRow("Целевой SDK", r.targetSdk?.toString() ?: "—")
            InfoRow("Размер", formatBytes(r.sizeBytes)); InfoRow("Элементов архива", r.archiveEntries.toString())
        } }
        item { Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (r.riskCount > 0 || r.exportedCount > 0) Icons.Default.Warning else Icons.Default.Security, null,
                    tint = if (r.riskCount > 0 || r.exportedCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text("Сводка внимания", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            InfoRow("Чувствительные разрешения", r.riskCount.toString())
            InfoRow("Экспортируемые компоненты", r.exportedCount.toString())
            Text("Это первичная инвентаризация, а не заключение о безопасности приложения.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        item { Panel(Modifier.fillMaxWidth()) {
            Text("SHA-256", style = MaterialTheme.typography.titleSmall)
            Text(r.sha256, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
@Composable private fun PermissionList(r: ApkReport) {
    if (r.permissions.isEmpty()) EmptyListMessage("Запрошенные разрешения не найдены")
    else LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Запрошено разрешений: ${r.permissions.size}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(r.permissions) { permission ->
            Panel(Modifier.fillMaxWidth()) {
                Text(permission.substringAfterLast('.'), fontWeight = FontWeight.SemiBold)
                Text(permission, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (permission.substringAfterLast('.').uppercase() in setOf("READ_SMS","SEND_SMS","RECORD_AUDIO","CAMERA","READ_CONTACTS","ACCESS_FINE_LOCATION","REQUEST_INSTALL_PACKAGES"))
                    Text("Требует внимания", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
@Composable private fun ComponentList(r: ApkReport) {
    if (r.components.isEmpty()) EmptyListMessage("Компоненты не обнаружены")
    else LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(r.components) { c ->
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.type, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    if (c.exported) Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(50)) { Text("Экспортируется", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.labelSmall) }
                }
                Text(c.name, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
@Composable private fun FileList(r: ApkReport) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Panel(Modifier.fillMaxWidth()) { Text("DEX-файлы", fontWeight = FontWeight.SemiBold); r.dexFiles.forEach { Text(it, modifier = Modifier.padding(top = 6.dp)) } } }
        item { Panel(Modifier.fillMaxWidth()) { Text("Нативные библиотеки", fontWeight = FontWeight.SemiBold); if (r.nativeLibraries.isEmpty()) Text("Не найдены") else r.nativeLibraries.forEach { Text(it, modifier = Modifier.padding(top = 6.dp)) } } }
    }
}
@Composable private fun EmptyListMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable fun EmptyResultsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Отчёт не найден"); TextButton(onClick = onBack) { Text("Вернуться") }
    }
}
@Composable fun HistoryScreen(items: List<HistoryItem>) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        PageTitle("История", "Последние 100 успешно проанализированных APK")
        if (items.isEmpty()) EmptyListMessage("История пока пуста")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items) { item ->
                Panel(Modifier.fillMaxWidth()) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.time)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${item.sha.take(20)}…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
@Composable fun JournalScreen() {
    val events by OperationLog.events.collectAsState()
    var filter by remember { mutableStateOf("Все") }
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PageTitle("Журнал операций", "События текущего сеанса") }
            TextButton(onClick = { OperationLog.clear() }) { Text("Очистить") }
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Поиск по журналу") })
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Все", "INFO", "WARN", "ERROR").forEach { value ->
                FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(value) })
            }
        }
        Spacer(Modifier.height(10.dp))
        val shown = events.filter { (filter == "Все" || it.level.name == filter) && (query.isBlank() || it.message.contains(query, true) || it.detail.orEmpty().contains(query, true)) }
        if (shown.isEmpty()) EmptyListMessage("Событий по этому фильтру нет")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { event ->
                Panel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(event.timeLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(8.dp))
                        Text(event.level.name, color = when (event.level) {
                            LogLevel.ERROR -> MaterialTheme.colorScheme.error
                            LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.secondary
                        }, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(event.message, fontWeight = FontWeight.Medium)
                    event.detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0 / 1024.0)} МБ"
    bytes >= 1024L -> "${"%.1f".format(bytes / 1024.0)} КБ"
    else -> "$bytes Б"
}
