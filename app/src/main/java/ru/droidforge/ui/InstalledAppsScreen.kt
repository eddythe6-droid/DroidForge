package ru.droidforge.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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

private enum class AppSort(val title: String) {
    NAME("По названию"), UPDATED("По обновлению"), INSTALLED("По установке"), SIZE_HINT("По SDK")
}

@Composable
fun InstalledAppsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { InstalledAppsRepository(context) }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Все") }
    var sort by remember { mutableStateOf(AppSort.NAME) }
    var descending by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<InstalledApp?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        loading = true
        apps = withContext(Dispatchers.IO) { repository.load(includeSystem = true) }
        loading = false
    }
    LaunchedEffect(repository) { refresh() }

    val visible = remember(apps, query, filter, sort, descending) {
        val filtered = apps.asSequence().filter { app ->
            val term = query.trim()
            (term.isBlank() || app.label.contains(term, true) || app.packageName.contains(term, true) ||
                app.versionName.orEmpty().contains(term, true)) &&
                when (filter) {
                    "Пользовательские" -> !app.isSystem
                    "Системные" -> app.isSystem
                    "Запускаемые" -> app.hasLaunchIntent
                    "Отключённые" -> !app.enabled
                    "С разрешениями" -> app.requestedPermissionCount > 0
                    "Обновлённые системные" -> app.isUpdatedSystemApp
                    else -> true
                }
        }
        val sorted = when (sort) {
            AppSort.NAME -> filtered.sortedBy { it.label.lowercase() }
            AppSort.UPDATED -> filtered.sortedBy { it.lastUpdateTime }
            AppSort.INSTALLED -> filtered.sortedBy { it.firstInstallTime }
            AppSort.SIZE_HINT -> filtered.sortedBy { it.targetSdk }
        }
        (if (descending) sorted.toList().asReversed() else sorted.toList())
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Установленные приложения", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Каталог, метаданные и быстрые действия", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "Обновить список")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SummaryPill("Всего", apps.size.toString())
            SummaryPill("Польз.", apps.count { !it.isSystem }.toString())
            SummaryPill("Системных", apps.count { it.isSystem }.toString())
            SummaryPill("Отключено", apps.count { !it.enabled }.toString())
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            singleLine = true, label = { Text("Поиск: название, пакет или версия") }
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Все", "Пользовательские", "Системные", "Запускаемые", "Отключённые", "С разрешениями", "Обновлённые системные").forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Найдено: ${visible.size}", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = {
                sort = AppSort.entries[(sort.ordinal + 1) % AppSort.entries.size]
            }) { Text(sort.title) }
            TextButton(onClick = { descending = !descending }) { Text(if (descending) "↓" else "↑") }
        }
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
                    }, onDetails = { runCatching { repository.openSystemDetails(app.packageName) }.onFailure {
                        Toast.makeText(context, it.message ?: "Не удалось открыть настройки", Toast.LENGTH_SHORT).show()
                    } }, onCopy = { copyPackage(context, app.packageName) }, onInspect = { selected = app })
                }
            }
        }
    }

    selected?.let { app ->
        AppDetailsDialog(app = app, context = context, onDismiss = { selected = null }, onCopy = { copyPackage(context, app.packageName) },
            onSettings = { selected = null; runCatching { repository.openSystemDetails(app.packageName) } })
    }
}

@Composable
private fun SummaryPill(label: String, value: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
            Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InstalledAppCard(
    app: InstalledApp, onLaunch: () -> Unit, onDetails: () -> Unit, onCopy: () -> Unit, onInspect: () -> Unit
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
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
            Text("Обновлено: ${formatDate(app.lastUpdateTime)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (app.enabled) "Включено" else "Отключено", style = MaterialTheme.typography.labelSmall,
                    color = if (app.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                if (app.isUpdatedSystemApp) Text("Системное обновление", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onInspect) { Text("Подробнее") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (app.hasLaunchIntent) Button(onClick = onLaunch, modifier = Modifier.weight(1f)) { Text("Запустить") }
                TextButton(onClick = onDetails) { Text("Настройки") }
                TextButton(onClick = onCopy) { Text("ID") }
            }
        }
    }
}

@Composable
private fun AppDetailsDialog(app: InstalledApp, context: Context, onDismiss: () -> Unit, onCopy: () -> Unit, onSettings: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(top = 2.dp)) {
                DetailLine("Пакет", app.packageName)
                DetailLine("Версия", "${app.versionName ?: "—"} • code ${app.versionCode}")
                DetailLine("SDK", "min ${app.minSdk.takeIf { it > 0 } ?: "—"} • target ${app.targetSdk}")
                DetailLine("Установка", formatDate(app.firstInstallTime))
                DetailLine("Обновление", formatDate(app.lastUpdateTime))
                DetailLine("Источник установки", app.installerPackage ?: "неизвестен")
                DetailLine("Тип", when { app.isUpdatedSystemApp -> "Обновлённое системное"; app.isSystem -> "Системное"; else -> "Пользовательское" })
                DetailLine("Состояние", if (app.enabled) "Включено" else "Отключено")
                DetailLine("APK", app.sourceDir ?: "недоступен")
                DetailLine("Данные", app.dataDir ?: "недоступны")
                DetailLine("Native libs", app.nativeLibraryDir ?: "нет данных")
                Text("Запрошенные разрешения (${app.requestedPermissions.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                if (app.requestedPermissions.isNotEmpty()) TextButton(onClick = { copyPermissions(context, app) }) { Text("Копировать полный список") }
                if (app.requestedPermissions.isEmpty()) Text("Нет запрошенных разрешений", style = MaterialTheme.typography.bodySmall)
                else app.requestedPermissions.forEach { permission ->
                    Text("• ${permission.substringAfterLast('.')}", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = { TextButton(onClick = onSettings) { Text("Настройки приложения") } },
        dismissButton = { TextButton(onClick = onCopy) { Text("Копировать пакет") } }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatDate(value: Long): String =
    if (value <= 0L) "неизвестно" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(value))

private fun copyPermissions(context: Context, app: InstalledApp) { copyValue(context, app.requestedPermissions.joinToString(separator = "\n")) }

private fun copyValue(context: Context, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("DroidForge", value))
    Toast.makeText(context, "Скопировано в буфер обмена", Toast.LENGTH_SHORT).show()
}

private fun copyPackage(context: Context, packageName: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("package", packageName))
    Toast.makeText(context, "Имя пакета скопировано", Toast.LENGTH_SHORT).show()
}
