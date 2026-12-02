package ru.droidforge.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.droidforge.data.InstalledApp
import ru.droidforge.data.InstalledAppsRepository
import java.text.DateFormat
import java.util.Date

@Composable
fun InstalledAppsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { InstalledAppsRepository(context) }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var newestFirst by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<InstalledApp?>(null) }
    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val selected = pendingExport
        if (uri != null && selected != null) scope.launch {
            exporting = true
            runCatching { withContext(Dispatchers.IO) { repository.exportBaseApk(selected.packageName, uri) } }
                .onSuccess { Toast.makeText(context, "APK сохранён (${formatExportBytes(it)})", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, it.message ?: "Ошибка экспорта APK", Toast.LENGTH_LONG).show() }
            exporting = false
        }
        pendingExport = null
    }
    val bundlePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val selected = pendingExport
        if (uri != null && selected != null) scope.launch {
            exporting = true
            runCatching { withContext(Dispatchers.IO) { repository.exportApkBundle(selected.packageName, uri) } }
                .onSuccess { Toast.makeText(context, "Сохранено APK-файлов: $it", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, it.message ?: "Ошибка резервного копирования", Toast.LENGTH_LONG).show() }
            exporting = false
        }
        pendingExport = null
    }
    suspend fun refresh() {
        loading = true
        apps = withContext(Dispatchers.IO) { repository.load(includeSystem = true) }
        loading = false
    }
    LaunchedEffect(repository) { refresh() }

    val visible = remember(apps, query, filter, newestFirst) {
        apps.asSequence()
            .filter { app ->
                (query.isBlank() || app.label.contains(query.trim(), true) || app.packageName.contains(query.trim(), true)) &&
                    when (filter) {
                        "Пользовательские" -> !app.isSystem
                        "Системные" -> app.isSystem
                        "Запускаемые" -> app.hasLaunchIntent
                        else -> true
                    }
            }
            .let { sequence -> if (newestFirst) sequence.sortedByDescending { it.lastUpdateTime } else sequence.sortedBy { it.label.lowercase() } }
            .toList()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Установленные приложения", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Локальный каталог приложений устройства", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "Обновить")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryPill("Всего", apps.size.toString())
            SummaryPill("Пользовательских", apps.count { !it.isSystem }.toString())
            SummaryPill("Системных", apps.count { it.isSystem }.toString())
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            singleLine = true, label = { Text("Поиск по названию или пакету") }
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Все", "Пользовательские", "Системные", "Запускаемые").forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Найдено: ${visible.size}", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { newestFirst = !newestFirst }) { Text(if (newestFirst) "Сначала новые" else "По названию") }
        }
        if (exporting) Text("Экспорт APK…", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 6.dp))
        if (loading) {
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (visible.isEmpty()) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (apps.isEmpty()) "Не удалось получить список приложений" else "Ничего не найдено", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.packageName }) { app ->
                    InstalledAppCard(app, onLaunch = {
                        if (!repository.launch(app.packageName)) Toast.makeText(context, "У приложения нет точки запуска", Toast.LENGTH_SHORT).show()
                    }, onExportApk = {
                        pendingExport = app
                        apkPicker.launch("${safeFileName(app.packageName)}.apk")
                    }, onExportBundle = {
                        pendingExport = app
                        bundlePicker.launch("${safeFileName(app.packageName)}-backup.zip")
                    }, onDetails = { runCatching { repository.openSystemDetails(app.packageName) }.onFailure {
                        Toast.makeText(context, it.message ?: "Не удалось открыть настройки", Toast.LENGTH_SHORT).show()
                    } }, onCopy = { copyPackage(context, app.packageName) })
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InstalledAppCard(app: InstalledApp, onLaunch: () -> Unit, onDetails: () -> Unit, onCopy: () -> Unit, onExportApk: () -> Unit, onExportBundle: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(42.dp), contentAlignment = Alignment.Center
                ) {
                    Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(if (app.isSystem) "СИСТЕМА" else "ПОЛЬЗ.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Text("Версия: ${app.versionName ?: "не указана"} (${app.versionCode})", style = MaterialTheme.typography.bodySmall)
            Text("Target SDK: ${app.targetSdk} • Разрешений: ${app.requestedPermissionCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Обновлено: ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(app.lastUpdateTime))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (app.enabled) "Состояние: включено" else "Состояние: отключено", style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onExportApk) { Text("Сохранить APK") }
                TextButton(onClick = onExportBundle) { Text("Все APK · ZIP") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (app.hasLaunchIntent) Button(onClick = onLaunch, modifier = Modifier.weight(1f)) { Text("Запустить") }
                TextButton(onClick = onDetails) { Text("Настройки") }
                TextButton(onClick = onCopy) { Text("Копировать ID") }
            }
        }
    }
}

private fun copyPackage(context: Context, packageName: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("package", packageName))
    Toast.makeText(context, "Имя пакета скопировано", Toast.LENGTH_SHORT).show()
}
\nprivate fun safeFileName(value: String): String = value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "application" }\n\nprivate fun formatExportBytes(bytes: Long): String = when { bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0)); bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0); else -> "$bytes B" }\n